package com.aybrkaknc.sticky.models

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.aybrkaknc.sticky.stickers.whatsapp.WHATSAPP_ANDROID_LINK
import com.aybrkaknc.sticky.stickers.whatsapp.WHATSAPP_APPLE_LINK
import java.util.UUID

@Entity
data class StickerPack(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val publisher: String,
    val trayImageFile: String,
    val publisherEmail: String = "",
    val publisherWebsite: String = "",
    val privacyPolicyWebsite: String = "",
    val licenseAgreementWebsite: String = "",
    val imageDataVersion: Long = 1,
    val avoidCache: Boolean = false,
    val animatedStickerPack: Boolean = false,
    val iosAppStoreLink: String = WHATSAPP_APPLE_LINK,
    val androidPlayStoreLink: String = WHATSAPP_ANDROID_LINK,
    @ColumnInfo(defaultValue = "")
    val uuid: String = UUID.randomUUID().toString()
)

/** One picture of the library. Packs hold [Sticker] rows that point back to it. */
@Entity
data class Media(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val fileName: String,
    val emojis: List<String>,
    val size: Long,
    val animated: Boolean,
    val name: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** A library picture inside a pack. [imageFileName] is the file WhatsApp gets for this pack. */
@Entity(
    foreignKeys = [
        ForeignKey(
            entity = StickerPack::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["packId"])]
)
data class Sticker(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packId: Long,
    val imageFileName: String,
    val emojis: List<String>,
    val size: Long,
    @ColumnInfo(defaultValue = "")
    val name: String = "",
    @ColumnInfo(defaultValue = "0")
    val mediaId: Long = 0
)

data class StickerPackWithStickers(
    @Embedded val pack: StickerPack,
    @Relation(
        parentColumn = "id",
        entityColumn = "packId"
    )
    val stickers: List<Sticker>
) {
    val totalSize get() = stickers.sumOf { it.size }
}
