package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import com.example.pdf.PdfEngine
import com.example.security.EncryptedVaultStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PdfVaultRepository(
  private val dao: PdfDocumentDao,
  private val storage: EncryptedVaultStorage,
  private val pdfEngine: PdfEngine
) {

  val documents: Flow<List<PdfDocumentEntity>> = dao.observeAllDocuments()

  suspend fun getDocument(docId: String): PdfDocumentEntity? = withContext(Dispatchers.IO) {
    dao.getById(docId)
  }

  suspend fun importPdfFromUri(context: Context, uri: Uri): PdfDocumentEntity =
    withContext(Dispatchers.IO) {
      val pdfBytes = pdfEngine.readPdfBytesFromUri(uri)
      val title = resolveDisplayName(context, uri)
      saveNewPdfBytes(title, pdfBytes)
    }

  suspend fun createSamplePdf(): PdfDocumentEntity = withContext(Dispatchers.IO) {
    val bytes = pdfEngine.createSamplePdfBytes()
    saveNewPdfBytes("Studio Design Brief.pdf", bytes)
  }

  suspend fun createTemplatePdf(kind: com.example.pdf.PdfTemplateKind): PdfDocumentEntity =
    withContext(Dispatchers.IO) {
      val bytes = pdfEngine.createTemplatePdfBytes(kind)
      saveNewPdfBytes(kind.defaultTitle, bytes)
    }

  suspend fun saveNewPdfBytes(title: String, pdfBytes: ByteArray): PdfDocumentEntity =
    withContext(Dispatchers.IO) {
      val docId = UUID.randomUUID().toString()
      val pageCount = pdfEngine.readPageCount(pdfBytes)
      val now = System.currentTimeMillis()
      storage.saveEncryptedPdf(docId, pdfBytes)
      generateAndSaveThumbnail(docId, pdfBytes)

      val entity = PdfDocumentEntity(
        id = docId,
        title = title.ifBlank { "Untitled.pdf" },
        pageCount = pageCount,
        fileSizeBytes = pdfBytes.size.toLong(),
        createdAtMillis = now,
        updatedAtMillis = now,
        editCount = 0,
        isEncrypted = true
      )
      dao.upsert(entity)
      entity
    }

  suspend fun loadDecryptedPdfBytes(docId: String): ByteArray = withContext(Dispatchers.IO) {
    storage.readDecryptedPdf(docId)
  }

  suspend fun saveEditedPdfBytes(
    docId: String,
    updatedBytes: ByteArray,
    incrementEditCount: Boolean = true
  ): PdfDocumentEntity = withContext(Dispatchers.IO) {
    val existing = dao.getById(docId) ?: error("Document not found")
    val pageCount = pdfEngine.readPageCount(updatedBytes)
    storage.saveEncryptedPdf(docId, updatedBytes)
    generateAndSaveThumbnail(docId, updatedBytes)

    val updated = existing.copy(
      pageCount = pageCount,
      fileSizeBytes = updatedBytes.size.toLong(),
      updatedAtMillis = System.currentTimeMillis(),
      editCount = if (incrementEditCount) existing.editCount + 1 else existing.editCount
    )
    dao.upsert(updated)
    updated
  }

  suspend fun renameDocument(docId: String, newTitle: String) = withContext(Dispatchers.IO) {
    val existing = dao.getById(docId) ?: return@withContext
    val sanitized = newTitle.trim().let {
      if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf"
    }
    dao.upsert(existing.copy(title = sanitized, updatedAtMillis = System.currentTimeMillis()))
  }

  suspend fun deleteDocument(docId: String) = withContext(Dispatchers.IO) {
    dao.deleteById(docId)
    storage.deleteDocumentFiles(docId)
  }

  suspend fun readThumbnail(docId: String): Bitmap? = withContext(Dispatchers.IO) {
    storage.readDecryptedThumbnail(docId)
  }

  suspend fun createTempRenderFile(docId: String, revision: Int, pdfBytes: ByteArray): File =
    withContext(Dispatchers.IO) {
      storage.createTempRenderFile(docId, revision, pdfBytes)
    }

  suspend fun createShareFile(title: String, pdfBytes: ByteArray): File =
    withContext(Dispatchers.IO) {
      storage.createExportShareFile(title, pdfBytes)
    }

  suspend fun exportToUri(context: Context, uri: Uri, pdfBytes: ByteArray) =
    withContext(Dispatchers.IO) {
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(pdfBytes)
        out.flush()
      } ?: error("Unable to write to destination")
    }

  suspend fun clearRenderCache() = withContext(Dispatchers.IO) {
    storage.clearTempRenderCache()
  }

  private fun generateAndSaveThumbnail(docId: String, pdfBytes: ByteArray) {
    runCatching {
      val tmp = storage.createTempRenderFile("${docId}_thumb", 0, pdfBytes)
      val bmp = pdfEngine.renderPageToBitmap(tmp, pageIndex = 0, targetWidthPx = 420)
      storage.saveEncryptedThumbnail(docId, bmp)
      tmp.delete()
    }
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String {
    var name: String? = null
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) {
        name = cursor.getString(idx)
      }
    }
    return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Document.pdf"
  }
}
