package com.myhelper.app.core.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val fileType: String, // image, media, document, other
    val status: String, // queued, downloading, paused, completed, failed, cancelled
    val receivedBytes: Long,
    val totalBytes: Long,
    val speedBps: Long,
    val localUri: String?,
    val folder: String,
    val errorMessage: String?,
    val createdAt: Long,
    val completedAt: Long?
)

@Entity(tableName = "web_apps")
data class WebAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val colorHex: Long,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "custom_ai")
data class CustomAiEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val domain: String,
    val colorHex: Long,
    val createdAt: Long
)

@Entity(tableName = "notebook_notes")
data class NotebookNoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val isChecklist: Boolean,
    val itemsJson: String,
    val colorId: String,
    val pinned: Boolean,
    val archived: Boolean,
    val labelsCsv: String,
    val createdAt: Long,
    val updatedAt: Long,
    val extrasJson: String = "{}"
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}

@Dao
interface WebAppDao {
    @Query("SELECT * FROM web_apps ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WebAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: WebAppEntity)

    @Update
    suspend fun update(item: WebAppEntity)

    @Query("DELETE FROM web_apps WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM web_apps")
    suspend fun deleteAll()
}

@Dao
interface CustomAiDao {
    @Query("SELECT * FROM custom_ai ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<CustomAiEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CustomAiEntity)

    @Query("DELETE FROM custom_ai WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface NotebookNoteDao {
    @Query("SELECT * FROM notebook_notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NotebookNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NotebookNoteEntity)

    @Query("DELETE FROM notebook_notes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [DownloadEntity::class, WebAppEntity::class, CustomAiEntity::class, NotebookNoteEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun webAppDao(): WebAppDao
    abstract fun customAiDao(): CustomAiDao
    abstract fun notebookNoteDao(): NotebookNoteDao

    companion object {
        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notebook_notes ADD COLUMN extrasJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "my_helper.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
