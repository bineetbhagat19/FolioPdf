package com.example.pdf

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class PdfFontFamilyOption(val displayName: String) {
  HELVETICA("Sans (Helvetica)"),
  TIMES("Serif (Times)"),
  COURIER("Mono (Courier)")
}

enum class EditorTool {
  SELECT,
  RECOGNIZE,
  ADD_TEXT,
  ADD_IMAGE,
  PEN,
  HIGHLIGHT,
  SIGN,
  WHITEOUT
}

enum class PdfTemplateKind(val defaultTitle: String) {
  INVOICE("Invoice_Template.pdf"),
  AGREEMENT("Service_Agreement.pdf"),
  RESUME("Executive_Resume.pdf"),
  PROPOSAL("Project_Proposal.pdf"),
  BLANK("Blank_Document.pdf")
}

data class NormalizedRect(
  val left: Float,
  val top: Float,
  val width: Float,
  val height: Float
) {
  val right: Float get() = left + width
  val bottom: Float get() = top + height

  fun contains(normX: Float, normY: Float, pad: Float = 0.012f): Boolean {
    return normX >= (left - pad) &&
      normX <= (right + pad) &&
      normY >= (top - pad) &&
      normY <= (bottom + pad)
  }
}

data class PdfTextElement(
  val id: String,
  val pageIndex: Int,
  val text: String,
  val bounds: NormalizedRect,
  val fontSizePt: Float,
  val fontName: String,
  val baselineNormY: Float
)

data class PdfImageElement(
  val id: String,
  val pageIndex: Int,
  val bounds: NormalizedRect,
  val pixelWidth: Int,
  val pixelHeight: Int,
  val xObjectName: String?,
  val occurrenceIndex: Int,
  val previewBitmap: Bitmap?
)

data class PdfPageInspection(
  val pageIndex: Int,
  val pageWidthPt: Float,
  val pageHeightPt: Float,
  val rotationDeg: Int,
  val textElements: List<PdfTextElement>,
  val imageElements: List<PdfImageElement>
)

data class TextEditRequest(
  val pageIndex: Int,
  val originalBounds: NormalizedRect?, // null when inserting brand new text
  val text: String,
  val targetBounds: NormalizedRect,
  val fontSizePt: Float,
  val fontFamily: PdfFontFamilyOption,
  val isBold: Boolean,
  val isItalic: Boolean,
  val textColorArgb: Int = Color(0xFF0F172A).toArgb(),
  val maskBackgroundArgb: Int = Color.White.toArgb(),
  val maskOriginalArea: Boolean = true
)

data class ImageEditRequest(
  val pageIndex: Int,
  val targetElement: PdfImageElement?, // null when inserting a brand new image
  val newBitmap: Bitmap?, // null when deleting or only moving/resizing existing image
  val targetBounds: NormalizedRect,
  val rotationDegrees: Float = 0f,
  val deleteOnly: Boolean = false
)

data class NormalizedPoint(
  val x: Float,
  val y: Float
)

data class PdfStrokePath(
  val points: List<NormalizedPoint>,
  val colorArgb: Int,
  val strokeWidthPt: Float,
  val isHighlight: Boolean = false
)

data class InkDrawRequest(
  val pageIndex: Int,
  val strokes: List<PdfStrokePath>
)

enum class PageOperation {
  ROTATE_90_CW,
  ADD_BLANK_PAGE_AFTER,
  DELETE_CURRENT_PAGE
}
