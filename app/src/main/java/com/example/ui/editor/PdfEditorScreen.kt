package com.example.ui.editor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.pdf.EditorTool
import com.example.pdf.NormalizedPoint
import com.example.pdf.NormalizedRect
import com.example.pdf.PdfStrokePath
import com.example.ui.theme.FolioCyan
import com.example.ui.theme.FolioCyanBright
import com.example.ui.theme.FolioElectricBlue
import com.example.ui.theme.FolioEmerald
import com.example.ui.theme.FolioPrimary
import com.example.ui.theme.FolioPrimaryBright
import com.example.ui.theme.FolioRose
import kotlin.math.hypot
import kotlin.math.roundToInt

private val PenColorPalette = listOf(
  Color(0xFF0B1021),
  Color(0xFF2563EB),
  Color(0xFFEF4444),
  Color(0xFF10B981),
  Color(0xFF8B5CF6),
  Color(0xFFF59E0B),
  Color(0xFFFFFFFF)
)

private val HighlightColorPalette = listOf(
  Color(0xFFFACC15),
  Color(0xFF4ADE80),
  Color(0xFF38BDF8),
  Color(0xFFFB7185),
  Color(0xFFC084FC),
  Color(0xFFFB923C)
)

private val SignColorPalette = listOf(
  Color(0xFF0B1021),
  Color(0xFF1D4ED8),
  Color(0xFFDC2626),
  Color(0xFF047857),
  Color(0xFF7C3AED)
)

private val QuickTextColorPalette = listOf(
  Color(0xFF0B1021),
  Color(0xFF475569),
  Color(0xFF2563EB),
  Color(0xFF06B6D4),
  Color(0xFF059669),
  Color(0xFFE11D48),
  Color(0xFFFFFFFF)
)

