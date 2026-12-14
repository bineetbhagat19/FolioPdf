package com.example.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FolioApplication
import com.example.pdf.EditorTool
import com.example.pdf.ImageEditRequest
import com.example.pdf.InkDrawRequest
import com.example.pdf.NormalizedPoint
import com.example.pdf.NormalizedRect
import com.example.pdf.PageOperation
import com.example.pdf.PdfImageElement
import com.example.pdf.PdfPageInspection
import com.example.pdf.PdfStrokePath
import com.example.pdf.PdfTextElement
import com.example.pdf.TextEditRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PendingImagePlacement(
  val bitmap: Bitmap,
  val bounds: NormalizedRect,
  val rotationDeg: Float = 0f,
  val isSignature: Boolean = false,
  val signatureStrokes: List<List<NormalizedPoint>>? = null,
  val targetElement: PdfImageElement? = null
)

data class PendingWhiteoutPlacement(
  val bounds: NormalizedRect
)

data class PdfEditorUiState(
  val docId: String = "",
  val title: String = "",
  val pageCount: Int = 1,
  val currentPageIndex: Int = 0,
  val pageBitmap: Bitmap? = null,
  val inspection: PdfPageInspection? = null,
  val activeTool: EditorTool = EditorTool.SELECT,
  val showElementGuides: Boolean = true,
  val selectedTextElement: PdfTextElement? = null,
  val selectedImageElement: PdfImageElement? = null,
  val pendingNewTextTapNorm: Pair<Float, Float>? = null,
  val pendingImagePlacement: PendingImagePlacement? = null,
  val pendingWhiteoutPlacement: PendingWhiteoutPlacement? = null,
  val pendingInkStrokes: List<PdfStrokePath> = emptyList(),
  val penColorArgb: Int = 0xFF2563EB.toInt(),
  val penStrokeWidthPt: Float = 3.2f,
  val highlightColorArgb: Int = 0xFFFACC15.toInt(),
  val highlightStrokeWidthPt: Float = 16f,
  val signColorArgb: Int = 0xFF0F172A.toInt(),
  val addTextColorArgb: Int = 0xFF0B1021.toInt(),
  val isLoading: Boolean = true,
  val isProcessingEdit: Boolean = false,
  val hasUnsavedChanges: Boolean = false,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val revision: Int = 0,
  val errorMessage: String? = null,
  val statusMessage: String? = null
)

class PdfEditorViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as FolioApplication
  private val repository = app.repository
  private val pdfEngine = app.pdfEngine

  private val _uiState = MutableStateFlow(PdfEditorUiState())
  val uiState: StateFlow<PdfEditorUiState> = _uiState.asStateFlow()

  private var currentPdfBytes: ByteArray? = null
  private var activeTempFile: File? = null
  private val undoStack = ArrayDeque<ByteArray>()
  private val redoStack = ArrayDeque<ByteArray>()
  private val pageBitmapCache = object : LruCache<Int, Bitmap>(6) {}

  fun openDocument(docId: String) {
    if (_uiState.value.docId == docId && currentPdfBytes != null) return
    viewModelScope.launch {
      _uiState.update { it.copy(docId = docId, isLoading = true, errorMessage = null) }
      runCatching {
        val meta = repository.getDocument(docId) ?: error("Document not found in vault")
        val bytes = repository.loadDecryptedPdfBytes(docId)
        val count = pdfEngine.readPageCount(bytes)
        Triple(meta, bytes, count)
      }.onSuccess { (meta, bytes, count) ->
        currentPdfBytes = bytes
        undoStack.clear()
        redoStack.clear()
        pageBitmapCache.evictAll()
        _uiState.update {
          it.copy(
            docId = docId,
            title = meta.title,
            pageCount = count,
            currentPageIndex = 0,
            hasUnsavedChanges = false,
            canUndo = false,
            canRedo = false,
            revision = 1
          )
        }
        loadPage(0, forceRefreshFile = true)
      }.onFailure { t ->
        _uiState.update {
          it.copy(isLoading = false, errorMessage = t.message ?: "Failed to decrypt PDF")
        }
      }
    }
  }

  fun selectPage(index: Int) {
    val safeIdx = index.coerceIn(0, (_uiState.value.pageCount - 1).coerceAtLeast(0))
    if (safeIdx == _uiState.value.currentPageIndex && _uiState.value.pageBitmap != null) return
    _uiState.update {
      it.copy(
        currentPageIndex = safeIdx,
        selectedTextElement = null,
        selectedImageElement = null,
        pendingNewTextTapNorm = null,
        pendingImagePlacement = null,
        pendingWhiteoutPlacement = null,
        pendingInkStrokes = emptyList()
      )
    }
    loadPage(safeIdx, forceRefreshFile = false)
  }

  private fun loadPage(pageIndex: Int, forceRefreshFile: Boolean) {
    val bytes = currentPdfBytes ?: return
    val docId = _uiState.value.docId
    val rev = _uiState.value.revision

    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true) }
      runCatching {
        withContext(Dispatchers.IO) {
          val file = if (forceRefreshFile || activeTempFile == null || !activeTempFile!!.exists()) {
            repository.createTempRenderFile(docId, rev, bytes).also { activeTempFile = it }
          } else {
            activeTempFile!!
          }

          val cachedBmp = pageBitmapCache.get(pageIndex)
          val bmp = cachedBmp ?: pdfEngine.renderPageToBitmap(file, pageIndex, targetWidthPx = 1440).also {
            pageBitmapCache.put(pageIndex, it)
          }
          val inspection = pdfEngine.inspectPage(bytes, pageIndex)
          bmp to inspection
        }
      }.onSuccess { (bmp, inspection) ->
        _uiState.update {
          it.copy(
            isLoading = false,
            pageBitmap = bmp,
            inspection = inspection
          )
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isLoading = false, errorMessage = t.message ?: "Failed to render page")
        }
      }
    }
  }

  fun setTool(tool: EditorTool) {
    _uiState.update {
      it.copy(
        activeTool = tool,
        showElementGuides = if (tool == EditorTool.RECOGNIZE) true else it.showElementGuides,
        selectedTextElement = null,
        selectedImageElement = null,
        pendingNewTextTapNorm = null,
        pendingWhiteoutPlacement = if (tool == EditorTool.WHITEOUT) {
          it.pendingWhiteoutPlacement ?: PendingWhiteoutPlacement(
            NormalizedRect(left = 0.25f, top = 0.42f, width = 0.36f, height = 0.06f)
          )
        } else null
      )
    }
  }

  fun toggleElementGuides() {
    _uiState.update { it.copy(showElementGuides = !it.showElementGuides) }
  }

  fun onCanvasTap(normX: Float, normY: Float) {
    val state = _uiState.value
    when (state.activeTool) {
      EditorTool.ADD_TEXT -> {
        _uiState.update {
          it.copy(
            pendingNewTextTapNorm = normX.coerceIn(0.04f, 0.85f) to normY.coerceIn(0.04f, 0.92f)
          )
        }
      }
      EditorTool.WHITEOUT -> {
        val curW = state.pendingWhiteoutPlacement?.bounds?.width ?: 0.34f
        val curH = state.pendingWhiteoutPlacement?.bounds?.height ?: 0.055f
        _uiState.update {
          it.copy(
            pendingWhiteoutPlacement = PendingWhiteoutPlacement(
              bounds = NormalizedRect(
                left = (normX - curW / 2f).coerceIn(0.02f, 1f - curW),
                top = (normY - curH / 2f).coerceIn(0.02f, 1f - curH),
                width = curW,
                height = curH
              )
            )
          )
        }
      }
      EditorTool.SELECT, EditorTool.RECOGNIZE -> {
        val inspection = state.inspection ?: return
        // Prefer text elements first when overlapping a background image, or smallest area match
        val matchingText = inspection.textElements
          .filter { it.bounds.contains(normX, normY) }
          .minByOrNull { it.bounds.width * it.bounds.height }
        if (matchingText != null) {
          _uiState.update {
            it.copy(selectedTextElement = matchingText, selectedImageElement = null)
          }
          return
        }
        val matchingImage = inspection.imageElements
          .filter { it.bounds.contains(normX, normY) }
          .minByOrNull { it.bounds.width * it.bounds.height }
        if (matchingImage != null) {
          _uiState.update {
            it.copy(selectedImageElement = matchingImage, selectedTextElement = null)
          }
        }
      }
      EditorTool.ADD_IMAGE, EditorTool.PEN, EditorTool.HIGHLIGHT, EditorTool.SIGN -> Unit
    }
  }

  fun setPenColor(colorArgb: Int) {
    _uiState.update { it.copy(penColorArgb = colorArgb) }
  }

  fun cyclePenWidth() {
    _uiState.update { state ->
      val next = when {
        state.penStrokeWidthPt < 2.5f -> 3.2f
        state.penStrokeWidthPt < 5.0f -> 6.5f
        else -> 1.8f
      }
      state.copy(penStrokeWidthPt = next)
    }
  }

  fun setHighlightColor(colorArgb: Int) {
    _uiState.update { it.copy(highlightColorArgb = colorArgb) }
  }

  fun cycleHighlightWidth() {
    _uiState.update { state ->
      val next = when {
        state.highlightStrokeWidthPt < 14f -> 16f
        state.highlightStrokeWidthPt < 22f -> 24f
        else -> 11f
      }
      state.copy(highlightStrokeWidthPt = next)
    }
  }

  fun setAddTextColor(colorArgb: Int) {
    _uiState.update { it.copy(addTextColorArgb = colorArgb) }
  }

  fun setSignColor(colorArgb: Int) {
    _uiState.update { it.copy(signColorArgb = colorArgb) }
    val current = _uiState.value.pendingImagePlacement
    if (current != null && current.isSignature && !current.signatureStrokes.isNullOrEmpty()) {
      viewModelScope.launch {
        val recolored = withContext(Dispatchers.Default) {
          pdfEngine.renderSignatureToBitmap(current.signatureStrokes, colorArgb)
        }
        _uiState.update { state ->
          val latest = state.pendingImagePlacement ?: return@update state
          state.copy(pendingImagePlacement = latest.copy(bitmap = recolored))
        }
      }
    }
  }

  fun addCompletedInkStroke(points: List<NormalizedPoint>) {
    if (points.isEmpty()) return
    val state = _uiState.value
    val isHighlight = state.activeTool == EditorTool.HIGHLIGHT
    val stroke = PdfStrokePath(
      points = points,
      colorArgb = if (isHighlight) state.highlightColorArgb else state.penColorArgb,
      strokeWidthPt = if (isHighlight) state.highlightStrokeWidthPt else state.penStrokeWidthPt,
      isHighlight = isHighlight
    )
    _uiState.update { it.copy(pendingInkStrokes = it.pendingInkStrokes + stroke) }
  }

  fun undoLastPendingInkStroke() {
    _uiState.update { state ->
      if (state.pendingInkStrokes.isEmpty()) state
      else state.copy(pendingInkStrokes = state.pendingInkStrokes.dropLast(1))
    }
  }

  fun clearPendingInkStrokes() {
    _uiState.update { it.copy(pendingInkStrokes = emptyList(), activeTool = EditorTool.SELECT) }
  }

  fun commitPendingInkStrokes() {
    val strokes = _uiState.value.pendingInkStrokes
    val bytes = currentPdfBytes ?: return
    if (strokes.isEmpty()) return
    val pageIdx = _uiState.value.currentPageIndex
    val hasHighlight = strokes.any { it.isHighlight }
    val hasPen = strokes.any { !it.isHighlight }
    val msg = when {
      hasHighlight && hasPen -> "Drawings & highlights saved"
      hasHighlight -> "Highlights saved"
      else -> "Pen strokes saved"
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          pdfEngine.applyInkDrawings(bytes, InkDrawRequest(pageIdx, strokes))
        }
      }.onSuccess { updatedBytes ->
        pushUndoAndApply(bytes, updatedBytes, msg)
        _uiState.update {
          it.copy(pendingInkStrokes = emptyList(), activeTool = EditorTool.SELECT)
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Failed to save strokes")
        }
      }
    }
  }

  fun startSignaturePlacement(strokes: List<List<NormalizedPoint>>, colorArgb: Int) {
    if (strokes.flatten().isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, signColorArgb = colorArgb, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.Default) {
          pdfEngine.renderSignatureToBitmap(strokes, colorArgb)
        }
      }.onSuccess { bmp ->
        val insp = _uiState.value.inspection
        val pageAspect = if (insp != null && insp.pageHeightPt > 0f) {
          insp.pageWidthPt / insp.pageHeightPt
        } else 0.77f
        val bmpAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val normW = 0.42f
        val normH = (normW * pageAspect / bmpAspect).coerceIn(0.06f, 0.40f)
        _uiState.update {
          it.copy(
            isProcessingEdit = false,
            activeTool = EditorTool.SIGN,
            pendingImagePlacement = PendingImagePlacement(
              bitmap = bmp,
              bounds = NormalizedRect(
                left = (0.5f - normW / 2f).coerceIn(0.02f, 0.96f - normW),
                top = (0.68f - normH / 2f).coerceIn(0.02f, 0.96f - normH),
                width = normW,
                height = normH
              ),
              isSignature = true,
              signatureStrokes = strokes
            )
          )
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Unable to create signature")
        }
      }
    }
  }

  fun selectTextElement(element: PdfTextElement) {
    _uiState.update {
      it.copy(selectedTextElement = element, selectedImageElement = null)
    }
  }

  fun selectImageElement(element: PdfImageElement) {
    _uiState.update {
      it.copy(selectedImageElement = element, selectedTextElement = null)
    }
  }

  fun dismissSelectionSheets() {
    _uiState.update {
      it.copy(
        selectedTextElement = null,
        selectedImageElement = null,
        pendingNewTextTapNorm = null
      )
    }
  }

  fun startNewImagePlacement(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          pdfEngine.decodeScaledBitmapFromUri(uri, maxDim = 1200)
        }
      }.onSuccess { bmp ->
        val insp = _uiState.value.inspection
        val pageAspect = if (insp != null && insp.pageHeightPt > 0f) {
          insp.pageWidthPt / insp.pageHeightPt
        } else 0.77f
        val bmpAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val normW = 0.42f
        val normH = (normW * pageAspect / bmpAspect).coerceIn(0.08f, 0.55f)
        _uiState.update {
          it.copy(
            isProcessingEdit = false,
            activeTool = EditorTool.ADD_IMAGE,
            pendingImagePlacement = PendingImagePlacement(
              bitmap = bmp,
              bounds = NormalizedRect(
                left = (0.5f - normW / 2f).coerceIn(0.02f, 0.96f - normW),
                top = (0.45f - normH / 2f).coerceIn(0.02f, 0.96f - normH),
                width = normW,
                height = normH
              )
            )
          )
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Unable to load image")
        }
      }
    }
  }

  fun updatePendingImageBounds(newBounds: NormalizedRect, rotationDeg: Float? = null) {
    _uiState.update { state ->
      val current = state.pendingImagePlacement ?: return@update state
      state.copy(
        pendingImagePlacement = current.copy(
          bounds = newBounds,
          rotationDeg = rotationDeg ?: current.rotationDeg
        )
      )
    }
  }

  fun rotatePendingImage90() {
    _uiState.update { state ->
      val current = state.pendingImagePlacement ?: return@update state
      state.copy(
        pendingImagePlacement = current.copy(
          rotationDeg = (current.rotationDeg + 90f) % 360f
        )
      )
    }
  }

  fun startEditingExistingImageOnCanvas(element: PdfImageElement) {
    val bmp = element.previewBitmap ?: Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.LTGRAY)
    }
    _uiState.update {
      it.copy(
        selectedImageElement = null,
        activeTool = EditorTool.ADD_IMAGE,
        pendingImagePlacement = PendingImagePlacement(
          bitmap = bmp,
          bounds = element.bounds,
          rotationDeg = 0f,
          isSignature = false,
          targetElement = element
        )
      )
    }
  }

  fun cancelPendingImagePlacement() {
    _uiState.update {
      it.copy(pendingImagePlacement = null, activeTool = EditorTool.SELECT)
    }
  }

  fun commitPendingImagePlacement() {
    val placement = _uiState.value.pendingImagePlacement ?: return
    commitImageEdit(
      ImageEditRequest(
        pageIndex = _uiState.value.currentPageIndex,
        targetElement = placement.targetElement,
        newBitmap = placement.bitmap,
        targetBounds = placement.bounds,
        rotationDegrees = placement.rotationDeg,
        deleteOnly = false
      )
    )
    _uiState.update {
      it.copy(pendingImagePlacement = null, activeTool = EditorTool.SELECT)
    }
  }

  fun updatePendingWhiteoutBounds(newBounds: NormalizedRect) {
    _uiState.update { state ->
      if (state.pendingWhiteoutPlacement == null) return@update state
      state.copy(pendingWhiteoutPlacement = PendingWhiteoutPlacement(bounds = newBounds))
    }
  }

  fun cancelPendingWhiteoutPlacement() {
    _uiState.update {
      it.copy(pendingWhiteoutPlacement = null, activeTool = EditorTool.SELECT)
    }
  }

  fun commitPendingWhiteoutPlacement() {
    val placement = _uiState.value.pendingWhiteoutPlacement ?: return
    val bytes = currentPdfBytes ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          pdfEngine.applyTextEdit(
            bytes,
            TextEditRequest(
              pageIndex = _uiState.value.currentPageIndex,
              originalBounds = placement.bounds,
              text = "",
              targetBounds = placement.bounds,
              fontSizePt = 12f,
              fontFamily = com.example.pdf.PdfFontFamilyOption.HELVETICA,
              isBold = false,
              isItalic = false,
              maskOriginalArea = true
            )
          )
        }
      }.onSuccess { updatedBytes ->
        pushUndoAndApply(bytes, updatedBytes, "Whiteout mask applied")
        _uiState.update {
          it.copy(pendingWhiteoutPlacement = null, activeTool = EditorTool.SELECT)
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Whiteout failed")
        }
      }
    }
  }

  fun commitTextEdit(request: TextEditRequest) {
    val bytes = currentPdfBytes ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          pdfEngine.applyTextEdit(bytes, request)
        }
      }.onSuccess { updatedBytes ->
        pushUndoAndApply(bytes, updatedBytes, "Text updated")
        _uiState.update {
          it.copy(
            selectedTextElement = null,
            pendingNewTextTapNorm = null,
            activeTool = EditorTool.SELECT
          )
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Text edit failed")
        }
      }
    }
  }

  fun commitImageReplacementFromUri(
    target: PdfImageElement,
    uri: Uri,
    bounds: NormalizedRect,
    rotationDeg: Float
  ) {
    val bytes = currentPdfBytes ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          val bmp = pdfEngine.decodeScaledBitmapFromUri(uri, maxDim = 1200)
          pdfEngine.applyImageEdit(
            bytes,
            ImageEditRequest(
              pageIndex = target.pageIndex,
              targetElement = target,
              newBitmap = bmp,
              targetBounds = bounds,
              rotationDegrees = rotationDeg,
              deleteOnly = false
            )
          )
        }
      }.onSuccess { updatedBytes ->
        pushUndoAndApply(bytes, updatedBytes, "Image replaced in PDF")
        _uiState.update { it.copy(selectedImageElement = null) }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Image replacement failed")
        }
      }
    }
  }

  fun commitImageEdit(request: ImageEditRequest) {
    val bytes = currentPdfBytes ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          pdfEngine.applyImageEdit(bytes, request)
        }
      }.onSuccess { updatedBytes ->
        val msg = if (request.deleteOnly) "Image removed from page" else "Image updated in PDF"
        pushUndoAndApply(bytes, updatedBytes, msg)
        _uiState.update { it.copy(selectedImageElement = null) }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Image edit failed")
        }
      }
    }
  }

  fun performPageOperation(op: PageOperation) {
    val bytes = currentPdfBytes ?: return
    val currentPage = _uiState.value.currentPageIndex
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true, errorMessage = null) }
      runCatching {
        withContext(Dispatchers.IO) {
          val updated = pdfEngine.applyPageOperation(bytes, currentPage, op)
          val count = pdfEngine.readPageCount(updated)
          updated to count
        }
      }.onSuccess { (updatedBytes, newCount) ->
        val nextPage = when (op) {
          PageOperation.ADD_BLANK_PAGE_AFTER -> (currentPage + 1).coerceAtMost(newCount - 1)
          PageOperation.DELETE_CURRENT_PAGE -> currentPage.coerceAtMost(newCount - 1)
          PageOperation.ROTATE_90_CW -> currentPage
        }
        val msg = when (op) {
          PageOperation.ROTATE_90_CW -> "Rotated page 90°"
          PageOperation.ADD_BLANK_PAGE_AFTER -> "Inserted new page"
          PageOperation.DELETE_CURRENT_PAGE -> "Removed page"
        }
        pushUndoAndApply(bytes, updatedBytes, msg, overridePageCount = newCount, overridePageIndex = nextPage)
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Page operation failed")
        }
      }
    }
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    val current = currentPdfBytes ?: return
    val previous = undoStack.removeLast()
    redoStack.addLast(current)
    applySnapshot(previous, "Undid last edit")
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    val current = currentPdfBytes ?: return
    val next = redoStack.removeLast()
    undoStack.addLast(current)
    applySnapshot(next, "Redid edit")
  }

  private suspend fun pushUndoAndApply(
    previousBytes: ByteArray,
    updatedBytes: ByteArray,
    status: String,
    overridePageCount: Int? = null,
    overridePageIndex: Int? = null
  ) {
    if (undoStack.size >= 10) undoStack.removeFirst()
    undoStack.addLast(previousBytes)
    redoStack.clear()
    currentPdfBytes = updatedBytes
    pageBitmapCache.evictAll()

    // Persist immediately to AES-256 encrypted local storage for zero-loss offline reliability
    val savedEntity = withContext(Dispatchers.IO) {
      repository.saveEditedPdfBytes(_uiState.value.docId, updatedBytes, incrementEditCount = true)
    }

    val nextRev = _uiState.value.revision + 1
    val nextPageCount = overridePageCount ?: savedEntity.pageCount
    val nextPageIndex = (overridePageIndex ?: _uiState.value.currentPageIndex)
      .coerceIn(0, (nextPageCount - 1).coerceAtLeast(0))

    _uiState.update {
      it.copy(
        isProcessingEdit = false,
        pageCount = nextPageCount,
        currentPageIndex = nextPageIndex,
        hasUnsavedChanges = false,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        revision = nextRev,
        statusMessage = "$status (Encrypted)"
      )
    }
    loadPage(nextPageIndex, forceRefreshFile = true)
  }

  private fun applySnapshot(snapshotBytes: ByteArray, status: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true) }
      currentPdfBytes = snapshotBytes
      pageBitmapCache.evictAll()
      val savedEntity = withContext(Dispatchers.IO) {
        repository.saveEditedPdfBytes(_uiState.value.docId, snapshotBytes, incrementEditCount = false)
      }
      val nextRev = _uiState.value.revision + 1
      val safePage = _uiState.value.currentPageIndex.coerceIn(0, (savedEntity.pageCount - 1).coerceAtLeast(0))
      _uiState.update {
        it.copy(
          isProcessingEdit = false,
          pageCount = savedEntity.pageCount,
          currentPageIndex = safePage,
          canUndo = undoStack.isNotEmpty(),
          canRedo = redoStack.isNotEmpty(),
          revision = nextRev,
          selectedTextElement = null,
          selectedImageElement = null,
          statusMessage = status
        )
      }
      loadPage(safePage, forceRefreshFile = true)
    }
  }

  fun exportToUri(uri: Uri) {
    val bytes = currentPdfBytes ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isProcessingEdit = true) }
      runCatching {
        repository.exportToUri(app.applicationContext, uri, bytes)
      }.onSuccess {
        _uiState.update {
          it.copy(isProcessingEdit = false, statusMessage = "Exported PDF successfully")
        }
      }.onFailure { t ->
        _uiState.update {
          it.copy(isProcessingEdit = false, errorMessage = t.message ?: "Export failed")
        }
      }
    }
  }

  fun prepareShareFile(onReady: (File) -> Unit) {
    val bytes = currentPdfBytes ?: return
    val title = _uiState.value.title
    viewModelScope.launch {
      runCatching {
        repository.createShareFile(title, bytes)
      }.onSuccess { file ->
        onReady(file)
      }.onFailure { t ->
        _uiState.update { it.copy(errorMessage = t.message ?: "Unable to prepare share file") }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
  }

  override fun onCleared() {
    super.onCleared()
    pageBitmapCache.evictAll()
    viewModelScope.launch(Dispatchers.IO) {
      repository.clearRenderCache()
    }
  }
}
