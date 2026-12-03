package com.aybrkaknc.sticky.screens

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.safeBack
import com.aybrkaknc.sticky.util.uriSaver
import com.aybrkaknc.sticky.util.useAsInput

@Destination<RootGraph>
@Composable
fun EditPackScreen(packId: Long) {
    val context = LocalContext.current
    val pack by Database.pack(packId).collectAsState(initial = null)

    pack?.let { actualPack ->
        val navigator = LocalNavigator.current

        var name by rememberSaveable { mutableStateOf(actualPack.pack.name) }
        var publisher by rememberSaveable { mutableStateOf(actualPack.pack.publisher) }
        var imageUri by rememberSaveable(stateSaver = uriSaver) {
            mutableStateOf(
                context.resolveStickerImage(
                    actualPack.pack.trayImageFile
                ).toUri()
            )
        }

        PackEditorScreen(
            title = stringResource(R.string.format_edit, actualPack.pack.name),
            name = name,
            setName = { name = it },
            publisher = publisher,
            setPublisher = { publisher = it },
            imageUri = imageUri,
            setImageUri = { imageUri = it },
            onSave = {
                imageUri?.useAsInput("image/*") {
                    StickerRepository.updatePack(
                        packId,
                        name,
                        publisher,
                        BitmapFactory.decodeStream(it)
                    )
                    navigator.safeBack()
                }
            }
        )
    }
}
