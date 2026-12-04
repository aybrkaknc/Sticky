package com.aybrkaknc.sticky.stickers.animated

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

private const val PROCESS_ID = "sticky-youtube"
private const val SEARCH_ID = "sticky-search"
private const val MAX_HEIGHT = 480

class YouTubeInfo(val title: String, val durationMs: Long)

class YouTubeResult(val url: String, val title: String, val channel: String, val durationSec: Int, val thumb: String)

/** Downloads a short part of a YouTube video with the bundled yt-dlp, for the GIF editor. */
object YouTubeSource {
    private var ready = false

    private val link = Regex("^(https?://)?([\\w-]+\\.)?(youtube\\.com|youtu\\.be)/\\S+$", RegexOption.IGNORE_CASE)

    fun isLink(text: String) = link.matches(text.trim())

    private fun prepare(context: Context) {
        if (ready) return
        YoutubeDL.getInstance().init(context.applicationContext)
        FFmpeg.getInstance().init(context.applicationContext)
        ready = true
    }

    /** Stops a running search so a newer one does not compete with it. */
    fun cancelSearch() {
        runCatching { YoutubeDL.getInstance().destroyProcessById(SEARCH_ID) }
    }

    suspend fun search(context: Context, query: String, limit: Int): List<YouTubeResult> = withContext(Dispatchers.IO) {
        prepare(context)
        val request = YoutubeDLRequest("ytsearch$limit:${query.trim()}").apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
        }
        val entries = JSONObject(YoutubeDL.getInstance().execute(request, SEARCH_ID).out).optJSONArray("entries")
            ?: return@withContext emptyList()
        (0 until entries.length()).mapNotNull { index ->
            val entry = entries.getJSONObject(index)
            val id = entry.optString("id").ifBlank { return@mapNotNull null }
            YouTubeResult(
                url = entry.optString("url").ifBlank { "https://www.youtube.com/watch?v=$id" },
                title = entry.optString("title"),
                channel = entry.optString("channel").ifBlank { entry.optString("uploader") },
                durationSec = entry.optDouble("duration", 0.0).toInt(),
                thumb = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
            )
        }
    }

    /** A small direct video stream for previewing and picking the range; nothing is saved. */
    suspend fun previewStream(context: Context, url: String): String = withContext(Dispatchers.IO) {
        prepare(context)
        val request = YoutubeDLRequest(url.trim()).apply {
            addOption("--no-playlist")
            addOption("-f", "18/b[height<=360][ext=mp4]/b[height<=360]/w")
        }
        YoutubeDL.getInstance().getInfo(request).url ?: error("no stream")
    }

    suspend fun info(context: Context, url: String): YouTubeInfo = withContext(Dispatchers.IO) {
        prepare(context)
        val request = YoutubeDLRequest(url.trim()).apply { addOption("--no-playlist") }
        val info = YoutubeDL.getInstance().getInfo(request)
        YouTubeInfo(info.title.orEmpty(), info.duration * 1000L)
    }

    /** Fetches [startMs] to [endMs] into the cache and returns the file, which starts at zero. */
    suspend fun download(
        context: Context,
        url: String,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        prepare(context)
        val dir = File(context.cacheDir, "youtube").apply { deleteRecursively(); mkdirs() }
        val request = YoutubeDLRequest(url.trim()).apply {
            addOption("--no-playlist")
            addOption("-f", "bv*[height<=$MAX_HEIGHT][ext=mp4]/bv*[height<=$MAX_HEIGHT]/b[height<=$MAX_HEIGHT]/b")
            addOption("--download-sections", "*%.2f-%.2f".format(java.util.Locale.US, startMs / 1000f, endMs / 1000f))
            addOption("--force-keyframes-at-cuts")
            addOption("-o", File(dir, "clip.%(ext)s").absolutePath)
        }
        try {
            YoutubeDL.getInstance().execute(request, PROCESS_ID) { progress, _, _ -> onProgress(progress / 100f) }
        } catch (e: CancellationException) {
            YoutubeDL.getInstance().destroyProcessById(PROCESS_ID)
            throw e
        }
        dir.listFiles { file -> file.name.startsWith("clip.") && !file.name.endsWith(".part") }?.firstOrNull()
            ?: error("no file")
    }

    fun cancel() {
        YoutubeDL.getInstance().destroyProcessById(PROCESS_ID)
    }
}
