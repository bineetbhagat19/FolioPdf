package com.example.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Manages AES-256-GCM encrypted PDF files and thumbnails inside app-private internal storage.
 */
class EncryptedVaultStorage(private val context: Context) {

  private val vaultDir: File
    get() = File(context.filesDir, "encrypted_vault").apply { if (!exists()) mkdirs() }

  private val renderTempDir: File
    get() = File(context.cacheDir, "render_session").apply { if (!exists()) mkdirs() }

  private val exportShareDir: File
    get() = File(context.cacheDir, "shared_pdfs").apply { if (!exists()) mkdirs() }

  fun saveEncryptedPdf(docId: String, pdfBytes: ByteArray) {
    val encrypted = KeystoreVaultCrypto.encrypt(pdfBytes)
    val target = File(vaultDir, "$docId.pdf.enc")
    val temp = File(vaultDir, "$docId.pdf.enc.tmp")
    temp.writeBytes(encrypted)
    if (!temp.renameTo(target)) {
      target.writeBytes(encrypted)
      temp.delete()
    }
  }

  fun readDecryptedPdf(docId: String): ByteArray {
    val file = File(vaultDir, "$docId.pdf.enc")
    require(file.exists()) { "Encrypted PDF not found for id=$docId" }
    return KeystoreVaultCrypto.decrypt(file.readBytes())
  }

  fun createTempRenderFile(docId: String, revision: Int, pdfBytes: ByteArray): File {
    val outFile = File(renderTempDir, "${docId}_r$revision.pdf")
    outFile.writeBytes(pdfBytes)
    return outFile
  }

  fun createExportShareFile(fileName: String, pdfBytes: ByteArray): File {
    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
    val outFile = File(exportShareDir, safeName)
    outFile.writeBytes(pdfBytes)
    return outFile
  }

  fun saveEncryptedThumbnail(docId: String, bitmap: Bitmap) {
    val baos = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 90, baos)
    val encrypted = KeystoreVaultCrypto.encrypt(baos.toByteArray())
    File(vaultDir, "$docId.thumb.enc").writeBytes(encrypted)
  }

  fun readDecryptedThumbnail(docId: String): Bitmap? {
    val file = File(vaultDir, "$docId.thumb.enc")
    if (!file.exists()) return null
    return runCatching {
      val decrypted = KeystoreVaultCrypto.decrypt(file.readBytes())
      BitmapFactory.decodeByteArray(decrypted, 0, decrypted.size)
    }.getOrNull()
  }

  fun deleteDocumentFiles(docId: String) {
    File(vaultDir, "$docId.pdf.enc").delete()
    File(vaultDir, "$docId.thumb.enc").delete()
    renderTempDir.listFiles()?.filter { it.name.startsWith("${docId}_") }?.forEach { it.delete() }
  }

  fun clearTempRenderCache() {
    renderTempDir.listFiles()?.forEach { it.delete() }
  }
}
