package com.aybrkaknc.sticky.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DriveFile(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val properties: Map<String, String>,
    val size: Long = 0,
    /** Last change in epoch milliseconds, 0 when unknown. */
    val modified: Long = 0
)

/** Minimal Drive v3 REST client. Under the drive.file scope it only ever sees files this app created. */
class DriveApi(private val token: String) {
    suspend fun list(parentId: String?): List<DriveFile> = withContext(Dispatchers.IO) {
        val parent = parentId ?: "root"
        val query = "'$parent' in parents and trashed=false"
        val result = mutableListOf<DriveFile>()
        var pageToken: String? = null
        do {
            val url = "$FILES?q=${query.encode()}&pageSize=1000" +
                "&fields=${"nextPageToken,files(id,name,mimeType,appProperties,size,modifiedTime)".encode()}" +
                (pageToken?.let { "&pageToken=${it.encode()}" } ?: "")
            val json = JSONObject(request("GET", url).decodeToString())
            json.optJSONArray("files")?.let { files ->
                for (i in 0 until files.length()) result += files.getJSONObject(i).toDriveFile()
            }
            pageToken = json.optString("nextPageToken").ifEmpty { null }
        } while (pageToken != null)
        result
    }

    /** Finds the app's root folder in My Drive by name, or null. */
    suspend fun findRootFolder(name: String): DriveFile? = withContext(Dispatchers.IO) {
        val query = "mimeType='$FOLDER_MIME' and name='${name.replace("'", "\\'")}' " +
            "and 'root' in parents and trashed=false"
        val url = "$FILES?q=${query.encode()}&fields=${"files(id,name,mimeType,appProperties,size,modifiedTime)".encode()}"
        JSONObject(request("GET", url).decodeToString())
            .optJSONArray("files")
            ?.takeIf { it.length() > 0 }
            ?.getJSONObject(0)
            ?.toDriveFile()
    }

    suspend fun createFolder(name: String, parentId: String?, properties: Map<String, String> = emptyMap()): DriveFile =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("name", name)
                .put("mimeType", FOLDER_MIME)
                .apply {
                    parentId?.let { put("parents", JSONArray().put(it)) }
                    if (properties.isNotEmpty()) put("appProperties", JSONObject(properties))
                }
            JSONObject(request("POST", "$FILES?fields=id,name,mimeType,appProperties,size,modifiedTime", body.toString().toByteArray(), JSON_MIME).decodeToString())
                .toDriveFile()
        }

    /** Creates the file, or replaces its content when [existingId] is given. */
    suspend fun upload(
        name: String,
        mime: String,
        bytes: ByteArray,
        parentId: String,
        existingId: String? = null,
        properties: Map<String, String> = emptyMap()
    ): DriveFile = withContext(Dispatchers.IO) {
        val metadata = JSONObject().put("name", name).apply {
            if (existingId == null) put("parents", JSONArray().put(parentId))
            if (properties.isNotEmpty()) put("appProperties", JSONObject(properties))
        }
        val boundary = "sticky-${System.nanoTime()}"
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: $JSON_MIME\r\n\r\n".toByteArray())
            write(metadata.toString().toByteArray())
            write("\r\n--$boundary\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            write(bytes)
            write("\r\n--$boundary--".toByteArray())
        }.toByteArray()

        val url = if (existingId == null) "$UPLOAD?uploadType=multipart&fields=id,name,mimeType,appProperties,size,modifiedTime"
        else "$UPLOAD/$existingId?uploadType=multipart&fields=id,name,mimeType,appProperties,size,modifiedTime"
        JSONObject(request(if (existingId == null) "POST" else "PATCH", url, body, "multipart/related; boundary=$boundary").decodeToString())
            .toDriveFile()
    }

    suspend fun download(id: String): ByteArray = withContext(Dispatchers.IO) {
        request("GET", "$FILES/$id?alt=media")
    }

    suspend fun rename(id: String, name: String) = withContext(Dispatchers.IO) {
        request("PATCH", "$FILES/$id", JSONObject().put("name", name).toString().toByteArray(), JSON_MIME)
        Unit
    }

    /** Moves the file to the Drive trash; it can still be restored from there. */
    suspend fun trash(id: String) = withContext(Dispatchers.IO) {
        request("PATCH", "$FILES/$id", JSONObject().put("trashed", true).toString().toByteArray(), JSON_MIME)
        Unit
    }

    private fun request(method: String, url: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
                setFixedLengthStreamingMode(body.size)
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val error = connection.errorStream?.use { it.readBytes().decodeToString() }.orEmpty()
                throw IOException("Drive HTTP $code ${error.take(200)}")
            }
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.toDriveFile() = DriveFile(
        id = getString("id"),
        name = optString("name"),
        isFolder = optString("mimeType") == FOLDER_MIME,
        size = optString("size").toLongOrNull() ?: 0,
        modified = parseTime(optString("modifiedTime")),
        properties = optJSONObject("appProperties")?.let { props ->
            props.keys().asSequence().associateWith { props.getString(it) }
        }.orEmpty()
    )

    private fun parseTime(value: String): Long = runCatching {
        // Drive sends "2026-12-04T06:54:19.123Z"; whole seconds are enough here.
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
            .parse(value.take(TIME_LENGTH))?.time ?: 0L
    }.getOrDefault(0L)

    private fun String.encode() = URLEncoder.encode(this, "UTF-8")

    companion object {
        private const val TIME_LENGTH = 19
        private const val FILES = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val JSON_MIME = "application/json; charset=UTF-8"
    }
}
