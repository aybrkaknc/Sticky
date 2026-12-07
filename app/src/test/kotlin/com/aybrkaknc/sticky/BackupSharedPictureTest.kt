package com.aybrkaknc.sticky

import com.aybrkaknc.sticky.backup.Backup
import com.aybrkaknc.sticky.backup.Manifest
import com.aybrkaknc.sticky.backup.Pack
import com.aybrkaknc.sticky.backup.Sticker
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.UUID

class BackupSharedPictureTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun pack(id: UUID) = Pack.Meta(
        id = id, name = "p", author = "a", email = "", website = "", privacyPolicy = "", licenseAgreement = "",
        iconFile = "tray.webp", version = 1, avoidCache = false, animated = false, appStoreLink = "", playStoreLink = ""
    )

    @Test
    fun onePictureInTwoPacksSurvivesARoundTrip() {
        val tray = folder.newFile("tray.webp").apply { writeText("tray") }
        val picture = folder.newFile("picture.webp").apply { writeText("picture") }
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val id = UUID.randomUUID()

        val zip = Backup.backup(
            meta = Manifest.Meta(author = "a", date = 0),
            packs = mapOf(pack(first) to tray, pack(second) to tray),
            stickers = listOf(first, second).associate {
                Sticker.Meta(id = id, packId = it, iconFile = picture.name, emojis = listOf("x"), name = "cat", animated = false) to picture
            }
        )
        val restored = Backup.restore(zip.inputStream())

        assertEquals(2, restored.packs.size)
        assertEquals(2, restored.stickers.size)
        assertEquals(listOf("cat", "cat"), restored.stickers.keys.map { it.name })
        assertEquals(listOf("picture", "picture"), restored.stickers.values.map { it.decodeToString() })
    }
}
