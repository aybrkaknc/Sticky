package com.aybrkaknc.sticky.ui.components

import android.content.Context
import android.graphics.Paint
import java.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EmojiEntry(val emoji: String, val keywords: String)

class EmojiGroup(val icon: String, val items: List<EmojiEntry>)

/** Every emoji the device font can draw, grouped, loaded once from assets/emoji.tsv (see tools/gen_emoji.py). */
object EmojiData {
    @Volatile
    private var cache: List<EmojiGroup>? = null

    suspend fun load(context: Context): List<EmojiGroup> = cache ?: withContext(Dispatchers.IO) {
        val paint = Paint()
        val groups = LinkedHashMap<String, MutableList<EmojiEntry>>()
        context.assets.open("emoji.tsv").bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val cols = line.split('\t')
                if (cols.size < 3 || !paint.hasGlyph(cols[1])) return@forEach
                groups.getOrPut(cols[0]) { ArrayList() }.add(EmojiEntry(cols[1], cols[2]))
            }
        }
        groups.values.filter { it.isNotEmpty() }.map { EmojiGroup(it.first().emoji, it) }.also { cache = it }
    }

    fun search(groups: List<EmojiGroup>, query: String): List<EmojiEntry> {
        val words = fold(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        // Words match from their start. The name comes first in the keywords, so an early match ranks higher.
        return groups.flatMap { it.items }
            .filter { entry -> words.all { " $it" in " ${entry.keywords}" } }
            .sortedBy { entry -> words.sumOf { " ${entry.keywords}".indexOf(" $it") } }
    }

    internal fun fold(text: String): String =
        Normalizer.normalize(text.replace('İ', 'i').replace('I', 'i').replace('ı', 'i').lowercase(), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
}
