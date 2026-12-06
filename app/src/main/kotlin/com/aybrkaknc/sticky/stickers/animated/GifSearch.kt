package com.aybrkaknc.sticky.stickers.animated

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** One search hit: [link] goes to the video link flow, [thumb] is a small preview picture. */
class GifResult(val link: String, val thumb: String, val title: String)

enum class GifProvider { TENOR, GIPHY }

/** Finds GIFs by reading the public search pages of Tenor and Giphy (their APIs need keys). */
object GifSearch {
    private val tenorItem = Regex("<figure[^>]*UniversalGifListItem.*?</figure>", RegexOption.DOT_MATCHES_ALL)
    private val tenorPage = Regex("href=\"(/view/[^\"]+)\"")
    private val tenorThumb = Regex("type=\"image/webp\" srcset=\"([^\"\\s]+)")
    private val tenorGif = Regex("<img src=\"([^\"]+)\"")
    private val tenorAlt = Regex("alt=\"([^\"]*)\"")
    private val giphyId = Regex("giphy\\.com/gifs/(?:[^\"/\\\\\\s]*-)?([A-Za-z0-9]{8,20})")

    private val cache = ConcurrentHashMap<String, List<GifResult>>()

    /** Results for [query] from the chosen provider, or from all of them mixed when [provider] is null. */
    suspend fun search(provider: GifProvider?, query: String): List<GifResult> = withContext(Dispatchers.IO) {
        val text = query.trim()
        if (provider != null) return@withContext fetch(provider, text)
        coroutineScope {
            val all = GifProvider.entries.map { async { runCatching { fetch(it, text) }.getOrDefault(emptyList()) } }.map { it.await() }
            if (all.all { it.isEmpty() }) error("no results")
            val mixed = ArrayList<GifResult>()
            for (index in 0 until (all.maxOfOrNull { it.size } ?: 0)) all.forEach { list -> list.getOrNull(index)?.let(mixed::add) }
            mixed
        }
    }

    /** What is popular on Tenor right now (its home page). */
    suspend fun trending(): List<GifResult> = withContext(Dispatchers.IO) {
        cache.getOrPut("trending") {
            tenor(VideoSource.open("https://tenor.com/").inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
        }
    }

    private fun fetch(provider: GifProvider, query: String): List<GifResult> = cache.getOrPut("$provider:${query.lowercase()}") {
        val slug = Uri.encode(query.lowercase().replace(Regex("\\s+"), "-"))
        val address = when (provider) {
            GifProvider.TENOR -> "https://tenor.com/search/$slug-gifs"
            GifProvider.GIPHY -> "https://giphy.com/search/$slug"
        }
        val html = VideoSource.open(address).inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        when (provider) {
            GifProvider.TENOR -> tenor(html)
            GifProvider.GIPHY -> giphy(html)
        }
    }

    private fun tenor(html: String): List<GifResult> = tenorItem.findAll(html).mapNotNull { item ->
        val block = item.value
        val link = tenorPage.find(block)?.groupValues?.get(1)?.let { "https://tenor.com$it" } ?: return@mapNotNull null
        val thumb = tenorThumb.find(block)?.groupValues?.get(1) ?: tenorGif.find(block)?.groupValues?.get(1) ?: return@mapNotNull null
        GifResult(link, thumb, tenorAlt.find(block)?.groupValues?.get(1).orEmpty())
    }.toList()

    private fun giphy(html: String): List<GifResult> = giphyId.findAll(html).map { it.groupValues[1] }.distinct().map {
        GifResult("https://giphy.com/gifs/$it", "https://i.giphy.com/$it.webp", "")
    }.toList()
}
