package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.contentstream.PDFGraphicsStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Core offline PDF inspection, rendering, and native modification engine built on
 * PDFBox-Android and Android PdfRenderer.
 */
class PdfEngine(private val context: Context) {

  fun readPageCount(pdfBytes: ByteArray): Int {
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      return doc.numberOfPages
    }
  }

  fun readPdfBytesFromUri(uri: Uri): ByteArray {
    return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
      ?: error("Unable to open selected PDF file")
  }

  fun decodeScaledBitmapFromUri(uri: Uri, maxDim: Int = 1400): Bitmap {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
      ?: error("Unable to open selected image")
    val boundsOpts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
    var sample = 1
    while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
      sample *= 2
    }
    val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
      ?: error("Unsupported image format")
    return scaleBitmapIfNeeded(decoded, maxDim)
  }

  fun renderPageToBitmap(tempPdfFile: File, pageIndex: Int, targetWidthPx: Int = 1440): Bitmap {
    ParcelFileDescriptor.open(tempPdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
      PdfRenderer(pfd).use { renderer ->
        val safeIdx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
        renderer.openPage(safeIdx).use { page ->
          val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
          val w = targetWidthPx.coerceIn(320, 2000)
          val h = (w * aspect).roundToInt().coerceAtLeast(1)
          val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
          bitmap.eraseColor(android.graphics.Color.WHITE)
          page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
          return bitmap
        }
      }
    }
  }

  fun inspectPage(pdfBytes: ByteArray, pageIndex: Int): PdfPageInspection {
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
      val page = doc.getPage(safeIdx)
      val box = page.cropBox ?: page.mediaBox
      val rot = ((page.rotation % 360) + 360) % 360
      val displayW = if (rot == 90 || rot == 270) box.height else box.width
      val displayH = if (rot == 90 || rot == 270) box.width else box.height

      val textElements = extractTextElements(doc, safeIdx, displayW, displayH)
      val imageElements = extractImageElements(page, safeIdx, box, rot)

      return PdfPageInspection(
        pageIndex = safeIdx,
        pageWidthPt = displayW,
        pageHeightPt = displayH,
        rotationDeg = rot,
        textElements = textElements,
        imageElements = imageElements
      )
    }
  }

  private fun extractTextElements(
    doc: PDDocument,
    pageIndex: Int,
    displayW: Float,
    displayH: Float
  ): List<PdfTextElement> {
    val results = mutableListOf<PdfTextElement>()
    val stripper = object : PDFTextStripper() {
      init {
        startPage = pageIndex + 1
        endPage = pageIndex + 1
        sortByPosition = true
      }

      override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
        if (text.isBlank() || textPositions.isEmpty()) return

        // Split into horizontal segments if large column gaps exist
        val segments = mutableListOf<MutableList<TextPosition>>()
        var current = mutableListOf<TextPosition>()
        for (pos in textPositions) {
          if (current.isEmpty()) {
            current.add(pos)
          } else {
            val prev = current.last()
            val gap = pos.xDirAdj - (prev.xDirAdj + prev.widthDirAdj)
            val threshold = max(prev.widthOfSpace * 3.0f, prev.fontSizeInPt * 1.4f)
            if (gap > threshold) {
              segments.add(current)
              current = mutableListOf(pos)
            } else {
              current.add(pos)
            }
          }
        }
        if (current.isNotEmpty()) segments.add(current)

        for (seg in segments) {
          val str = seg.joinToString("") { it.unicode }.trim()
          if (str.isEmpty()) continue
          val minX = seg.minOf { it.xDirAdj }
          val maxX = seg.maxOf { it.xDirAdj + it.widthDirAdj }
          val avgBaseline = seg.map { it.yDirAdj }.average().toFloat()
          val avgFontSize = seg.map { it.fontSizeInPt }.average().toFloat().coerceIn(6f, 96f)
          val maxHeight = seg.maxOf { max(it.heightDir, it.fontSizeInPt * 0.9f) }

          val topPt = (avgBaseline - maxHeight * 0.95f).coerceIn(0f, displayH)
          val bottomPt = (avgBaseline + maxHeight * 0.25f).coerceIn(topPt + 2f, displayH)
          val normLeft = (minX / displayW).coerceIn(0f, 0.98f)
          val normTop = (topPt / displayH).coerceIn(0f, 0.98f)
          val normWidth = ((maxX - minX) / displayW).coerceIn(0.02f, 1f - normLeft)
          val normHeight = ((bottomPt - topPt) / displayH).coerceIn(0.015f, 1f - normTop)

          results.add(
            PdfTextElement(
              id = "txt_${pageIndex}_${results.size}",
              pageIndex = pageIndex,
              text = str,
              bounds = NormalizedRect(normLeft, normTop, normWidth, normHeight),
              fontSizePt = avgFontSize,
              fontName = seg.firstOrNull()?.font?.name ?: "Helvetica",
              baselineNormY = (avgBaseline / displayH).coerceIn(0f, 1f)
            )
          )
        }
      }
    }
    runCatching { stripper.getText(doc) }
    return results
  }

  private fun extractImageElements(
    page: PDPage,
    pageIndex: Int,
    box: PDRectangle,
    rotationDeg: Int
  ): List<PdfImageElement> {
    val images = mutableListOf<PdfImageElement>()
    val occurrenceMap = mutableMapOf<String, Int>()
    var activeXObjectName: String? = null

    val engine = object : PDFGraphicsStreamEngine(page) {
      override fun processOperator(operator: Operator, arguments: MutableList<COSBase>) {
        if (operator.name == "Do" && arguments.isNotEmpty() && arguments[0] is COSName) {
          activeXObjectName = (arguments[0] as COSName).name
        } else {
          activeXObjectName = null
        }
        super.processOperator(operator, arguments)
      }

      override fun drawImage(pdImage: PDImage) {
        val ctm = graphicsState.currentTransformationMatrix
        val p0 = ctm.transformPoint(0f, 0f)
        val p1 = ctm.transformPoint(1f, 0f)
        val p2 = ctm.transformPoint(0f, 1f)
        val p3 = ctm.transformPoint(1f, 1f)

        val minPdfX = min(min(p0.x, p1.x), min(p2.x, p3.x))
        val maxPdfX = max(max(p0.x, p1.x), max(p2.x, p3.x))
        val minPdfY = min(min(p0.y, p1.y), min(p2.y, p3.y))
        val maxPdfY = max(max(p0.y, p1.y), max(p2.y, p3.y))

        val rect = pdfRectToDisplayNormRect(
          minPdfX, minPdfY, maxPdfX, maxPdfY, box, rotationDeg
        )
        if (rect.width < 0.01f || rect.height < 0.01f) return

        val xName = activeXObjectName
        val occ = if (xName != null) {
          val count = occurrenceMap.getOrDefault(xName, 0)
          occurrenceMap[xName] = count + 1
          count
        } else 0

        val preview = runCatching {
          pdImage.image?.let { scaleBitmapIfNeeded(it, 720) }
        }.getOrNull()

        images.add(
          PdfImageElement(
            id = "img_${pageIndex}_${images.size}",
            pageIndex = pageIndex,
            bounds = rect,
            pixelWidth = pdImage.width,
            pixelHeight = pdImage.height,
            xObjectName = xName,
            occurrenceIndex = occ,
            previewBitmap = preview
          )
        )
      }

      override fun appendRectangle(p0: PointF, p1: PointF, p2: PointF, p3: PointF) {}
      override fun clip(windingRule: android.graphics.Path.FillType) {}
      override fun moveTo(x: Float, y: Float) {}
      override fun lineTo(x: Float, y: Float) {}
      override fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {}
      override fun getCurrentPoint(): PointF = PointF(0f, 0f)
      override fun closePath() {}
      override fun endPath() {}
      override fun strokePath() {}
      override fun fillPath(windingRule: android.graphics.Path.FillType) {}
      override fun fillAndStrokePath(windingRule: android.graphics.Path.FillType) {}
      override fun shadingFill(shadingName: COSName) {}
    }

    runCatching { engine.processPage(page) }
    return images
  }

  fun applyTextEdit(pdfBytes: ByteArray, request: TextEditRequest): ByteArray {
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      val page = doc.getPage(request.pageIndex.coerceIn(0, doc.numberOfPages - 1))
      val box = page.cropBox ?: page.mediaBox
      val rot = ((page.rotation % 360) + 360) % 360
      val font = resolvePdfFont(request.fontFamily, request.isBold, request.isItalic)

      PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
        // 1. Mask original text region if replacing or deleting existing text
        if (request.originalBounds != null && request.maskOriginalArea) {
          val pad = 0.004f
          val padded = NormalizedRect(
            left = (request.originalBounds.left - pad).coerceAtLeast(0f),
            top = (request.originalBounds.top - pad).coerceAtLeast(0f),
            width = (request.originalBounds.width + pad * 2f).coerceAtMost(1f),
            height = (request.originalBounds.height + pad * 2f).coerceAtMost(1f)
          )
          val pdfRect = displayNormRectToPdfRect(padded, box, rot)
          val bg = request.maskBackgroundArgb
          cs.saveGraphicsState()
          cs.setNonStrokingColor(
            android.graphics.Color.red(bg) / 255f,
            android.graphics.Color.green(bg) / 255f,
            android.graphics.Color.blue(bg) / 255f
          )
          cs.addRect(pdfRect.lowerLeftX, pdfRect.lowerLeftY, pdfRect.width, pdfRect.height)
          cs.fill()
          cs.restoreGraphicsState()
        }

        // 2. Write new/edited text lines cleanly inside PDF content stream
        val cleanedText = request.text.trimEnd()
        if (cleanedText.isNotEmpty()) {
          val lines = cleanedText.split("\n")
          val fg = request.textColorArgb
          val fontSize = request.fontSizePt.coerceIn(6f, 96f)
          val lineSpacing = fontSize * 1.25f

          cs.saveGraphicsState()
          cs.setNonStrokingColor(
            android.graphics.Color.red(fg) / 255f,
            android.graphics.Color.green(fg) / 255f,
            android.graphics.Color.blue(fg) / 255f
          )

          // Start baseline near top-left of targetBounds (+ ~0.82 * fontSize down from top)
          val displayW = if (rot == 90 || rot == 270) box.height else box.width
          val displayH = if (rot == 90 || rot == 270) box.width else box.height
          val firstBaselineNormY = (request.targetBounds.top + (fontSize * 0.85f) / displayH)
            .coerceIn(0.01f, 0.99f)

          lines.forEachIndexed { idx, rawLine ->
            val safeLine = sanitizeForWinAnsi(rawLine)
            val lineNormY = (firstBaselineNormY + (idx * lineSpacing) / displayH)
            if (lineNormY <= 0.99f && safeLine.isNotEmpty()) {
              val anchor = displayNormPointToPdfPoint(request.targetBounds.left, lineNormY, box, rot)
              cs.beginText()
              cs.setFont(font, fontSize)
              if (rot == 0) {
                cs.newLineAtOffset(anchor.x, anchor.y)
              } else {
                cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(rot.toDouble()), anchor.x, anchor.y))
              }
              cs.showText(safeLine)
              cs.endText()
            }
          }
          cs.restoreGraphicsState()
        }
      }

      val out = ByteArrayOutputStream()
      doc.save(out)
      return out.toByteArray()
    }
  }

  fun applyImageEdit(pdfBytes: ByteArray, request: ImageEditRequest): ByteArray {
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      val page = doc.getPage(request.pageIndex.coerceIn(0, doc.numberOfPages - 1))
      val box = page.cropBox ?: page.mediaBox
      val rot = ((page.rotation % 360) + 360) % 360

      val target = request.targetElement

      // Case 1: In-place replacement of existing XObject when position & size did not change significantly
      if (target != null && !request.deleteOnly && request.newBitmap != null &&
        target.xObjectName != null &&
        abs(target.bounds.left - request.targetBounds.left) < 0.015f &&
        abs(target.bounds.top - request.targetBounds.top) < 0.015f &&
        abs(target.bounds.width - request.targetBounds.width) < 0.015f &&
        abs(target.bounds.height - request.targetBounds.height) < 0.015f &&
        request.rotationDegrees == 0f
      ) {
        val pdImg = createPdImage(doc, request.newBitmap)
        page.resources.put(COSName.getPDFName(target.xObjectName), pdImg)
        val out = ByteArrayOutputStream()
        doc.save(out)
        return out.toByteArray()
      }

      // Case 2: Delete or Move/Resize existing image -> remove its Do operator if XObject, or mask if inline
      var removedNativeDo = false
      if (target != null && target.xObjectName != null) {
        removedNativeDo = removeImageDoOperator(doc, page, target.xObjectName, target.occurrenceIndex)
      }

      PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
        if (target != null && !removedNativeDo) {
          // Inline image or fallback: paint clean white mask over original bounds
          val pdfOldRect = displayNormRectToPdfRect(target.bounds, box, rot)
          cs.saveGraphicsState()
          cs.setNonStrokingColor(1f, 1f, 1f)
          cs.addRect(pdfOldRect.lowerLeftX, pdfOldRect.lowerLeftY, pdfOldRect.width, pdfOldRect.height)
          cs.fill()
          cs.restoreGraphicsState()
        }

        if (!request.deleteOnly) {
          val bitmapToDraw = request.newBitmap ?: target?.previewBitmap
          if (bitmapToDraw != null) {
            val pdImg = createPdImage(doc, bitmapToDraw)
            val pdfRect = displayNormRectToPdfRect(request.targetBounds, box, rot)
            cs.saveGraphicsState()
            if (rot == 0 && request.rotationDegrees == 0f) {
              cs.drawImage(pdImg, pdfRect.lowerLeftX, pdfRect.lowerLeftY, pdfRect.width, pdfRect.height)
            } else {
              // Rotate around center of target pdfRect
              val cx = pdfRect.lowerLeftX + pdfRect.width / 2f
              val cy = pdfRect.lowerLeftY + pdfRect.height / 2f
              val totalRad = Math.toRadians((rot - request.rotationDegrees).toDouble())
              val drawW = if (rot == 90 || rot == 270) pdfRect.height else pdfRect.width
              val drawH = if (rot == 90 || rot == 270) pdfRect.width else pdfRect.height
              val m = Matrix.getTranslateInstance(cx, cy)
              m.concatenate(Matrix.getRotateInstance(totalRad, 0f, 0f))
              m.concatenate(Matrix.getTranslateInstance(-drawW / 2f, -drawH / 2f))
              m.concatenate(Matrix.getScaleInstance(drawW, drawH))
              cs.drawImage(pdImg, m)
            }
            cs.restoreGraphicsState()
          }
        }
      }

      val out = ByteArrayOutputStream()
      doc.save(out)
      return out.toByteArray()
    }
  }

  fun applyInkDrawings(pdfBytes: ByteArray, request: InkDrawRequest): ByteArray {
    if (request.strokes.isEmpty()) return pdfBytes
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      val page = doc.getPage(request.pageIndex.coerceIn(0, doc.numberOfPages - 1))
      val box = page.cropBox ?: page.mediaBox
      val rot = ((page.rotation % 360) + 360) % 360

      PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
        for (stroke in request.strokes) {
          if (stroke.points.isEmpty()) continue
          cs.saveGraphicsState()
          if (stroke.isHighlight) {
            val gs = PDExtendedGraphicsState().apply {
              strokingAlphaConstant = 0.36f
              nonStrokingAlphaConstant = 0.36f
            }
            cs.setGraphicsStateParameters(gs)
          }

          val c = stroke.colorArgb
          val r = android.graphics.Color.red(c) / 255f
          val g = android.graphics.Color.green(c) / 255f
          val b = android.graphics.Color.blue(c) / 255f
          cs.setStrokingColor(r, g, b)
          cs.setNonStrokingColor(r, g, b)
          cs.setLineCapStyle(1) // Round cap
          cs.setLineJoinStyle(1) // Round join
          cs.setLineWidth(stroke.strokeWidthPt.coerceIn(1f, 48f))

          if (stroke.points.size == 1) {
            val p = displayNormPointToPdfPoint(stroke.points[0].x, stroke.points[0].y, box, rot)
            cs.moveTo(p.x, p.y)
            cs.lineTo(p.x + 0.1f, p.y + 0.1f)
            cs.stroke()
          } else {
            val first = displayNormPointToPdfPoint(stroke.points[0].x, stroke.points[0].y, box, rot)
            cs.moveTo(first.x, first.y)
            for (i in 1 until stroke.points.size) {
              val pt = displayNormPointToPdfPoint(stroke.points[i].x, stroke.points[i].y, box, rot)
              cs.lineTo(pt.x, pt.y)
            }
            cs.stroke()
          }
          cs.restoreGraphicsState()
        }
      }

      val out = ByteArrayOutputStream()
      doc.save(out)
      return out.toByteArray()
    }
  }

  fun renderSignatureToBitmap(
    strokes: List<List<NormalizedPoint>>,
    colorArgb: Int,
    canvasAspectRatio: Float = 2.1f
  ): Bitmap {
    val allPoints = strokes.flatten()
    if (allPoints.isEmpty()) {
      return Bitmap.createBitmap(400, 160, Bitmap.Config.ARGB_8888)
    }
    val minX = allPoints.minOf { it.x }.coerceIn(0f, 1f)
    val maxX = allPoints.maxOf { it.x }.coerceIn(0f, 1f)
    val minY = allPoints.minOf { it.y }.coerceIn(0f, 1f)
    val maxY = allPoints.maxOf { it.y }.coerceIn(0f, 1f)

    val spanX = (maxX - minX).coerceAtLeast(0.08f) * canvasAspectRatio
    val spanY = (maxY - minY).coerceAtLeast(0.08f)
    val outAspect = (spanX / spanY).coerceIn(0.6f, 6.0f)

    val outW = 900
    val outH = (outW / outAspect).roundToInt().coerceIn(180, 900)
    val pad = 36f
    val drawW = (outW - pad * 2f).coerceAtLeast(10f)
    val drawH = (outH - pad * 2f).coerceAtLeast(10f)

    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = colorArgb
      style = Paint.Style.STROKE
      strokeWidth = 13f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    val normSpanX = (maxX - minX).coerceAtLeast(0.08f)
    val normSpanY = (maxY - minY).coerceAtLeast(0.08f)

    for (stroke in strokes) {
      if (stroke.isEmpty()) continue
      val path = android.graphics.Path()
      val sx0 = pad + ((stroke[0].x - minX) / normSpanX) * drawW
      val sy0 = pad + ((stroke[0].y - minY) / normSpanY) * drawH
      path.moveTo(sx0, sy0)
      if (stroke.size == 1) {
        path.lineTo(sx0 + 0.5f, sy0 + 0.5f)
      } else {
        for (i in 1 until stroke.size) {
          val sx = pad + ((stroke[i].x - minX) / normSpanX) * drawW
          val sy = pad + ((stroke[i].y - minY) / normSpanY) * drawH
          path.lineTo(sx, sy)
        }
      }
      canvas.drawPath(path, paint)
    }
    return bmp
  }

  fun applyPageOperation(pdfBytes: ByteArray, pageIndex: Int, op: PageOperation): ByteArray {
    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
      val safeIdx = pageIndex.coerceIn(0, doc.numberOfPages - 1)
      when (op) {
        PageOperation.ROTATE_90_CW -> {
          val page = doc.getPage(safeIdx)
          page.rotation = (page.rotation + 90) % 360
        }
        PageOperation.ADD_BLANK_PAGE_AFTER -> {
          val refBox = doc.getPage(safeIdx).mediaBox ?: PDRectangle.LETTER
          val newPage = PDPage(refBox)
          if (safeIdx >= doc.numberOfPages - 1) {
            doc.addPage(newPage)
          } else {
            doc.pages.insertAfter(newPage, doc.getPage(safeIdx))
          }
        }
        PageOperation.DELETE_CURRENT_PAGE -> {
          if (doc.numberOfPages > 1) {
            doc.removePage(safeIdx)
          }
        }
      }
      val out = ByteArrayOutputStream()
      doc.save(out)
      return out.toByteArray()
    }
  }

  fun createTemplatePdfBytes(kind: PdfTemplateKind): ByteArray {
    return when (kind) {
      PdfTemplateKind.BLANK -> PDDocument().use { doc ->
        doc.addPage(PDPage(PDRectangle.LETTER))
        ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
      }
      PdfTemplateKind.INVOICE -> buildInvoiceTemplatePdf()
      PdfTemplateKind.AGREEMENT -> buildAgreementTemplatePdf()
      PdfTemplateKind.RESUME -> buildResumeTemplatePdf()
      PdfTemplateKind.PROPOSAL -> createSamplePdfBytes()
    }
  }

  private fun buildInvoiceTemplatePdf(): ByteArray {
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.LETTER)
      doc.addPage(page)
      val logo = generateBrandSealBitmap(android.graphics.Color.parseColor("#0284C7"), "INV")
      val pdLogo = LosslessFactory.createFromImage(doc, logo)
      PDPageContentStream(doc, page).use { cs ->
        cs.setNonStrokingColor(0.01f, 0.52f, 0.78f)
        cs.addRect(0f, 700f, 612f, 92f)
        cs.fill()

        cs.drawImage(pdLogo, 48f, 718f, 56f, 56f)

        cs.beginText()
        cs.setNonStrokingColor(1f, 1f, 1f)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 24f)
        cs.newLineAtOffset(120f, 748f)
        cs.showText("INVOICE #2026-041")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0.88f, 0.95f, 1f)
        cs.setFont(PDType1Font.HELVETICA, 11f)
        cs.newLineAtOffset(120f, 728f)
        cs.showText("Folio Studio LLC  |  Due Date: Dec 30, 2026")
        cs.endText()

        val rows = listOf(
          Triple("Bill To: Horizon Digital Labs", 650f, true),
          Triple("420 Market Street, Suite 300, San Francisco, CA", 630f, false),
          Triple("Item Description                              Qty      Amount", 580f, true),
          Triple("UI/UX Product Architecture & Design             1   $2,400.00", 554f, false),
          Triple("Mobile Prototyping & QA Sprint                  1   $1,650.00", 530f, false),
          Triple("Total Due (USD): $4,050.00", 476f, true),
          Triple("Notes: Tap any line or logo above to customize this invoice.", 430f, false)
        )
        for ((text, y, bold) in rows) {
          cs.beginText()
          cs.setNonStrokingColor(0.08f, 0.12f, 0.20f)
          cs.setFont(if (bold) PDType1Font.HELVETICA_BOLD else PDType1Font.COURIER, if (bold) 13f else 11f)
          cs.newLineAtOffset(48f, y)
          cs.showText(text)
          cs.endText()
        }
      }
      return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }
  }

  private fun buildAgreementTemplatePdf(): ByteArray {
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.LETTER)
      doc.addPage(page)
      val seal = generateBrandSealBitmap(android.graphics.Color.parseColor("#059669"), "LAW")
      val pdSeal = LosslessFactory.createFromImage(doc, seal)
      PDPageContentStream(doc, page).use { cs ->
        cs.setNonStrokingColor(0.02f, 0.59f, 0.41f)
        cs.addRect(0f, 708f, 612f, 84f)
        cs.fill()
        cs.drawImage(pdSeal, 48f, 722f, 52f, 52f)

        cs.beginText()
        cs.setNonStrokingColor(1f, 1f, 1f)
        cs.setFont(PDType1Font.TIMES_BOLD, 22f)
        cs.newLineAtOffset(116f, 744f)
        cs.showText("MASTER SERVICE AGREEMENT")
        cs.endText()

        val clauses = listOf(
          "Effective Date: December 14, 2026" to true,
          "Between: Client Organization and Service Provider" to false,
          "1. Scope of Services" to true,
          "Provider agrees to deliver software engineering and consulting services." to false,
          "2. Confidentiality & Local Security" to true,
          "All deliverables remain strictly confidential under mutual NDA terms." to false,
          "Authorized Signature: _________________________" to true
        )
        clauses.forEachIndexed { i, (text, heading) ->
          cs.beginText()
          cs.setNonStrokingColor(0.08f, 0.12f, 0.20f)
          cs.setFont(if (heading) PDType1Font.TIMES_BOLD else PDType1Font.TIMES_ROMAN, if (heading) 13f else 11.5f)
          cs.newLineAtOffset(48f, 654f - i * 34f)
          cs.showText(text)
          cs.endText()
        }
      }
      return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }
  }

  private fun buildResumeTemplatePdf(): ByteArray {
    PDDocument().use { doc ->
      val page = PDPage(PDRectangle.LETTER)
      doc.addPage(page)
      val avatar = generateBrandSealBitmap(android.graphics.Color.parseColor("#7C3AED"), "AM")
      val pdAvatar = LosslessFactory.createFromImage(doc, avatar)
      PDPageContentStream(doc, page).use { cs ->
        cs.setNonStrokingColor(0.49f, 0.23f, 0.93f)
        cs.addRect(0f, 696f, 612f, 96f)
        cs.fill()
        cs.drawImage(pdAvatar, 48f, 712f, 64f, 64f)

        cs.beginText()
        cs.setNonStrokingColor(1f, 1f, 1f)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 24f)
        cs.newLineAtOffset(128f, 748f)
        cs.showText("ALEX MERCER")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0.92f, 0.88f, 1f)
        cs.setFont(PDType1Font.HELVETICA, 12f)
        cs.newLineAtOffset(128f, 724f)
        cs.showText("Senior Product Designer  |  alex@studio.dev  |  San Francisco")
        cs.endText()

        val lines = listOf(
          "EXPERIENCE" to true,
          "Lead Mobile Designer, Apex Labs (2023 - Present)" to false,
          "Designed cross-platform document tools with 99.4% satisfaction." to false,
          "EDUCATION" to true,
          "B.S. Human-Computer Interaction, Stanford University" to false,
          "CORE SKILLS" to true,
          "Product Systems, Jetpack Compose, Design Tokens, Typography" to false
        )
        lines.forEachIndexed { i, (text, heading) ->
          cs.beginText()
          cs.setNonStrokingColor(0.08f, 0.12f, 0.20f)
          cs.setFont(if (heading) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA, if (heading) 14f else 11.5f)
          cs.newLineAtOffset(48f, 648f - i * 32f)
          cs.showText(text)
          cs.endText()
        }
      }
      return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }
  }

  private fun generateBrandSealBitmap(bgColor: Int, initials: String): Bitmap {
    val bmp = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    canvas.drawRoundRect(RectF(0f, 0f, 180f, 180f), 36f, 36f, bgPaint)
    val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawRoundRect(RectF(12f, 12f, 168f, 168f), 28f, 28f, innerPaint)
    val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 54f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText(initials, 90f, 108f, txtPaint)
    return bmp
  }

  fun createSamplePdfBytes(): ByteArray {
    PDDocument().use { doc ->
      // Page 1: Editorial Report Cover & Embedded Visual Graphic
      val page1 = PDPage(PDRectangle.LETTER)
      doc.addPage(page1)

      val badgeBitmap = generateSampleChartBitmap()
      val pdBadge = LosslessFactory.createFromImage(doc, badgeBitmap)

      PDPageContentStream(doc, page1).use { cs ->
        // Header Accent Bar
        cs.setNonStrokingColor(0.059f, 0.090f, 0.165f) // #0F172A
        cs.addRect(0f, 700f, 612f, 92f)
        cs.fill()

        cs.setNonStrokingColor(0.957f, 0.247f, 0.369f) // #F43F5E
        cs.addRect(48f, 700f, 76f, 5f)
        cs.fill()

        // Title in header
        cs.beginText()
        cs.setNonStrokingColor(1f, 1f, 1f)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 24f)
        cs.newLineAtOffset(48f, 738f)
        cs.showText("Q4 Studio Design & Architecture Brief")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0.79f, 0.83f, 0.89f)
        cs.setFont(PDType1Font.HELVETICA, 11f)
        cs.newLineAtOffset(48f, 718f)
        cs.showText("FolioPDF Offline Workspace  |  Tap any text or image to edit directly")
        cs.endText()

        // Body Section 1
        cs.beginText()
        cs.setNonStrokingColor(0.06f, 0.09f, 0.16f)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 16f)
        cs.newLineAtOffset(48f, 650f)
        cs.showText("1. Executive Summary")
        cs.endText()

        val summaryLines = listOf(
          "This interactive document is stored locally in your AES-256 encrypted vault.",
          "Tap directly on any paragraph line to rewrite copy, adjust font size, or style.",
          "Tap the embedded studio graphic below to replace, resize, or reposition it."
        )
        summaryLines.forEachIndexed { idx, line ->
          cs.beginText()
          cs.setNonStrokingColor(0.24f, 0.29f, 0.36f)
          cs.setFont(PDType1Font.HELVETICA, 12f)
          cs.newLineAtOffset(48f, 622f - idx * 20f)
          cs.showText(line)
          cs.endText()
        }

        // Embedded Image
        cs.drawImage(pdBadge, 48f, 345f, 516f, 200f)

        // Caption below image
        cs.beginText()
        cs.setNonStrokingColor(0.39f, 0.45f, 0.55f)
        cs.setFont(PDType1Font.HELVETICA_OBLIQUE, 10.5f)
        cs.newLineAtOffset(48f, 324f)
        cs.showText("Figure 1.1: Studio Performance Telemetry (Tap image above to replace or move)")
        cs.endText()

        // Key Takeaways Box
        cs.setNonStrokingColor(0.96f, 0.97f, 0.98f)
        cs.addRect(48f, 150f, 516f, 140f)
        cs.fill()

        cs.beginText()
        cs.setNonStrokingColor(0.06f, 0.09f, 0.16f)
        cs.setFont(PDType1Font.TIMES_BOLD, 14f)
        cs.newLineAtOffset(68f, 258f)
        cs.showText("2. Offline Editing Checklist")
        cs.endText()

        val bullets = listOf(
          "- Tap any text box to modify wording, color, and typography.",
          "- Use 'Add Text' or 'Add Image' in the toolbar to place new layers.",
          "- Save updates back into encrypted storage or export via Share / Save As."
        )
        bullets.forEachIndexed { idx, b ->
          cs.beginText()
          cs.setNonStrokingColor(0.20f, 0.25f, 0.33f)
          cs.setFont(PDType1Font.HELVETICA, 11.5f)
          cs.newLineAtOffset(68f, 228f - idx * 22f)
          cs.showText(b)
          cs.endText()
        }
      }

      // Page 2
      val page2 = PDPage(PDRectangle.LETTER)
      doc.addPage(page2)
      PDPageContentStream(doc, page2).use { cs ->
        cs.beginText()
        cs.setNonStrokingColor(0.06f, 0.09f, 0.16f)
        cs.setFont(PDType1Font.HELVETICA_BOLD, 18f)
        cs.newLineAtOffset(48f, 720f)
        cs.showText("Page 2: Sign-Off & Notes")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0.30f, 0.35f, 0.42f)
        cs.setFont(PDType1Font.COURIER, 12f)
        cs.newLineAtOffset(48f, 680f)
        cs.showText("Reviewer Name: Alex Mercer")
        cs.endText()

        cs.beginText()
        cs.setNonStrokingColor(0.30f, 0.35f, 0.42f)
        cs.setFont(PDType1Font.COURIER, 12f)
        cs.newLineAtOffset(48f, 656f)
        cs.showText("Status: Approved for Local Archive")
        cs.endText()
      }

      val out = ByteArrayOutputStream()
      doc.save(out)
      return out.toByteArray()
    }
  }

  private fun generateSampleChartBitmap(): Bitmap {
    val w = 960
    val h = 380
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#0F172A")
    }
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 28f, 28f, bgPaint)

    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#1E293B")
      strokeWidth = 2f
    }
    for (y in 80..320 step 60) {
      canvas.drawLine(60f, y.toFloat(), w - 60f, y.toFloat(), gridPaint)
    }

    val bars = listOf(0.42f, 0.65f, 0.58f, 0.84f, 0.72f, 0.92f)
    val coralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#F43F5E")
    }
    val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#F59E0B")
    }
    val barWidth = 90f
    val startX = 95f
    val gap = 135f
    bars.forEachIndexed { i, frac ->
      val left = startX + i * gap
      val bottom = 320f
      val top = bottom - frac * 220f
      canvas.drawRoundRect(
        RectF(left, top, left + barWidth, bottom),
        16f,
        16f,
        if (i == bars.lastIndex) coralPaint else amberPaint
      )
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 28f
      isFakeBoldText = true
    }
    canvas.drawText("STUDIO VELOCITY INDEX", 60f, 52f, labelPaint)
    return bmp
  }

  private fun removeImageDoOperator(
    doc: PDDocument,
    page: PDPage,
    xObjectName: String,
    targetOccurrence: Int
  ): Boolean {
    return runCatching {
      val parser = PDFStreamParser(page)
      parser.parse()
      val tokens = parser.tokens
      val updated = ArrayList<Any>(tokens.size)
      var seen = 0
      var removed = false
      var i = 0
      while (i < tokens.size) {
        val curr = tokens[i]
        val next = tokens.getOrNull(i + 1)
        if (curr is COSName && curr.name == xObjectName && next is Operator && next.name == "Do") {
          if (seen == targetOccurrence) {
            removed = true
            seen++
            i += 2
            continue
          }
          seen++
        }
        updated.add(curr)
        i++
      }
      if (removed) {
        val newStream = PDStream(doc)
        newStream.createOutputStream(COSName.FLATE_DECODE).use { os ->
          ContentStreamWriter(os).writeTokens(updated)
        }
        page.setContents(newStream)
      }
      removed
    }.getOrDefault(false)
  }

  private fun createPdImage(doc: PDDocument, bitmap: Bitmap): PDImageXObject {
    val scaled = scaleBitmapIfNeeded(bitmap, 1400)
    return if (scaled.hasAlpha()) {
      LosslessFactory.createFromImage(doc, scaled)
    } else {
      JPEGFactory.createFromImage(doc, scaled, 0.90f)
    }
  }

  private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= maxDim && h <= maxDim) return bitmap
    val ratio = min(maxDim.toFloat() / w, maxDim.toFloat() / h)
    val nw = (w * ratio).roundToInt().coerceAtLeast(1)
    val nh = (h * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
  }

  private fun resolvePdfFont(
    family: PdfFontFamilyOption,
    bold: Boolean,
    italic: Boolean
  ): PDFont {
    return when (family) {
      PdfFontFamilyOption.HELVETICA -> when {
        bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
        bold -> PDType1Font.HELVETICA_BOLD
        italic -> PDType1Font.HELVETICA_OBLIQUE
        else -> PDType1Font.HELVETICA
      }
      PdfFontFamilyOption.TIMES -> when {
        bold && italic -> PDType1Font.TIMES_BOLD_ITALIC
        bold -> PDType1Font.TIMES_BOLD
        italic -> PDType1Font.TIMES_ITALIC
        else -> PDType1Font.TIMES_ROMAN
      }
      PdfFontFamilyOption.COURIER -> when {
        bold && italic -> PDType1Font.COURIER_BOLD_OBLIQUE
        bold -> PDType1Font.COURIER_BOLD
        italic -> PDType1Font.COURIER_OBLIQUE
        else -> PDType1Font.COURIER
      }
    }
  }

  private fun sanitizeForWinAnsi(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        '\u2018', '\u2019' -> sb.append('\'')
        '\u201C', '\u201D' -> sb.append('"')
        '\u2013', '\u2014' -> sb.append('-')
        '\u2022' -> sb.append('-')
        '\u00A0' -> sb.append(' ')
        else -> if (ch.code in 32..255) sb.append(ch) else sb.append(' ')
      }
    }
    return sb.toString()
  }

  private fun pdfRectToDisplayNormRect(
    minPdfX: Float,
    minPdfY: Float,
    maxPdfX: Float,
    maxPdfY: Float,
    box: PDRectangle,
    rotationDeg: Int
  ): NormalizedRect {
    val corners = listOf(
      pdfPointToDisplayNormPoint(minPdfX, minPdfY, box, rotationDeg),
      pdfPointToDisplayNormPoint(maxPdfX, minPdfY, box, rotationDeg),
      pdfPointToDisplayNormPoint(minPdfX, maxPdfY, box, rotationDeg),
      pdfPointToDisplayNormPoint(maxPdfX, maxPdfY, box, rotationDeg)
    )
    val left = corners.minOf { it.x }.coerceIn(0f, 1f)
    val right = corners.maxOf { it.x }.coerceIn(0f, 1f)
    val top = corners.minOf { it.y }.coerceIn(0f, 1f)
    val bottom = corners.maxOf { it.y }.coerceIn(0f, 1f)
    return NormalizedRect(
      left = left,
      top = top,
      width = (right - left).coerceAtLeast(0f),
      height = (bottom - top).coerceAtLeast(0f)
    )
  }

  private fun pdfPointToDisplayNormPoint(
    pdfX: Float,
    pdfY: Float,
    box: PDRectangle,
    rotationDeg: Int
  ): PointF {
    val u = ((pdfX - box.lowerLeftX) / box.width).coerceIn(0f, 1f)
    val vBottomUp = ((pdfY - box.lowerLeftY) / box.height).coerceIn(0f, 1f)
    return when (rotationDeg) {
      90 -> PointF(vBottomUp, u)
      180 -> PointF(1f - u, vBottomUp)
      270 -> PointF(1f - vBottomUp, 1f - u)
      else -> PointF(u, 1f - vBottomUp)
    }
  }

  private fun displayNormPointToPdfPoint(
    normX: Float,
    normY: Float,
    box: PDRectangle,
    rotationDeg: Int
  ): PointF {
    val nx = normX.coerceIn(0f, 1f)
    val ny = normY.coerceIn(0f, 1f)
    return when (rotationDeg) {
      90 -> PointF(
        box.lowerLeftX + ny * box.width,
        box.lowerLeftY + nx * box.height
      )
      180 -> PointF(
        box.upperRightX - nx * box.width,
        box.lowerLeftY + ny * box.height
      )
      270 -> PointF(
        box.upperRightX - ny * box.width,
        box.upperRightY - nx * box.height
      )
      else -> PointF(
        box.lowerLeftX + nx * box.width,
        box.upperRightY - ny * box.height
      )
    }
  }

  private fun displayNormRectToPdfRect(
    norm: NormalizedRect,
    box: PDRectangle,
    rotationDeg: Int
  ): PDRectangle {
    val p1 = displayNormPointToPdfPoint(norm.left, norm.top, box, rotationDeg)
    val p2 = displayNormPointToPdfPoint(norm.right, norm.bottom, box, rotationDeg)
    val minX = min(p1.x, p2.x)
    val maxX = max(p1.x, p2.x)
    val minY = min(p1.y, p2.y)
    val maxY = max(p1.y, p2.y)
    return PDRectangle(minX, minY, (maxX - minX).coerceAtLeast(2f), (maxY - minY).coerceAtLeast(2f))
  }
}
