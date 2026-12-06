package com.aybrkaknc.sticky.stickers.animated

import android.content.Context
import android.net.Uri
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.util.AppLog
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
private const val NET_TIMEOUT_MS = 15_000

class YouTubeInfo(val title: String, val durationMs: Long)

/** A direct stream address plus the request headers the site's server wants (TikTok and others reject bare requests). */
class PreviewStream(val url: String, val headers: Map<String, String>)

class YouTubeResult(val url: String, val title: String, val channel: String, val durationSec: Int, val thumb: String)

/** Downloads a short part of an online video (YouTube, TikTok, Twitter/X, Instagram and more) with the bundled yt-dlp. */
object VideoSource {
    private var ready = false
    private var started = false

    private val link = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    /** The first web address in [text], or null. Shared text often has prose around the link. */
    fun extractUrl(text: String): String? = link.find(text)?.value?.trimEnd('.', ',', ')', ']')

    private val tweetMedia = Regex("^(https?://(?:www\\.|mobile\\.)?(?:twitter|x)\\.com/[^/]+/status/\\d+)/(?:video|photo)/\\d+",RegexOption.IGNORE_CASE)

    /** Twitter/X rejects a GIF when the link names its media number ("Media #1 is not a video"), so the number is dropped. */
    private fun target(url: String): String {
        val clean = url.trim().let { tweetMedia.find(it)?.let { m -> m.groupValues[1] + it.substring(m.value.length) } ?: it }
        return directMedia(clean)
    }

    private val mediaHost = Regex("^https?://(?:media\\d*\\.(?:giphy|tenor)|i\\.(?:imgflip|gifer))\\.com/", RegexOption.IGNORE_CASE)

    /** Giphy answers a browser-style "Accept: text/html" with its web page instead of the file, so media files ask for anything. */
    private fun newRequest(url: String): YoutubeDLRequest = target(url).let { link ->
        YoutubeDLRequest(link).apply { if (mediaHost.containsMatchIn(link)) addOption("--add-header", "Accept:*/*") }
    }

    private val giphyId = Regex("^https?://(?:www\\.|media\\d*\\.)?giphy\\.com/(?:gifs|stickers|embed|media)/(?:[^/?#]*-)?([A-Za-z0-9]+)(?:[/?#]|$)", RegexOption.IGNORE_CASE)
    private val tenorPage = Regex("^https?://(?:www\\.|m\\.)?tenor\\.com/(?:[a-z]{2}(?:[-_][A-Za-z]{2})?/)?view/", RegexOption.IGNORE_CASE)
    private val imgflipId = Regex("^https?://(?:www\\.)?imgflip\\.com/gif/([a-z0-9]+)", RegexOption.IGNORE_CASE)
    private val giferId = Regex("^https?://(?:www\\.)?gifer\\.com/[a-z]{2}/(?!gifs\\b|tag)([A-Za-z0-9]+)/?(?:[?#]|$)", RegexOption.IGNORE_CASE)
    private val memePhoto = Regex("^https?://(?:www\\.)?knowyourmeme\\.com/(?:sensitive/)?photos/\\d+", RegexOption.IGNORE_CASE)
    private val pageMedia = Regex("<meta[^>]+property=[\"']og:(video|image)[\"'][^>]+content=[\"']([^\"']+?\\.(?:mp4|gif))(?:\\?[^\"']*)?[\"']", RegexOption.IGNORE_CASE)
    private val gifFile = Regex("\\.gif(?:[?#].*)?$", RegexOption.IGNORE_CASE)
    private val resolved = java.util.concurrent.ConcurrentHashMap<String, String>()

