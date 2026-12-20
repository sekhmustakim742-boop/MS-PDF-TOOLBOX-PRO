package com.example.core.database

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

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val filePath: String,
    val sizeBytes: Long,
    val pageCount: Int = 1,
    val mimeType: String = "application/pdf",
    val sha256Hash: String = "",
    val isFavourite: Boolean = false,
    val isTrashed: Boolean = false,
    val isEncrypted: Boolean = false,
    val lastToolUsed: String = "IMPORT",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val trashedAt: Long? = null
)

@Entity(tableName = "history_entries")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val toolName: String,
    val inputFileName: String,
    val outputFileName: String,
    val outputFilePath: String,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val pageCount: Int,
    val status: String, // "SUCCESS", "WARNING", "FAILED"
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE isTrashed = 0 ORDER BY updatedAt DESC")
    fun observeActiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 0 AND isFavourite = 1 ORDER BY updatedAt DESC")
    fun observeFavouriteDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM documents WHERE isTrashed = 0 AND isFavourite = 1")
    fun observeFavouriteCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM documents WHERE isTrashed = 0")
    fun observeRecentCount(): Flow<Int>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE filePath = :path LIMIT 1")
    suspend fun getByPath(path: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: DocumentEntity): Long

    @Update
    suspend fun update(doc: DocumentEntity)

    @Query("UPDATE documents SET isFavourite = :fav, updatedAt = :now WHERE id = :id")
    suspend fun setFavourite(id: Long, fav: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET isTrashed = 1, trashedAt = :now WHERE id = :id")
    suspend fun moveToTrash(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET isTrashed = 0, trashedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restoreFromTrash(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET name = :newName, filePath = :newPath, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, newName: String, newPath: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deletePermanently(id: Long)

    @Query("DELETE FROM documents WHERE isTrashed = 1")
    suspend fun emptyTrash()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_entries ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity): Long

    @Query("DELETE FROM history_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history_entries")
    suspend fun clearAll()
}

@Database(
    entities = [DocumentEntity::class, HistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ms_pdf_toolbox_pro.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
