@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.gif

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.ui.components.StickySearchField
import com.aybrkaknc.sticky.stickers.animated.GifProvider
import com.aybrkaknc.sticky.stickers.animated.GifResult
import com.aybrkaknc.sticky.stickers.animated.GifSearch
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.util.AppLog
import com.bumptech.glide.integration.compose.GlideImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val PAGE = 24

/** Search popular GIF sites. [onPick] gets the link of the chosen GIF. */
@Composable
fun GifSearchSheet(onDismiss: () -> Unit, onPick: (link: String) -> Unit, modifier: Modifier = Modifier, initialQuery: String = "") {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var provider by rememberSaveable { mutableIntStateOf(ALL) }
    var results by remember { mutableStateOf<List<GifResult>>(emptyList()) }
    var shown by remember { mutableIntStateOf(PAGE) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun run(chosen: Int = provider) {
        val text = query.trim()
        if (text.isEmpty()) return
        job?.cancel()
        provider = chosen
        loading = true
        failed = false
        shown = PAGE
        job = scope.launch {
            try {
                results = GifSearch.search(GifProvider.entries.getOrNull(chosen), text)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                AppLog.log("search", "gif search failed: $text", e)
                failed = true
                results = emptyList()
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
                hint = stringResource(R.string.gif_search_hint),
                onSearch = { if (query.isNotBlank() && !loading) run() },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                FilterChip(selected = provider == ALL, onClick = { run(ALL) }, label = { Text(stringResource(R.string.gif_search_all)) })
                GifProvider.entries.forEachIndexed { index, item ->
                    FilterChip(
                        selected = provider == index,
                        onClick = { run(index) },
                        label = { Text(item.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            when {
                loading && results.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                results.isEmpty() -> if (searched) Text(
                    text = stringResource(if (failed) R.string.gif_url_failed else R.string.gif_yt_no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    itemsIndexed(results.take(shown), key = { index, item -> "$index${item.link}" }) { _, item ->
                        StickyCard(onClick = { onPick(item.link) }, contentModifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                            GlideImage(
                                model = item.thumb,
                                contentDescription = item.title.ifBlank { null },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (shown < results.size) item(span = { GridItemSpan(maxLineSpan) }) {
                        StickyTextButton(onClick = { shown += PAGE }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.gif_yt_more))
                        }
                    }
                }
            }
        }
    }
}

private const val ALL = -1
