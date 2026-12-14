package com.example.data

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pdf_documents")
data class PdfDocumentEntity(
  @PrimaryKey val id: String,
  val title: String,
  val pageCount: Int,
  val fileSizeBytes: Long,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
  val editCount: Int = 0,
  val isEncrypted: Boolean = true
)

@Dao
interface PdfDocumentDao {
  @Query("SELECT * FROM pdf_documents ORDER BY updatedAtMillis DESC")
  fun observeAllDocuments(): Flow<List<PdfDocumentEntity>>

  @Query("SELECT * FROM pdf_documents WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): PdfDocumentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(document: PdfDocumentEntity)

  @Query("DELETE FROM pdf_documents WHERE id = :id")
  suspend fun deleteById(id: String)
}

@Database(entities = [PdfDocumentEntity::class], version = 1, exportSchema = false)
abstract class FolioDatabase : RoomDatabase() {
  abstract fun pdfDocumentDao(): PdfDocumentDao

  companion object {
    @Volatile
    private var INSTANCE: FolioDatabase? = null

    fun getInstance(context: Context): FolioDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          FolioDatabase::class.java,
          "foliopdf_vault.db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}