@Composable
fun PdfEditorScreen(
  uiState: PdfEditorUiState,
  onNavigateBack: () -> Unit,
  onSelectPage: (Int) -> Unit,
  onSelectTool: (EditorTool) -> Unit,
  onToggleGuides: () -> Unit,
  onCanvasTap: (Float, Float) -> Unit,
  onDismissSheets: () -> Unit,
  onCommitTextEdit: (com.example.pdf.TextEditRequest) -> Unit,
  onCommitImageEdit: (com.example.pdf.ImageEditRequest) -> Unit,
  onReplaceImageWithUri: (com.example.pdf.PdfImageElement, android.net.Uri, NormalizedRect, Float) -> Unit,
  onStartNewImagePlacement: (android.net.Uri) -> Unit,
  onUpdatePendingImageBounds: (NormalizedRect, Float?) -> Unit,
  onRotatePendingImage: () -> Unit = {},
  onCancelPendingImage: () -> Unit,
  onCommitPendingImage: () -> Unit,
  onUpdatePendingWhiteoutBounds: (NormalizedRect) -> Unit = {},
  onCancelPendingWhiteout: () -> Unit = {},
  onCommitPendingWhiteout: () -> Unit = {},
  onSetPenColor: (Int) -> Unit = {},
  onCyclePenWidth: () -> Unit = {},
  onSetHighlightColor: (Int) -> Unit = {},
  onCycleHighlightWidth: () -> Unit = {},
  onSetSignColor: (Int) -> Unit = {},
  onSetAddTextColor: (Int) -> Unit = {},
  onAddCompletedInkStroke: (List<NormalizedPoint>) -> Unit = {},
  onUndoPendingInkStroke: () -> Unit = {},
  onClearPendingInkStrokes: () -> Unit = {},
  onCommitPendingInkStrokes: () -> Unit = {},
  onStartSignaturePlacement: (List<List<NormalizedPoint>>, Int) -> Unit = { _, _ -> },
  onStartCanvasEditForImage: (com.example.pdf.PdfImageElement) -> Unit = {},
  onPageOperation: (com.example.pdf.PageOperation) -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onExportToUri: (android.net.Uri) -> Unit,
  onPrepareShareFile: ((java.io.File) -> Unit) -> Unit,
  onClearMessages: () -> Unit,
  isAdFree: Boolean = false,
  rewardedCredits: Int = 0,
  rewardedAdState: com.example.monetization.RewardedAdUiState = com.example.monetization.RewardedAdUiState(),
  onConsumeExportCredit: suspend () -> Boolean = { true },
  onWatchRewardedAdForExport: (() -> Unit) -> Unit = { it() },
  onOpenRemoveAds: () -> Unit = {}
) {
  BackHandler(onBack = onNavigateBack)

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var menuExpanded by remember { mutableStateOf(false) }
  var showPageOpsSheet by remember { mutableStateOf(false) }
  var showSignaturePad by remember { mutableStateOf(false) }
  var activeLiveStrokePoints by remember(uiState.currentPageIndex, uiState.activeTool) {
    mutableStateOf<List<NormalizedPoint>>(emptyList())
  }
  var pendingExportAction by remember { mutableStateOf<(() -> Unit)?>(null) }

  var pendingReplaceArgs by remember {
    mutableStateOf<Triple<com.example.pdf.PdfImageElement, NormalizedRect, Float>?>(null)
  }

  val addImageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onStartNewImagePlacement(uri)
    } else {
      onSelectTool(EditorTool.SELECT)
    }
  }

  val replaceImageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    val args = pendingReplaceArgs
    pendingReplaceArgs = null
    if (uri != null && args != null) {
      onReplaceImageWithUri(args.first, uri, args.second, args.third)
    }
  }

  val exportPdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf")
  ) { uri ->
    if (uri != null) {
      onExportToUri(uri)
    }
  }

  LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
    val msg = uiState.errorMessage ?: uiState.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      onClearMessages()
    }
  }

  var zoomScale by remember(uiState.currentPageIndex) { mutableFloatStateOf(1f) }
  var panOffset by remember(uiState.currentPageIndex) { mutableStateOf(Offset.Zero) }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      FloatingEditorTopBar(
        title = uiState.title,
        textCount = uiState.inspection?.textElements?.size ?: 0,
        imageCount = uiState.inspection?.imageElements?.size ?: 0,
        canUndo = uiState.canUndo && !uiState.isProcessingEdit,
        canRedo = uiState.canRedo && !uiState.isProcessingEdit,
        showGuides = uiState.showElementGuides,
        menuExpanded = menuExpanded,
        onMenuExpandedChange = { menuExpanded = it },
        onNavigateBack = onNavigateBack,
        onUndo = onUndo,
        onRedo = onRedo,
        onToggleGuides = onToggleGuides,
        onExportClick = {
          menuExpanded = false
          val launchSave = {
            exportPdfLauncher.launch(uiState.title.ifBlank { "edited.pdf" })
          }
          when {
            isAdFree -> launchSave()
            rewardedCredits > 0 -> {
              coroutineScope.launch {
                onConsumeExportCredit()
                launchSave()
              }
            }
            else -> pendingExportAction = launchSave
          }
        },
        onShareClick = {
          menuExpanded = false
          val launchShare = {
            onPrepareShareFile { file ->
              val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
              )
              val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              context.startActivity(Intent.createChooser(intent, "Share PDF"))
            }
          }
          when {
            isAdFree -> launchShare()
            rewardedCredits > 0 -> {
              coroutineScope.launch {
                onConsumeExportCredit()
                launchShare()
              }
            }
            else -> pendingExportAction = launchShare
          }
        },
        onPageToolsClick = {
          menuExpanded = false
          showPageOpsSheet = true
        },
        isAdFree = isAdFree,
        onRemoveAdsClick = {
          menuExpanded = false
          onOpenRemoveAds()
        }
      )
    },
    bottomBar = {
      ScreenshotEditorBottomDock(
        uiState = uiState,
        onSelectTool = { tool ->
          when (tool) {
            EditorTool.ADD_IMAGE -> {
              addImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
            EditorTool.SIGN -> {
              onSelectTool(EditorTool.SIGN)
              showSignaturePad = true
            }
            else -> {
              if (uiState.pendingImagePlacement != null) {
                onCancelPendingImage()
              }
              onSelectTool(tool)
            }
          }
        },
        onOpenPages = { showPageOpsSheet = true },
        onOpenSignaturePad = { showSignaturePad = true },
        onPrevPage = { onSelectPage(uiState.currentPageIndex - 1) },
        onNextPage = { onSelectPage(uiState.currentPageIndex + 1) },
        onRotateImage = onRotatePendingImage,
        onCancelImage = onCancelPendingImage,
        onCommitImage = onCommitPendingImage,
        onCancelWhiteout = onCancelPendingWhiteout,
        onCommitWhiteout = onCommitPendingWhiteout,
        onSetPenColor = onSetPenColor,
        onCyclePenWidth = onCyclePenWidth,
        onSetHighlightColor = onSetHighlightColor,
        onCycleHighlightWidth = onCycleHighlightWidth,
        onSetSignColor = onSetSignColor,
        onSetAddTextColor = onSetAddTextColor,
        onUndoInkStroke = onUndoPendingInkStroke,
        onClearInkStrokes = onClearPendingInkStrokes,
        onCommitInkStrokes = onCommitPendingInkStrokes
      )
    }
  ) { innerPadding ->
    val dotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .clipToBounds()
        .background(MaterialTheme.colorScheme.background)
    ) {
      // Blueprint Dot-Grid Workspace Canvas Backdrop
      Canvas(modifier = Modifier.fillMaxSize()) {
        val spacing = 24.dp.toPx()
        var x = spacing * 0.5f
        while (x < size.width) {
          var y = spacing * 0.5f
          while (y < size.height) {
            drawCircle(color = dotColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
            y += spacing
          }
          x += spacing
        }
      }

      val isDrawingTool = uiState.activeTool == EditorTool.PEN || uiState.activeTool == EditorTool.HIGHLIGHT
      val hasActiveOverlay = uiState.pendingImagePlacement != null || uiState.pendingWhiteoutPlacement != null
      val hintText = when {
        uiState.pendingImagePlacement?.isSignature == true -> "Drag signature • Drag green handle to resize • Tap Apply"
        uiState.pendingImagePlacement != null -> "Drag image • Drag green handle to resize • Tap Apply"
        uiState.pendingWhiteoutPlacement != null -> "Drag or resize whiteout mask • Tap Apply"
        uiState.activeTool == EditorTool.PEN -> "Draw with your finger • Pick color below • Tap Apply"
        uiState.activeTool == EditorTool.HIGHLIGHT -> "Drag across text to highlight • Tap Apply"
        uiState.activeTool == EditorTool.SIGN -> "Tap Draw Sign below to sign document"
        uiState.activeTool == EditorTool.RECOGNIZE -> "Recognized layers highlighted • Tap any box to edit"
        uiState.activeTool == EditorTool.ADD_TEXT -> "Pick text color below & tap page to insert"
        else -> "Tap any highlighted text or image to edit"
      }

      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(isDrawingTool, hasActiveOverlay) {
            if (!isDrawingTool && !hasActiveOverlay) {
              detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                zoomScale = nextScale
                panOffset = if (nextScale <= 1.01f) {
                  Offset.Zero
                } else {
                  panOffset + pan
                }
              }
            }
          },
        contentAlignment = Alignment.Center
      ) {
        val pageAspect = remember(uiState.inspection, uiState.pageBitmap) {
          val insp = uiState.inspection
          val bmp = uiState.pageBitmap
          when {
            insp != null && insp.pageHeightPt > 0f -> insp.pageWidthPt / insp.pageHeightPt
            bmp != null && bmp.height > 0 -> bmp.width.toFloat() / bmp.height.toFloat()
            else -> 8.5f / 11f
          }
        }

        val maxW = maxWidth - 26.dp
        val maxH = maxHeight - 60.dp
        val fittedWidth = if (maxW / maxH > pageAspect) maxH * pageAspect else maxW

        var pagePixelSize by remember { mutableStateOf(IntSize(1, 1)) }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White,
          shadowElevation = 14.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .width(fittedWidth)
            .aspectRatio(pageAspect)
            .graphicsLayer {
              scaleX = zoomScale
              scaleY = zoomScale
              translationX = panOffset.x
              translationY = panOffset.y
            }
            .onSizeChanged { pagePixelSize = it }
            .pointerInput(uiState.activeTool, hasActiveOverlay, uiState.inspection, pagePixelSize) {
              if (hasActiveOverlay) return@pointerInput
              if (uiState.activeTool == EditorTool.PEN || uiState.activeTool == EditorTool.HIGHLIGHT) {
                detectDragGestures(
                  onDragStart = { offset ->
                    if (pagePixelSize.width > 0 && pagePixelSize.height > 0) {
                      activeLiveStrokePoints = listOf(
                        NormalizedPoint(
                          x = (offset.x / pagePixelSize.width.toFloat()).coerceIn(0f, 1f),
                          y = (offset.y / pagePixelSize.height.toFloat()).coerceIn(0f, 1f)
                        )
                      )
                    }
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    if (pagePixelSize.width > 0 && pagePixelSize.height > 0) {
                      val p = NormalizedPoint(
                        x = (change.position.x / pagePixelSize.width.toFloat()).coerceIn(0f, 1f),
                        y = (change.position.y / pagePixelSize.height.toFloat()).coerceIn(0f, 1f)
                      )
                      activeLiveStrokePoints = activeLiveStrokePoints + p
                    }
                  },
                  onDragEnd = {
                    if (activeLiveStrokePoints.isNotEmpty()) {
                      onAddCompletedInkStroke(activeLiveStrokePoints)
                      activeLiveStrokePoints = emptyList()
                    }
                  },
                  onDragCancel = {
                    activeLiveStrokePoints = emptyList()
                  }
                )
              } else {
                detectTapGestures { offset ->
                  if (pagePixelSize.width > 0 && pagePixelSize.height > 0) {
                    val nx = (offset.x / pagePixelSize.width.toFloat()).coerceIn(0f, 1f)
                    val ny = (offset.y / pagePixelSize.height.toFloat()).coerceIn(0f, 1f)
                    onCanvasTap(nx, ny)
                  }
                }
              }
            }
            .testTag("pdf_page_canvas")
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            uiState.pageBitmap?.let { bmp ->
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "PDF Page ${uiState.currentPageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
              )
            }

            // Live Pen & Highlight Vector Preview Layer
            if (uiState.pendingInkStrokes.isNotEmpty() || activeLiveStrokePoints.isNotEmpty()) {
              val pageWidthPt = uiState.inspection?.pageWidthPt?.coerceAtLeast(100f) ?: 612f
              Canvas(modifier = Modifier.fillMaxSize()) {
                val ptToPx = size.width / pageWidthPt
                fun drawStrokePath(stroke: PdfStrokePath) {
                  if (stroke.points.isEmpty()) return
                  val path = Path().apply {
                    moveTo(stroke.points[0].x * size.width, stroke.points[0].y * size.height)
                    for (i in 1 until stroke.points.size) {
                      lineTo(stroke.points[i].x * size.width, stroke.points[i].y * size.height)
                    }
                  }
                  val color = Color(stroke.colorArgb).let {
                    if (stroke.isHighlight) it.copy(alpha = 0.36f) else it
                  }
                  drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                      width = (stroke.strokeWidthPt * ptToPx).coerceAtLeast(2f),
                      cap = StrokeCap.Round,
                      join = StrokeJoin.Round
                    )
                  )
                }

                uiState.pendingInkStrokes.forEach { drawStrokePath(it) }
                if (activeLiveStrokePoints.isNotEmpty()) {
                  val isHighlight = uiState.activeTool == EditorTool.HIGHLIGHT
                  drawStrokePath(
                    PdfStrokePath(
                      points = activeLiveStrokePoints,
                      colorArgb = if (isHighlight) uiState.highlightColorArgb else uiState.penColorArgb,
                      strokeWidthPt = if (isHighlight) uiState.highlightStrokeWidthPt else uiState.penStrokeWidthPt,
                      isHighlight = isHighlight
                    )
                  )
                }
              }
            }

            val inspection = uiState.inspection
            val showGuidesNow = (uiState.showElementGuides || uiState.activeTool == EditorTool.RECOGNIZE) &&
              uiState.pendingImagePlacement == null &&
              uiState.pendingWhiteoutPlacement == null
            if (showGuidesNow && inspection != null) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                val emphasizeRecognize = uiState.activeTool == EditorTool.RECOGNIZE
                inspection.imageElements.forEach { img ->
                  val isSel = uiState.selectedImageElement?.id == img.id
                  drawRect(
                    color = if (isSel) FolioPrimaryBright.copy(alpha = 0.24f) else FolioCyan.copy(alpha = if (emphasizeRecognize) 0.18f else 0.10f),
                    topLeft = Offset(img.bounds.left * size.width, img.bounds.top * size.height),
                    size = Size(img.bounds.width * size.width, img.bounds.height * size.height)
                  )
                  drawRect(
                    color = if (isSel) FolioPrimaryBright else FolioCyan,
                    topLeft = Offset(img.bounds.left * size.width, img.bounds.top * size.height),
                    size = Size(img.bounds.width * size.width, img.bounds.height * size.height),
                    style = Stroke(width = if (isSel || emphasizeRecognize) 4f else 2.2f, pathEffect = dash)
                  )
                }
                inspection.textElements.forEach { txt ->
                  val isSel = uiState.selectedTextElement?.id == txt.id
                  drawRect(
                    color = if (isSel) FolioPrimaryBright.copy(alpha = 0.22f) else FolioPrimary.copy(alpha = if (emphasizeRecognize) 0.14f else 0.06f),
                    topLeft = Offset(txt.bounds.left * size.width, txt.bounds.top * size.height),
                    size = Size(txt.bounds.width * size.width, txt.bounds.height * size.height)
                  )
                  drawRect(
                    color = if (isSel) FolioPrimaryBright else FolioPrimaryBright.copy(alpha = if (emphasizeRecognize) 0.85f else 0.55f),
                    topLeft = Offset(txt.bounds.left * size.width, txt.bounds.top * size.height),
                    size = Size(txt.bounds.width * size.width, txt.bounds.height * size.height),
                    style = Stroke(width = if (isSel || emphasizeRecognize) 3.2f else 1.4f)
                  )
                }
              }
            }

            // Stationary full-page gesture handler for smooth, jitter-free overlay Move & Resize
            if (hasActiveOverlay) {
              val latestImagePlacement by rememberUpdatedState(uiState.pendingImagePlacement)
              val latestWhiteoutPlacement by rememberUpdatedState(uiState.pendingWhiteoutPlacement)
              val latestPagePixelSize by rememberUpdatedState(pagePixelSize)
              val density = LocalDensity.current
              val handleHalfPx = with(density) { 19.dp.toPx() }
              val resizeHitRadiusPx = with(density) { 32.dp.toPx() }
              val buttonAvoidRadiusPx = with(density) { 24.dp.toPx() }
              val movePadPx = with(density) { 12.dp.toPx() }

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .pointerInput(Unit) {
                    awaitEachGesture {
                      val down = awaitFirstDown(requireUnconsumed = false)
                      val pSize = latestPagePixelSize
                      if (pSize.width <= 0 || pSize.height <= 0) return@awaitEachGesture
                      val pageW = pSize.width.toFloat()
                      val pageH = pSize.height.toFloat()

                      val activeImg = latestImagePlacement
                      val activeWhiteout = latestWhiteoutPlacement
                      val bounds = activeImg?.bounds ?: activeWhiteout?.bounds ?: return@awaitEachGesture
                      val isWhiteout = activeImg == null

                      val pxW = (bounds.width * pageW).coerceAtLeast(36f)
                      val pxH = (bounds.height * pageH).coerceAtLeast(24f)
                      val offX = bounds.left * pageW
                      val offY = bounds.top * pageH

                      // Clamped handle centers matching rendered visual circle centers
                      val maxCX = (pageW - handleHalfPx).coerceAtLeast(handleHalfPx)
                      val maxCY = (pageH - handleHalfPx).coerceAtLeast(handleHalfPx)
                      val resizeCx = (offX + pxW).coerceIn(handleHalfPx, maxCX)
                      val resizeCy = (offY + pxH).coerceIn(handleHalfPx, maxCY)
                      val closeCx = (offX + pxW).coerceIn(handleHalfPx, maxCX)
                      val closeCy = offY.coerceIn(handleHalfPx, maxCY)
                      val rotateCx = (offX + pxW / 2f).coerceIn(handleHalfPx, maxCX)
                      val rotateCy = (offY - handleHalfPx - 6f).coerceAtLeast(handleHalfPx)

                      val startPos = down.position
                      val distToResize = hypot(startPos.x - resizeCx, startPos.y - resizeCy)
                      val distToClose = hypot(startPos.x - closeCx, startPos.y - closeCy)
                      val distToRotate = if (!isWhiteout) hypot(startPos.x - rotateCx, startPos.y - rotateCy) else Float.MAX_VALUE

                      // Let Rotate and Close buttons handle their own taps cleanly
                      if (distToClose <= buttonAvoidRadiusPx || distToRotate <= buttonAvoidRadiusPx) {
                        return@awaitEachGesture
                      }

                      val isResizeMode = distToResize <= resizeHitRadiusPx
                      val isMoveMode = !isResizeMode &&
                        startPos.x in (offX - movePadPx)..(offX + pxW + movePadPx) &&
                        startPos.y in (offY - movePadPx)..(offY + pxH + movePadPx)

                      if (!isResizeMode && !isMoveMode) return@awaitEachGesture

                      down.consume()
                      val startBounds = bounds
                      var pastTouchSlop = false

                      drag(down.id) { change ->
                        val totalDxPx = change.position.x - startPos.x
                        val totalDyPx = change.position.y - startPos.y
                        if (!pastTouchSlop) {
                          if (hypot(totalDxPx, totalDyPx) < viewConfiguration.touchSlop) {
                            return@drag
                          }
                          pastTouchSlop = true
                        }
                        change.consume()

                        val totalDx = totalDxPx / pageW
                        val totalDy = totalDyPx / pageH

                        if (isMoveMode) {
                          val nextLeft = (startBounds.left + totalDx)
                            .coerceIn(0f, (1f - startBounds.width).coerceAtLeast(0f))
                          val nextTop = (startBounds.top + totalDy)
                            .coerceIn(0f, (1f - startBounds.height).coerceAtLeast(0f))
                          val nextBounds = startBounds.copy(left = nextLeft, top = nextTop)
                          if (isWhiteout) {
                            onUpdatePendingWhiteoutBounds(nextBounds)
                          } else {
                            onUpdatePendingImageBounds(nextBounds, null)
                          }
                        } else {
                          if (isWhiteout) {
                            val nextW = (startBounds.width + totalDx)
                              .coerceIn(0.05f, (1f - startBounds.left).coerceAtLeast(0.05f))
                            val nextH = (startBounds.height + totalDy)
                              .coerceIn(0.025f, (1f - startBounds.top).coerceAtLeast(0.025f))
                            onUpdatePendingWhiteoutBounds(startBounds.copy(width = nextW, height = nextH))
                          } else {
                            val wPx = (startBounds.width * pageW).coerceAtLeast(1f)
                            val hPx = (startBounds.height * pageH).coerceAtLeast(1f)
                            val diagPx = hypot(wPx, hPx).coerceAtLeast(1f)
                            val projPx = (totalDxPx * (wPx / diagPx)) + (totalDyPx * (hPx / diagPx))
                            val rawScale = (diagPx + projPx) / diagPx
                            val minScale = maxOf(0.08f / startBounds.width, 0.05f / startBounds.height)
                            val maxScale = minOf(
                              (1f - startBounds.left) / startBounds.width,
                              (1f - startBounds.top) / startBounds.height
                            ).coerceAtLeast(minScale)
                            val clampedScale = rawScale.coerceIn(minScale, maxScale)
                            val nextW = (startBounds.width * clampedScale)
                              .coerceIn(0.08f, (1f - startBounds.left).coerceAtLeast(0.08f))
                            val nextH = (startBounds.height * clampedScale)
                              .coerceIn(0.05f, (1f - startBounds.top).coerceAtLeast(0.05f))
                            onUpdatePendingImageBounds(startBounds.copy(width = nextW, height = nextH), null)
                          }
                        }
                      }
                    }
                  }
              )
            }

            uiState.pendingImagePlacement?.let { placement ->
              val density = LocalDensity.current
              val pxW = (placement.bounds.width * pagePixelSize.width).roundToInt().coerceAtLeast(36)
              val pxH = (placement.bounds.height * pagePixelSize.height).roundToInt().coerceAtLeast(36)
              val offX = (placement.bounds.left * pagePixelSize.width).roundToInt()
              val offY = (placement.bounds.top * pagePixelSize.height).roundToInt()
              val handleHalfPx = with(density) { 19.dp.roundToPx() }
              val maxW = pagePixelSize.width.coerceAtLeast(1)
              val maxH = pagePixelSize.height.coerceAtLeast(1)

              Box(
                modifier = Modifier
                  .offset { IntOffset(offX, offY) }
                  .size(
                    width = with(density) { pxW.toDp() },
                    height = with(density) { pxH.toDp() }
                  )
                  .border(2.dp, FolioElectricBlue, RoundedCornerShape(4.dp))
              ) {
                Image(
                  bitmap = placement.bitmap.asImageBitmap(),
                  contentDescription = "New image placement preview",
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = placement.rotationDeg }
                )
              }

              // Floating Emerald Resize Handle (bottom-right corner — gesture handled in stationary layer)
              Box(
                modifier = Modifier
                  .offset {
                    IntOffset(
                      x = (offX + pxW - handleHalfPx).coerceIn(0, (maxW - handleHalfPx * 2).coerceAtLeast(0)),
                      y = (offY + pxH - handleHalfPx).coerceIn(0, (maxH - handleHalfPx * 2).coerceAtLeast(0))
                    )
                  }
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(FolioEmerald)
                  .border(2.dp, Color.White, CircleShape)
                  .testTag("canvas_resize_image_handle"),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.OpenWith,
                  contentDescription = "Drag to resize image",
                  tint = Color.White,
                  modifier = Modifier.size(19.dp)
                )
              }

              // Floating Blue Rotate Handle (top-center above image)
              OverlayCircleHandle(
                icon = Icons.Rounded.RotateRight,
                contentDescription = "Rotate image 90 degrees",
                containerColor = FolioElectricBlue,
                onClick = onRotatePendingImage,
                modifier = Modifier
                  .offset {
                    IntOffset(
                      x = (offX + pxW / 2 - handleHalfPx).coerceIn(0, (maxW - handleHalfPx * 2).coerceAtLeast(0)),
                      y = (offY - handleHalfPx * 2 - 6).coerceAtLeast(0)
                    )
                  }
                  .testTag("canvas_rotate_image_handle")
              )

              // Floating Coral-Red Close Handle (top-right corner)
              OverlayCircleHandle(
                icon = Icons.Rounded.Close,
                contentDescription = "Remove image overlay",
                containerColor = FolioRose,
                onClick = onCancelPendingImage,
                modifier = Modifier
                  .offset {
                    IntOffset(
                      x = (offX + pxW - handleHalfPx).coerceIn(0, (maxW - handleHalfPx * 2).coerceAtLeast(0)),
                      y = (offY - handleHalfPx).coerceIn(0, (maxH - handleHalfPx * 2).coerceAtLeast(0))
                    )
                  }
                  .testTag("canvas_remove_image_handle")
              )
            }

            uiState.pendingWhiteoutPlacement?.let { whiteout ->
              val density = LocalDensity.current
              val pxW = (whiteout.bounds.width * pagePixelSize.width).roundToInt().coerceAtLeast(32)
              val pxH = (whiteout.bounds.height * pagePixelSize.height).roundToInt().coerceAtLeast(24)
              val offX = (whiteout.bounds.left * pagePixelSize.width).roundToInt()
              val offY = (whiteout.bounds.top * pagePixelSize.height).roundToInt()
              val handleHalfPx = with(density) { 18.dp.roundToPx() }
              val maxW = pagePixelSize.width.coerceAtLeast(1)
              val maxH = pagePixelSize.height.coerceAtLeast(1)

              Box(
                modifier = Modifier
                  .offset { IntOffset(offX, offY) }
                  .size(
                    width = with(density) { pxW.toDp() },
                    height = with(density) { pxH.toDp() }
                  )
                  .background(Color.White.copy(alpha = 0.94f), RoundedCornerShape(3.dp))
                  .border(2.dp, FolioElectricBlue, RoundedCornerShape(3.dp))
              )

              Box(
                modifier = Modifier
                  .offset {
                    IntOffset(
                      x = (offX + pxW - handleHalfPx).coerceIn(0, (maxW - handleHalfPx * 2).coerceAtLeast(0)),
                      y = (offY + pxH - handleHalfPx).coerceIn(0, (maxH - handleHalfPx * 2).coerceAtLeast(0))
                    )
                  }
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(FolioEmerald)
                  .border(2.dp, Color.White, CircleShape)
                  .testTag("canvas_resize_whiteout_handle"),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.OpenWith,
                  contentDescription = "Resize whiteout mask",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }

              OverlayCircleHandle(
                icon = Icons.Rounded.Close,
                contentDescription = "Cancel whiteout",
                containerColor = FolioRose,
                onClick = onCancelPendingWhiteout,
                modifier = Modifier.offset {
                  IntOffset(
                    x = (offX + pxW - handleHalfPx).coerceIn(0, (maxW - handleHalfPx * 2).coerceAtLeast(0)),
                    y = (offY - handleHalfPx).coerceIn(0, (maxH - handleHalfPx * 2).coerceAtLeast(0))
                  )
                }
              )
            }
          }
        }
      }

      // Floating Helper Chip + Zoom Pill
      Row(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          shape = CircleShape,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          shadowElevation = 3.dp
        ) {
          Text(
            text = hintText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
          )
        }

        if (zoomScale > 1.05f) {
          Surface(
            onClick = {
              zoomScale = 1f
              panOffset = Offset.Zero
            },
            color = FolioPrimary,
            shape = CircleShape,
            shadowElevation = 3.dp
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Rounded.ZoomOutMap, contentDescription = "Reset zoom", tint = Color.White, modifier = Modifier.size(14.dp))
              Text("${(zoomScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }
      }

      AnimatedVisibility(
        visible = uiState.isLoading || uiState.isProcessingEdit,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center)
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          tonalElevation = 8.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = FolioPrimaryBright, strokeWidth = 2.5.dp)
            Text(
              text = if (uiState.isProcessingEdit) "Updating PDF & Encrypting…" else "Rendering Page…",
              style = MaterialTheme.typography.labelLarge
            )
          }
        }
      }
    }
  }

  if (uiState.selectedTextElement != null || uiState.pendingNewTextTapNorm != null) {
    TextEditBottomSheet(
      existingElement = uiState.selectedTextElement,
      tapPositionNorm = uiState.pendingNewTextTapNorm,
      pageIndex = uiState.currentPageIndex,
      defaultTextColorArgb = uiState.addTextColorArgb,
      onDismiss = onDismissSheets,
      onApply = onCommitTextEdit
    )
  }

  uiState.selectedImageElement?.let { imgEl ->
    ImageEditBottomSheet(
      element = imgEl,
      onDismiss = onDismissSheets,
      onDragResizeOnCanvas = { onStartCanvasEditForImage(imgEl) },
      onReplaceWithPickedImage = { bounds, rot ->
        pendingReplaceArgs = Triple(imgEl, bounds, rot)
        replaceImageLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onApplyTransform = onCommitImageEdit
    )
  }

  if (showPageOpsSheet) {
    PageOperationsBottomSheet(
      currentPageNumber = uiState.currentPageIndex + 1,
      totalPages = uiState.pageCount,
      onDismiss = { showPageOpsSheet = false },
      onOperation = onPageOperation
    )
  }

  if (showSignaturePad) {
    SignaturePadBottomSheet(
      initialColorArgb = uiState.signColorArgb,
      onColorChange = onSetSignColor,
      onDismiss = { showSignaturePad = false },
      onConfirmSignature = { strokes, colorArgb ->
        showSignaturePad = false
        onStartSignaturePlacement(strokes, colorArgb)
      }
    )
  }

  pendingExportAction?.let { action ->
    com.example.ui.monetization.ExportRewardGateDialog(
      rewardedAdState = rewardedAdState,
      onDismiss = { pendingExportAction = null },
      onWatchRewardedAd = {
        pendingExportAction = null
        onWatchRewardedAdForExport {
          coroutineScope.launch {
            onConsumeExportCredit()
            action()
          }
        }
      },
      onOpenRemoveAds = {
        pendingExportAction = null
        onOpenRemoveAds()
      },
      onContinueOfflineFallback = {
        pendingExportAction = null
        action()
      }
    )
  }
}