    internal fun open(url: String): java.net.HttpURLConnection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        setRequestProperty("Accept", "*/*")
        connectTimeout = NET_TIMEOUT_MS
        readTimeout = NET_TIMEOUT_MS
    }

    /** yt-dlp has no extractor for these sites, so their page links are turned into the plain media address first. */
    private fun directMedia(url: String): String = resolved.getOrPut(url) {
        runCatching {
            giphyId.find(url)?.let { return@runCatching "https://media.giphy.com/media/${it.groupValues[1]}/giphy.mp4" }
            imgflipId.find(url)?.let { return@runCatching "https://i.imgflip.com/${it.groupValues[1]}.mp4" }
            giferId.find(url)?.let { return@runCatching "https://i.gifer.com/${it.groupValues[1]}.mp4" }
            if (tenorPage.containsMatchIn(url) || memePhoto.containsMatchIn(url)) {
                val html = open(url).inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                val found = pageMedia.findAll(html).toList()
                val best = found.firstOrNull { it.groupValues[1].equals("video", true) } ?: found.firstOrNull()
                best?.groupValues?.get(2)?.let { return@runCatching it }
            }
            url
        }.getOrElse {
            AppLog.log("video", "could not resolve $url", it)
            url
        }
    }

    /** The address of a GIF image when the link is one (or its page holds only a GIF), else null. */
    suspend fun gifAddress(url: String): String? = withContext(Dispatchers.IO) { target(url).takeIf { gifFile.containsMatchIn(it) } }

    /** Saves a GIF image into the cache. */
    suspend fun downloadGif(context: Context, address: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "gif_link").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "clip.gif")
        open(address).inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        file
    }

    fun isLink(text: String) = text.trim().let { it.isNotEmpty() && extractUrl(it) == it }

    /** The message that best explains why yt-dlp could not get a video. */
    fun errorMessage(e: Throwable): Int {
        val text = e.message.orEmpty().lowercase()
        return when {
            "private" in text || "protected" in text -> R.string.gif_url_err_private
            "login" in text || "log in" in text || "sign in" in text || "cookies" in text || "authentication" in text ->
                R.string.gif_url_err_login
            "unsupported url" in text -> R.string.gif_url_err_unsupported
            "unavailable" in text || "removed" in text || "deleted" in text || "not found" in text || "404" in text ->
                R.string.gif_url_err_unavailable
            else -> R.string.gif_url_failed
        }
    }

    private fun start(context: Context) {
        if (started) return
        YoutubeDL.getInstance().init(context.applicationContext)
        FFmpeg.getInstance().init(context.applicationContext)
        started = true
    }

    private fun prepare(context: Context) {
        if (ready) return
        start(context)
        runCatching { YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel.NIGHTLY) }
        ready = true
    }

    /** The installed yt-dlp version, or null when it cannot be read. */
    suspend fun version(context: Context): String? = withContext(Dispatchers.IO) {
        runCatching {
            start(context)
            YoutubeDL.getInstance().version(context.applicationContext)
        }.getOrNull()
    }

    /** Updates yt-dlp now and returns the new version. Throws when the update fails. */
    suspend fun update(context: Context): String? = withContext(Dispatchers.IO) {
        start(context)
        YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel.NIGHTLY)
        ready = true
        YoutubeDL.getInstance().version(context.applicationContext)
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
    suspend fun previewStream(context: Context, url: String): PreviewStream = withContext(Dispatchers.IO) {
        prepare(context)
        val request = newRequest(url).apply {
            addOption("--no-playlist")
            addOption("-f", "18/b[height<=360][ext=mp4]/b[height<=360]/b/w")
        }
        val info = YoutubeDL.getInstance().getInfo(request)
        PreviewStream(info.url ?: error("no stream"), info.httpHeaders.orEmpty())
    }

    /** True for hosts whose stream addresses work in a plain player. Others (TikTok...) reject it, so they are saved first. */
    fun streamsDirectly(url: String) = "youtube.com" in url.lowercase() || "youtu.be" in url.lowercase()

    /** A small copy of the whole video in the cache, for previewing when the site refuses plain streaming. */
    suspend fun previewFile(context: Context, url: String, onProgress: (Float) -> Unit = {}): PreviewStream = withContext(Dispatchers.IO) {
        prepare(context)
        val dir = File(context.cacheDir, "preview").apply { deleteRecursively(); mkdirs() }
        val request = newRequest(url).apply {
            addOption("--no-playlist")
            addOption("-f", "18/b[height<=360][ext=mp4]/b[height<=360]/b/w")
            addOption("-o", File(dir, "preview.%(ext)s").absolutePath)
        }
        try {
            YoutubeDL.getInstance().execute(request, PROCESS_ID) { progress, _, _ -> if (progress >= 0f) onProgress(progress / 100f) }
        } catch (e: CancellationException) {
            YoutubeDL.getInstance().destroyProcessById(PROCESS_ID)
            throw e
        }
        val file = dir.listFiles { f -> f.name.startsWith("preview.") && !f.name.endsWith(".part") }?.firstOrNull()
            ?: error("no file")
        PreviewStream(Uri.fromFile(file).toString(), emptyMap())
    }

    /** Length of the video in ms; reads the stream itself when the site does not report one. */
    suspend fun length(context: Context, url: String, stream: PreviewStream): Long = withContext(Dispatchers.IO) {
        val reported = runCatching { info(context, url).durationMs }.getOrDefault(0L)
        if (reported > 0) reported else videoDurationMs(context, Uri.parse(stream.url))
    }

    suspend fun info(context: Context, url: String): YouTubeInfo = withContext(Dispatchers.IO) {
        prepare(context)
        val request = newRequest(url).apply { addOption("--no-playlist") }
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
        val request = newRequest(url).apply {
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
