package com.aybrkaknc.sticky.stickers

import android.content.Context
import android.net.Uri
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.ui.components.EmojiData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** One ready-made sticker: [thumb] is shown in lists, [full] is the still picture the editor opens. */
class StickerHit(val thumb: String, val full: String, val title: String)

enum class StickerProvider(val label: String) {
    TENOR("Tenor"), GIPHY("Giphy"), NOTO("Noto"), FLUENT("Fluent"), OPENMOJI("OpenMoji")
}

/**
 * Finds ready-made stickers without any API key: Tenor and Giphy through their public search pages,
 * and the open emoji artwork sets (Noto CC BY 4.0, Fluent MIT, OpenMoji CC BY-SA 4.0) through their CDNs.
 */
object StickerSearch {
    private const val EMOJI_LIMIT = 60
    private const val ZERO_WIDTH_JOINER = '‍'

    private val tenorItem = Regex("<figure[^>]*UniversalGifListItem.*?</figure>", RegexOption.DOT_MATCHES_ALL)
    private val tenorImage = Regex("<img src=\"(https://media\\d?\\.tenor\\.com/[^\"]+)\"")
    private val tenorAlt = Regex("alt=\"([^\"]*)\"")
    private val giphyId = Regex("giphy\\.com/stickers/(?:[^\"/\\\\\\s]*-)?([A-Za-z0-9]{8,20})")
    private val giphyLink = Regex("giphy\\.com/(?:gifs|stickers|media)/(?:[^/?\\s]*-)?([A-Za-z0-9]{8,20})")
    private val ogImage = Regex("<meta[^>]+(?:property|name)=\"og:image\"[^>]+content=\"([^\"]+)\"")

    private val cache = ConcurrentHashMap<String, List<StickerHit>>()

    /** Results for [query] from the chosen provider, or from all of them mixed when [provider] is null. */
    suspend fun search(context: Context, provider: StickerProvider?, query: String): List<StickerHit> =
        withContext(Dispatchers.IO) {
            val text = query.trim()
            if (provider != null) return@withContext fetch(context, provider, text)
            coroutineScope {
                val all = StickerProvider.entries
                    .map { async { runCatching { fetch(context, it, text) }.getOrDefault(emptyList()) } }
                    .map { it.await() }
                if (all.all { it.isEmpty() }) error("no results")
                val mixed = ArrayList<StickerHit>()
                for (index in 0 until all.maxOf { it.size }) all.forEach { list -> list.getOrNull(index)?.let(mixed::add) }
                mixed
            }
        }

    suspend fun popular(context: Context): List<StickerHit> = search(context, StickerProvider.TENOR, "cute")

    /** Saves the picture behind [link] (an image, or a page that names one) so the editor can open it. */
    suspend fun download(context: Context, link: String): Uri = withContext(Dispatchers.IO) {
        var address = giphyLink.find(link)?.let { giphyStill(it.groupValues[1]) } ?: link
        var connection = VideoSource.open(address)
        if (connection.contentType?.startsWith("image/") != true) {
            val html = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            address = ogImage.find(html)?.groupValues?.get(1) ?: error("no picture at $link")
            connection = VideoSource.open(address)
        }
        val folder = File(context.cacheDir, "sticker_pick").apply { mkdirs() }
        val target = File(folder, "picture")
        connection.inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
        Uri.fromFile(target)
    }

    private suspend fun fetch(context: Context, provider: StickerProvider, query: String): List<StickerHit> {
        val key = "$provider:${query.lowercase()}"
        cache[key]?.let { return it }
        val slug = Uri.encode(query.lowercase().replace(Regex("\\s+"), "-"))
        return when (provider) {
            StickerProvider.TENOR -> tenor(page("https://tenor.com/search/$slug-stickers"))
            StickerProvider.GIPHY -> giphy(page("https://giphy.com/search/$slug-stickers"))
            else -> emoji(context, provider, query)
        }.also { cache[key] = it }
    }

    private fun page(address: String): String =
        VideoSource.open(address).inputStream.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun tenor(html: String): List<StickerHit> = tenorItem.findAll(html).mapNotNull { item ->
        val thumb = tenorImage.find(item.value)?.groupValues?.get(1) ?: return@mapNotNull null
        // "AAAAm" is the small preview of a Tenor sticker, "AAAAe" its full size still picture.
        val full = if ("AAAAm/" in thumb) thumb.replace("AAAAm/", "AAAAe/").replace(".webp", ".png") else thumb
        StickerHit(thumb, full, tenorAlt.find(item.value)?.groupValues?.get(1).orEmpty())
    }.toList()

    private fun giphy(html: String): List<StickerHit> = giphyId.findAll(html).map { it.groupValues[1] }.distinct()
        .map { StickerHit("https://i.giphy.com/$it.webp", giphyStill(it), "") }.toList()

    private fun giphyStill(id: String) = "https://media.giphy.com/media/$id/giphy_s.gif"

    private suspend fun emoji(context: Context, provider: StickerProvider, query: String): List<StickerHit> =
        EmojiData.search(EmojiData.load(context), query).take(EMOJI_LIMIT).map {
            val address = emojiAddress(provider, it.emoji)
            StickerHit(address, address, it.emoji)
        }

    private fun emojiAddress(provider: StickerProvider, emoji: String): String {
        val points = emoji.codePoints().toArray().toList()
        val plain = points.filter { it != 0xFE0F }
        return when (provider) {
            StickerProvider.NOTO ->
                "https://fonts.gstatic.com/s/e/notoemoji/latest/${plain.joinToString("_") { Integer.toHexString(it) }}/512.png"
            StickerProvider.FLUENT ->
                "https://cdn.jsdelivr.net/npm/@lobehub/fluent-emoji-3d@latest/assets/${points.joinToString("-") { Integer.toHexString(it) }}.webp"
            else -> {
                // OpenMoji file names keep the variation selector only inside joined sequences.
                val used = if (ZERO_WIDTH_JOINER in emoji) points else plain
                val name = used.joinToString("-") { Integer.toHexString(it).uppercase().padStart(4, '0') }
                "https://cdn.jsdelivr.net/gh/hfg-gmuend/openmoji@16.0.0/color/618x618/$name.png"
            }
        }
    }
}