@Composable
private fun FloatingEditorTopBar(
  title: String,
  textCount: Int,
  imageCount: Int,
  canUndo: Boolean,
  canRedo: Boolean,
  showGuides: Boolean,
  menuExpanded: Boolean,
  onMenuExpandedChange: (Boolean) -> Unit,
  onNavigateBack: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleGuides: () -> Unit,
  onExportClick: () -> Unit,
  onShareClick: () -> Unit,
  onPageToolsClick: () -> Unit,
  isAdFree: Boolean = false,
  onRemoveAdsClick: () -> Unit = {}
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(horizontal = 12.dp, vertical = 8.dp)
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      shadowElevation = 4.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("editor_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to vault"
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title.ifBlank { "PDF Studio" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "$textCount text • $imageCount img layers",
            style = MaterialTheme.typography.labelSmall,
            color = FolioCyan
          )
        }

        IconButton(
          onClick = onUndo,
          enabled = canUndo,
          modifier = Modifier.testTag("undo_button")
        ) {
          Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
        }
        IconButton(
          onClick = onRedo,
          enabled = canRedo,
          modifier = Modifier.testTag("redo_button")
        ) {
          Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
        }
        IconButton(
          onClick = onToggleGuides,
          modifier = Modifier.testTag("toggle_guides_button")
        ) {
          Icon(
            imageVector = if (showGuides) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            contentDescription = "Toggle text & image guides",
            tint = if (showGuides) FolioPrimaryBright else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Box {
          IconButton(
            onClick = { onMenuExpandedChange(true) },
            modifier = Modifier.testTag("editor_more_menu")
          ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "Export and page options")
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { onMenuExpandedChange(false) }
          ) {
            DropdownMenuItem(
              text = { Text("Export / Save As PDF") },
              leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
              onClick = onExportClick
            )
            DropdownMenuItem(
              text = { Text("Share PDF") },
              leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
              onClick = onShareClick
            )
            DropdownMenuItem(
              text = { Text("Page Tools (Rotate / Add / Delete)") },
              leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
              onClick = onPageToolsClick
            )
            if (!isAdFree) {
              DropdownMenuItem(
                text = { Text("Remove Ads (Pro)") },
                leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, tint = FolioPrimaryBright) },
                onClick = onRemoveAdsClick
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OverlayCircleHandle(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  containerColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = containerColor,
    border = BorderStroke(2.dp, Color.White),
    shadowElevation = 6.dp,
    modifier = modifier.size(38.dp)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = Modifier.size(19.dp)
      )
    }
  }
}

@Composable
private fun ScreenshotEditorBottomDock(
  uiState: PdfEditorUiState,
  onSelectTool: (EditorTool) -> Unit,
  onOpenPages: () -> Unit,
  onOpenSignaturePad: () -> Unit,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onRotateImage: () -> Unit,
  onCancelImage: () -> Unit,
  onCommitImage: () -> Unit,
  onCancelWhiteout: () -> Unit,
  onCommitWhiteout: () -> Unit,
  onSetPenColor: (Int) -> Unit,
  onCyclePenWidth: () -> Unit,
  onSetHighlightColor: (Int) -> Unit,
  onCycleHighlightWidth: () -> Unit,
  onSetSignColor: (Int) -> Unit,
  onSetAddTextColor: (Int) -> Unit,
  onUndoInkStroke: () -> Unit,
  onClearInkStrokes: () -> Unit,
  onCommitInkStrokes: () -> Unit
) {
  val activeTool = uiState.activeTool
  val pendingImagePlacement = uiState.pendingImagePlacement
  val pendingWhiteoutPlacement = uiState.pendingWhiteoutPlacement
  val textCount = uiState.inspection?.textElements?.size ?: 0
  val imageCount = uiState.inspection?.imageElements?.size ?: 0

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp,
    shadowElevation = 12.dp,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
    ) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)

      // Top Context Action & Color Picker Strip
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when {
          pendingImagePlacement != null -> {
            if (pendingImagePlacement.isSignature) {
              Text(
                text = "Sign",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
              )
              ColorSwatchStrip(
                colors = SignColorPalette,
                selectedColorArgb = uiState.signColorArgb,
                onSelectColor = onSetSignColor,
                tagPrefix = "sign_color",
                modifier = Modifier.weight(1f)
              )
            } else {
              Text(
                text = "Image Overlay",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
              )
            }
            IconButton(
              onClick = onRotateImage,
              modifier = Modifier
                .size(38.dp)
                .testTag("overlay_rotate_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.RotateRight,
                contentDescription = "Rotate overlay",
                tint = MaterialTheme.colorScheme.onSurface
              )
            }
            Button(
              onClick = onCommitImage,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier
                .height(34.dp)
                .testTag("commit_image_button")
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Apply", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
              onClick = onCancelImage,
              modifier = Modifier
                .size(38.dp)
                .testTag("cancel_image_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Remove overlay",
                tint = FolioRose,
                modifier = Modifier.size(22.dp)
              )
            }
          }

          pendingWhiteoutPlacement != null -> {
            Text(
              text = "Whiteout Mask",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f)
            )
            Button(
              onClick = onCommitWhiteout,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
              modifier = Modifier
                .height(34.dp)
                .testTag("commit_whiteout_button")
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Apply", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
              onClick = onCancelWhiteout,
              modifier = Modifier
                .size(40.dp)
                .testTag("cancel_whiteout_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Cancel whiteout",
                tint = FolioRose,
                modifier = Modifier.size(22.dp)
              )
            }
          }

          activeTool == EditorTool.PEN -> {
            ColorSwatchStrip(
              colors = PenColorPalette,
              selectedColorArgb = uiState.penColorArgb,
              onSelectColor = onSetPenColor,
              tagPrefix = "pen_color",
              modifier = Modifier.weight(1f)
            )
            val widthLabel = when {
              uiState.penStrokeWidthPt < 2.5f -> "Fine"
              uiState.penStrokeWidthPt < 5.0f -> "Med"
              else -> "Bold"
            }
            Surface(
              onClick = onCyclePenWidth,
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.testTag("pen_width_toggle")
            ) {
              Text(
                text = widthLabel,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
            if (uiState.pendingInkStrokes.isNotEmpty()) {
              IconButton(
                onClick = onUndoInkStroke,
                modifier = Modifier.size(34.dp).testTag("undo_ink_stroke")
              ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo stroke", modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = onClearInkStrokes,
                modifier = Modifier.size(34.dp).testTag("clear_ink_strokes")
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Discard strokes", tint = FolioRose, modifier = Modifier.size(19.dp))
              }
              Button(
                onClick = onCommitInkStrokes,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp).testTag("commit_ink_button")
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Apply", color = Color.White, style = MaterialTheme.typography.labelMedium)
              }
            }
          }

          activeTool == EditorTool.HIGHLIGHT -> {
            ColorSwatchStrip(
              colors = HighlightColorPalette,
              selectedColorArgb = uiState.highlightColorArgb,
              onSelectColor = onSetHighlightColor,
              tagPrefix = "highlight_color",
              modifier = Modifier.weight(1f)
            )
            val markerLabel = when {
              uiState.highlightStrokeWidthPt < 14f -> "Slim"
              uiState.highlightStrokeWidthPt < 22f -> "Med"
              else -> "Wide"
            }
            Surface(
              onClick = onCycleHighlightWidth,
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.testTag("highlight_width_toggle")
            ) {
              Text(
                text = markerLabel,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
            if (uiState.pendingInkStrokes.isNotEmpty()) {
              IconButton(
                onClick = onUndoInkStroke,
                modifier = Modifier.size(34.dp).testTag("undo_highlight_stroke")
              ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo highlight", modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = onClearInkStrokes,
                modifier = Modifier.size(34.dp).testTag("clear_highlight_strokes")
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Discard highlights", tint = FolioRose, modifier = Modifier.size(19.dp))
              }
              Button(
                onClick = onCommitInkStrokes,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp).testTag("commit_highlight_button")
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Apply", color = Color.White, style = MaterialTheme.typography.labelMedium)
              }
            }
          }

          activeTool == EditorTool.SIGN -> {
            ColorSwatchStrip(
              colors = SignColorPalette,
              selectedColorArgb = uiState.signColorArgb,
              onSelectColor = onSetSignColor,
              tagPrefix = "sign_color",
              modifier = Modifier.weight(1f)
            )
            Button(
              onClick = onOpenSignaturePad,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
              modifier = Modifier
                .height(34.dp)
                .testTag("open_signature_pad_button")
            ) {
              Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Draw Sign", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
          }

          activeTool == EditorTool.ADD_TEXT -> {
            Text(
              text = "Color",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ColorSwatchStrip(
              colors = QuickTextColorPalette,
              selectedColorArgb = uiState.addTextColorArgb,
              onSelectColor = onSetAddTextColor,
              tagPrefix = "text_color",
              modifier = Modifier.weight(1f)
            )
          }

          else -> {
            val activeLabel = when (activeTool) {
              EditorTool.SELECT -> "View & Edit"
              EditorTool.RECOGNIZE -> "Recognize ($textCount text • $imageCount img)"
              else -> "Editor"
            }
            Text(
              text = activeLabel,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            if (uiState.pendingInkStrokes.isNotEmpty()) {
              Button(
                onClick = onCommitInkStrokes,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Save Ink (${uiState.pendingInkStrokes.size})", color = Color.White, style = MaterialTheme.typography.labelSmall)
              }
            }
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = onPrevPage,
                  enabled = uiState.currentPageIndex > 0,
                  modifier = Modifier.size(34.dp)
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous page",
                    modifier = Modifier.size(18.dp)
                  )
                }
                Text(
                  text = "${uiState.currentPageIndex + 1}/${uiState.pageCount}",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .testTag("page_indicator_text")
                )
                IconButton(
                  onClick = onNextPage,
                  enabled = uiState.currentPageIndex < uiState.pageCount - 1,
                  modifier = Modifier.size(34.dp)
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next page",
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))

      // Bottom Horizontal Scrollable Tool Tiles Row
      LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        item {
          BottomNavToolTile(
            label = "View",
            icon = Icons.Rounded.PanTool,
            selected = activeTool == EditorTool.SELECT && pendingImagePlacement == null && pendingWhiteoutPlacement == null,
            onClick = { onSelectTool(EditorTool.SELECT) },
            tag = "tool_select"
          )
        }
        item {
          BottomNavToolTile(
            label = "Add Text",
            icon = Icons.Rounded.TextFields,
            selected = activeTool == EditorTool.ADD_TEXT && pendingImagePlacement == null && pendingWhiteoutPlacement == null,
            onClick = { onSelectTool(EditorTool.ADD_TEXT) },
            tag = "tool_add_text"
          )
        }
        item {
          BottomNavToolTile(
            label = "Pen",
            icon = Icons.Rounded.Edit,
            selected = activeTool == EditorTool.PEN && pendingImagePlacement == null && pendingWhiteoutPlacement == null,
            onClick = { onSelectTool(EditorTool.PEN) },
            tag = "tool_pen"
          )
        }
        item {
          BottomNavToolTile(
            label = "Highlights",
            icon = Icons.Rounded.BorderColor,
            selected = activeTool == EditorTool.HIGHLIGHT && pendingImagePlacement == null && pendingWhiteoutPlacement == null,
            onClick = { onSelectTool(EditorTool.HIGHLIGHT) },
            tag = "tool_highlight"
          )
        }
        item {
          BottomNavToolTile(
            label = "Sign",
            icon = Icons.Rounded.Draw,
            selected = activeTool == EditorTool.SIGN || pendingImagePlacement?.isSignature == true,
            onClick = { onSelectTool(EditorTool.SIGN) },
            tag = "tool_sign"
          )
        }
        item {
          BottomNavToolTile(
            label = "Photos",
            icon = Icons.Rounded.Photo,
            selected = activeTool == EditorTool.ADD_IMAGE || (pendingImagePlacement != null && !pendingImagePlacement.isSignature),
            onClick = { onSelectTool(EditorTool.ADD_IMAGE) },
            tag = "tool_add_image"
          )
        }
        item {
          BottomNavToolTile(
            label = "Recognize",
            icon = Icons.Rounded.AutoFixHigh,
            selected = activeTool == EditorTool.RECOGNIZE && pendingImagePlacement == null && pendingWhiteoutPlacement == null,
            onClick = { onSelectTool(EditorTool.RECOGNIZE) },
            tag = "tool_recognize"
          )
        }
        item {
          BottomNavToolTile(
            label = "Whiteout",
            icon = Icons.Rounded.AutoFixNormal,
            selected = activeTool == EditorTool.WHITEOUT || pendingWhiteoutPlacement != null,
            onClick = { onSelectTool(EditorTool.WHITEOUT) },
            tag = "tool_whiteout"
          )
        }
        item {
          BottomNavToolTile(
            label = "Pages",
            icon = Icons.Rounded.Layers,
            selected = false,
            onClick = onOpenPages,
            tag = "tool_pages"
          )
        }
      }
    }
  }
}

