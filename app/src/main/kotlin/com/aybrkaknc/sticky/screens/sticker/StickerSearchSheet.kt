@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.sticker

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.StickerHit
import com.aybrkaknc.sticky.stickers.StickerProvider
import com.aybrkaknc.sticky.stickers.StickerSearch
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickySearchField
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.util.AppLog
import com.bumptech.glide.integration.compose.GlideImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val ALL = -1
private const val COLUMNS = 3

/** Search ready-made stickers. [onPick] gets the address of the chosen picture. */
@Composable
fun StickerSearchSheet(onDismiss: () -> Unit, onPick: (link: String) -> Unit, modifier: Modifier = Modifier, initialQuery: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var provider by rememberSaveable { mutableIntStateOf(ALL) }
    var results by remember { mutableStateOf<List<StickerHit>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun run(chosen: Int = provider) {
        provider = chosen
        val text = query.trim()
        if (text.isEmpty()) return
        job?.cancel()
        loading = true
        failed = false
        results = emptyList()
        job = scope.launch {
            try {
                results = StickerSearch.search(context, StickerProvider.entries.getOrNull(chosen), text)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                AppLog.log("search", "sticker search failed: $text", e)
                failed = true
            }
            searched = true
            loading = false
        }
    }

    LaunchedEffect(Unit) { if (initialQuery.isNotBlank()) run() }

    StickySheet(onDismissRequest = onDismiss, modifier = modifier, fullHeight = true) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            StickySearchField(
                value = query,
                onValueChange = { query = it },
                hint = stringResource(R.string.sticker_search_hint),
                onSearch = { run() },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp)
            ) {
                FilterChip(selected = provider == ALL, onClick = { run(ALL) }, label = { Text(stringResource(R.string.gif_search_all)) })
                StickerProvider.entries.forEachIndexed { index, item ->
                    FilterChip(selected = provider == index, onClick = { run(index) }, label = { Text(item.label) })
                }
            }
            Text(
                text = stringResource(R.string.sticker_credits),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                results.isEmpty() -> if (searched) Text(
                    text = stringResource(if (failed) R.string.sticker_search_failed else R.string.gif_yt_no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(COLUMNS),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(results, key = { index, item -> "$index${item.full}" }) { _, item ->
                        StickyCard(onClick = { onPick(item.full) }, contentModifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                            GlideImage(
                                model = item.thumb,
                                contentDescription = item.title.ifBlank { null },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
