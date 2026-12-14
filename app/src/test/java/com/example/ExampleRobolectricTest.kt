package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.pdf.ImageEditRequest
import com.example.pdf.NormalizedRect
import com.example.pdf.PageOperation
import com.example.pdf.PdfEngine
import com.example.pdf.PdfFontFamilyOption
import com.example.pdf.TextEditRequest
import com.example.security.EncryptedVaultStorage
import com.example.security.KeystoreVaultCrypto
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
  }

  @Test
  fun `app name matches FolioPDF`() {
    assertEquals("FolioPDF", context.getString(R.string.app_name))
  }

  @Test
  fun `vault crypto encrypts and decrypts PDF bytes accurately`() {
    val sample = "FolioPDF-Encrypted-Payload-123".toByteArray()
    val encrypted = KeystoreVaultCrypto.encrypt(sample)
    val decrypted = KeystoreVaultCrypto.decrypt(encrypted)
    assertArrayEquals(sample, decrypted)
  }

  @Test
  fun `pdf engine creates inspects and edits text and images offline`() {
    val engine = PdfEngine(context)
    val pdfBytes = engine.createSamplePdfBytes()
    assertEquals(2, engine.readPageCount(pdfBytes))

    val page1 = engine.inspectPage(pdfBytes, 0)
    assertTrue("Should detect text elements on sample PDF", page1.textElements.isNotEmpty())
    assertTrue("Should detect embedded image on sample PDF", page1.imageElements.isNotEmpty())

    // Edit first detected text element
    val targetText = page1.textElements.first()
    val afterTextEdit = engine.applyTextEdit(
      pdfBytes,
      TextEditRequest(
        pageIndex = 0,
        originalBounds = targetText.bounds,
        text = "Updated Studio Header",
        targetBounds = targetText.bounds,
        fontSizePt = 18f,
        fontFamily = PdfFontFamilyOption.HELVETICA,
        isBold = true,
        isItalic = false
      )
    )
    val inspectedAfterText = engine.inspectPage(afterTextEdit, 0)
    assertTrue(
      "Modified PDF should contain updated text",
      inspectedAfterText.textElements.any { it.text.contains("Updated Studio Header") }
    )

    // Replace existing image and insert a new image
    val targetImg = page1.imageElements.first()
    val replacementBmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.CYAN)
    }
    val afterImgEdit = engine.applyImageEdit(
      afterTextEdit,
      ImageEditRequest(
        pageIndex = 0,
        targetElement = targetImg,
        newBitmap = replacementBmp,
        targetBounds = targetImg.bounds
      )
    )
    val inspectedAfterImg = engine.inspectPage(afterImgEdit, 0)
    assertTrue(
      "Modified PDF should preserve embedded image count",
      inspectedAfterImg.imageElements.isNotEmpty()
    )

    // Test page addition + encrypted storage round-trip
    val afterAddPage = engine.applyPageOperation(afterImgEdit, 0, PageOperation.ADD_BLANK_PAGE_AFTER)
    assertEquals(3, engine.readPageCount(afterAddPage))

    val storage = EncryptedVaultStorage(context)
    storage.saveEncryptedPdf("test_doc", afterAddPage)
    val loaded = storage.readDecryptedPdf("test_doc")
    assertArrayEquals(afterAddPage, loaded)
    storage.deleteDocumentFiles("test_doc")
  }
}