@Composable
private fun ColorSwatchStrip(
  colors: List<Color>,
  selectedColorArgb: Int,
  onSelectColor: (Int) -> Unit,
  tagPrefix: String,
  modifier: Modifier = Modifier
) {
  LazyRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    items(colors) { swatch ->
      val argb = swatch.toArgb()
      val selected = selectedColorArgb == argb
      val checkTint = if (swatch.luminance() > 0.6f) Color(0xFF0B1021) else Color.White
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .clickable { onSelectColor(argb) }
          .testTag("${tagPrefix}_${argb}"),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(swatch)
            .border(
              width = if (selected) 2.5.dp else 1.dp,
              color = if (selected) FolioElectricBlue else MaterialTheme.colorScheme.outline,
              shape = CircleShape
            ),
          contentAlignment = Alignment.Center
        ) {
          if (selected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Selected color",
              tint = checkTint,
              modifier = Modifier.size(15.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BottomNavToolTile(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String
) {
  val containerColor = if (selected) {
    FolioElectricBlue
  } else {
    MaterialTheme.colorScheme.surfaceVariant
  }
  val borderColor = if (selected) {
    FolioCyanBright.copy(alpha = 0.7f)
  } else {
    MaterialTheme.colorScheme.outline
  }
  val contentColor = if (selected) {
    Color.White
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .size(width = 76.dp, height = 64.dp)
      .testTag(tag)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 4.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = contentColor,
        modifier = Modifier.size(24.dp)
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 11.sp,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        ),
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
