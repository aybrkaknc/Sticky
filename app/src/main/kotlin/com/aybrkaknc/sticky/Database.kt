package com.aybrkaknc.sticky

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlinx.coroutines.runBlocking
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.models.Sticker
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.models.StickerPackWithStickers

/** Gives every existing pack a stable id, so cloud backups can recognise it later. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE StickerPack ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
        val ids = db.query("SELECT id FROM StickerPack").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) }
        }
        ids.forEach { id ->
            db.execSQL("UPDATE StickerPack SET uuid = ? WHERE id = ?", arrayOf<Any>(UUID.randomUUID().toString(), id))
        }
    }
}

/** Lets a sticker carry a name chosen by the user. Empty means unnamed. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Sticker ADD COLUMN name TEXT NOT NULL DEFAULT ''")
    }
}

/** Adds the picture library: every sticker already in a pack becomes a library picture. No file is touched. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `Media` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`uuid` TEXT NOT NULL, `fileName` TEXT NOT NULL, `emojis` TEXT NOT NULL, `size` INTEGER NOT NULL, " +
                "`animated` INTEGER NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("ALTER TABLE Sticker ADD COLUMN mediaId INTEGER NOT NULL DEFAULT 0")
        val ids = db.query("SELECT id FROM Sticker ORDER BY id").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) }
        }
        ids.forEach { id ->
            db.execSQL(
                "INSERT INTO Media (uuid, fileName, emojis, size, animated, name, createdAt) " +
                    "SELECT ?, s.imageFileName, s.emojis, s.size, p.animatedStickerPack, s.name, s.id " +
                    "FROM Sticker s JOIN StickerPack p ON p.id = s.packId WHERE s.id = ?",
                arrayOf<Any>(UUID.randomUUID().toString(), id)
            )
            db.execSQL("UPDATE Sticker SET mediaId = last_insert_rowid() WHERE id = ?", arrayOf<Any>(id))
        }
    }
}

@Database(
    entities = [StickerPack::class, Sticker::class, Media::class],
    version = 4
)
@TypeConverters(StringListTypeConverter::class)
abstract class DatabaseCreator : RoomDatabase() {
    abstract val dao: DatabaseAccessor
}

@Suppress("TooManyFunctions")
@Dao
interface DatabaseAccessor {
    companion object {
        lateinit var instance: DatabaseCreator
        private var isInitialized = false

        fun init(context: Context) {
            if (isInitialized) return
            instance = Room.databaseBuilder(
                context = context.applicationContext,
                klass = DatabaseCreator::class.java,
                name = "database.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
            isInitialized = true
        }
    }

    @Transaction
    @Query("SELECT * FROM StickerPack")
    fun getPacks(): Flow<List<StickerPackWithStickers>>

    @Transaction
    @Query("SELECT * FROM StickerPack")
    fun getPacksBlocking(): List<StickerPackWithStickers>

    @Transaction
    @Query("SELECT * FROM StickerPack WHERE id = :id")
    fun pack(id: Long): Flow<StickerPackWithStickers?>

    @Transaction
    @Query("SELECT * FROM StickerPack WHERE id = :id")
    fun packBlocking(id: Long): StickerPackWithStickers

    @Query("SELECT * FROM StickerPack WHERE id = :id")
    fun packOrNull(id: Long): StickerPack?

    @Query("UPDATE StickerPack SET imageDataVersion = imageDataVersion + 1 WHERE id = :id")
    fun incrementPack(id: Long)

    @Query("SELECT * FROM Sticker WHERE packId = :packId ORDER BY id")
    fun entries(packId: Long): List<Sticker>

    @Query("SELECT * FROM Sticker WHERE mediaId = :mediaId")
    fun entriesOfMedia(mediaId: Long): List<Sticker>

    @Query("SELECT * FROM Media ORDER BY createdAt DESC, id DESC")
    fun library(): Flow<List<Media>>

    @Query("SELECT * FROM Media ORDER BY createdAt DESC, id DESC")
    fun libraryBlocking(): List<Media>

    @Query("SELECT * FROM Media WHERE id = :id")
    fun media(id: Long): Flow<Media?>

    @Query("SELECT * FROM Media WHERE id = :id")
    fun mediaBlocking(id: Long): Media?

    @Query("SELECT * FROM Media WHERE uuid = :uuid LIMIT 1")
    fun mediaByUuid(uuid: String): Media?

    @Query("SELECT (SELECT COUNT(*) FROM Media WHERE fileName = :name) + (SELECT COUNT(*) FROM Sticker WHERE imageFileName = :name)")
    fun fileUses(name: String): Int

    @Insert
    fun insert(media: Media): Long

    @Update
    fun update(media: Media)

    @Delete
    fun delete(media: Media)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(stickerPack: StickerPack): Long

    @Update
    fun update(stickerPack: StickerPack)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(sticker: Sticker): Long

    @Update
    fun update(sticker: Sticker)

    @Delete
    fun delete(stickerPack: StickerPack)

    @Delete
    fun delete(sticker: Sticker)
}

object Database : DatabaseAccessor by DatabaseAccessor.instance.dao {
    fun transaction(block: suspend com.aybrkaknc.sticky.Database.() -> Unit) =
        DatabaseAccessor.instance.transactionExecutor.execute {
            runBlocking { this@Database.block() }
        }
}

@TypeConverters
class StringListTypeConverter {
    @TypeConverter
    fun toList(string: String) = string.split(", ")

    @TypeConverter
    fun toString(list: List<String>) = list.joinToString(separator = ", ")
}
