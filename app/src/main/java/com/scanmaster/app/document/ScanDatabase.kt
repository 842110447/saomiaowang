package com.scanmaster.app.document

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun allDocuments(): Flow<List<ScanDocument>>

    @Query("SELECT * FROM documents WHERE id = :docId")
    suspend fun documentById(docId: Long): ScanDocument?

    @Query("SELECT * FROM pages WHERE documentId = :docId ORDER BY orderIndex ASC")
    fun pagesOf(docId: Long): Flow<List<ScanPageEntity>>

    @Query("SELECT * FROM pages WHERE documentId = :docId ORDER BY orderIndex ASC")
    suspend fun pagesOfOnce(docId: Long): List<ScanPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: ScanDocument): Long

    @Update
    suspend fun updateDocument(doc: ScanDocument)

    @Delete
    suspend fun deleteDocument(doc: ScanDocument)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPage(page: ScanPageEntity)

    @Update
    suspend fun updatePage(page: ScanPageEntity)

    @Query("DELETE FROM pages WHERE id = :pageId")
    suspend fun deletePage(pageId: Long)
}

@Database(entities = [ScanDocument::class, ScanPageEntity::class], version = 1, exportSchema = false)
abstract class ScanDatabase : RoomDatabase() {
    abstract fun dao(): ScanDao

    companion object {
        @Volatile
        private var instance: ScanDatabase? = null

        fun get(context: Context): ScanDatabase = instance ?: synchronized(this) {
            Room.databaseBuilder(
                context.applicationContext,
                ScanDatabase::class.java,
                "scanmaster.db"
            ).build().also { instance = it }
        }
    }
}
