package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.pdf.ImageEditRequest
import com.example.pdf.NormalizedPoint
import com.example.pdf.NormalizedRect
import com.example.pdf.PageOperation
import com.example.pdf.PdfFontFamilyOption
import com.example.pdf.PdfImageElement
import com.example.pdf.PdfTextElement
import com.example.pdf.TextEditRequest
import com.example.ui.theme.FolioCyan
import com.example.ui.theme.FolioElectricBlue
import com.example.ui.theme.FolioPrimary
import com.example.ui.theme.FolioPrimaryBright
import com.example.ui.theme.FolioRose
import kotlin.math.roundToInt

private val TextColorPalette = listOf(
  Color(0xFF0B1021), // Ink Black
  Color(0xFF475569), // Slate
  Color(0xFF4F46E5), // Indigo
  Color(0xFF06B6D4), // Cyan
  Color(0xFF059669), // Emerald
  Color(0xFFE11D48), // Crimson
  Color(0xFFFFFFFF)  // White
)

private val MaskBgPalette = listOf(
  Color(0xFFFFFFFF), // Pure White
  Color(0xFFF3F6FC), // Studio Paper
  Color(0xFFF1F5F9), // Light Slate
  Color(0xFF0F172A)  // Dark Banner
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TextEditBottomSheet(
  existingElement: PdfTextElement?,
  tapPositionNorm: Pair<Float, Float>?,
  pageIndex: Int,
  defaultTextColorArgb: Int = TextColorPalette.first().toArgb(),
  onDismiss: () -> Unit,
  onApply: (TextEditRequest) -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val initialText = existingElement?.text ?: ""
  val initialFontSize = existingElement?.fontSizePt ?: 14f
  val initialFamily = remember(existingElement) {
    val name = existingElement?.fontName?.lowercase() ?: ""
    when {
      name.contains("times") || name.contains("serif") -> PdfFontFamilyOption.TIMES
      name.contains("courier") || name.contains("mono") -> PdfFontFamilyOption.COURIER
      else -> PdfFontFamilyOption.HELVETICA
    }
  }
  val initialBold = remember(existingElement) {
    existingElement?.fontName?.lowercase()?.contains("bold") == true
  }
  val initialItalic = remember(existingElement) {
    val n = existingElement?.fontName?.lowercase() ?: ""
    n.contains("italic") || n.contains("oblique")
  }

  var textValue by remember { mutableStateOf(initialText) }
  var fontSize by remember { mutableFloatStateOf(initialFontSize.coerceIn(7f, 48f)) }
  var selectedFamily by remember { mutableStateOf(initialFamily) }
  var isBold by remember { mutableStateOf(initialBold) }
  var isItalic by remember { mutableStateOf(initialItalic) }
  var textColorArgb by remember { mutableIntStateOf(defaultTextColorArgb) }
  var maskBgArgb by remember { mutableIntStateOf(MaskBgPalette.first().toArgb()) }
  var maskOriginal by remember { mutableStateOf(existingElement != null) }

  var offsetX by remember {
    mutableFloatStateOf(existingElement?.bounds?.left ?: tapPositionNorm?.first ?: 0.1f)
  }
  var offsetY by remember {
    mutableFloatStateOf(existingElement?.bounds?.top ?: tapPositionNorm?.second ?: 0.2f)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = if (existingElement != null) "Edit PDF Text" else "Insert Text Layer",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        if (existingElement != null) {
          OutlinedButton(
            onClick = {
              onApply(
                TextEditRequest(
                  pageIndex = pageIndex,
                  originalBounds = existingElement.bounds,
                  text = "",
                  targetBounds = existingElement.bounds,
                  fontSizePt = fontSize,
                  fontFamily = selectedFamily,
                  isBold = isBold,
                  isItalic = isItalic,
                  textColorArgb = textColorArgb,
                  maskBackgroundArgb = maskBgArgb,
                  maskOriginalArea = true
                )
              )
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.testTag("delete_text_button")
          ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Remove")
          }
        }
      }

      OutlinedTextField(
        value = textValue,
        onValueChange = { textValue = it },
        label = { Text("Text content") },
        minLines = 2,
        maxLines = 5,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pdf_text_editor_input")
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Typography", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PdfFontFamilyOption.entries.forEach { family ->
            FilterChip(
              selected = selectedFamily == family,
              onClick = { selectedFamily = family },
              label = { Text(family.displayName) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = FolioPrimaryBright.copy(alpha = 0.16f),
                selectedLabelColor = FolioPrimaryBright
              )
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          FilterChip(
            selected = isBold,
            onClick = { isBold = !isBold },
            leadingIcon = { Icon(Icons.Rounded.FormatBold, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text("Bold") }
          )
          FilterChip(
            selected = isItalic,
            onClick = { isItalic = !isItalic },
            leadingIcon = { Icon(Icons.Rounded.FormatItalic, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text("Italic") }
          )
        }
      }

      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("Font Size", style = MaterialTheme.typography.labelLarge)
          Text(
            "${fontSize.roundToInt()} pt",
            style = MaterialTheme.typography.labelMedium,
            color = FolioPrimaryBright
          )
        }
        Slider(
          value = fontSize,
          onValueChange = { fontSize = it },
          valueRange = 7f..48f,
          colors = SliderDefaults.colors(
            thumbColor = FolioPrimaryBright,
            activeTrackColor = FolioPrimaryBright
          )
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ink Color", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          TextColorPalette.forEach { color ->
            val selected = textColorArgb == color.toArgb()
            Box(
              modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                  width = if (selected) 3.dp else 1.dp,
                  color = if (selected) FolioPrimaryBright else MaterialTheme.colorScheme.outline,
                  shape = CircleShape
                )
                .clickable { textColorArgb = color.toArgb() },
              contentAlignment = Alignment.Center
            ) {
              if (selected) {
                Icon(
                  Icons.Rounded.Check,
                  contentDescription = "Selected color",
                  tint = if (color == Color.White) Color.Black else Color.White,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
          }
        }
      }

      if (existingElement != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Replace Original Text", style = MaterialTheme.typography.labelLarge)
            Text(
              "Covers the previous text layer cleanly",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(checked = maskOriginal, onCheckedChange = { maskOriginal = it })
        }

        if (maskOriginal) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              "Paper Patch:",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MaskBgPalette.forEach { bg ->
              val selected = maskBgArgb == bg.toArgb()
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(bg)
                  .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) FolioPrimaryBright else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                  )
                  .clickable { maskBgArgb = bg.toArgb() }
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Position on Page", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Horizontal ${(offsetX * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = offsetX, onValueChange = { offsetX = it }, valueRange = 0.02f..0.88f)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Vertical ${(offsetY * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = offsetY, onValueChange = { offsetY = it }, valueRange = 0.02f..0.94f)
          }
        }
      }

      Button(
        onClick = {
          val targetRect = NormalizedRect(
            left = offsetX,
            top = offsetY,
            width = existingElement?.bounds?.width ?: 0.4f,
            height = existingElement?.bounds?.height ?: 0.04f
          )
          onApply(
            TextEditRequest(
              pageIndex = pageIndex,
              originalBounds = existingElement?.bounds,
              text = textValue,
              targetBounds = targetRect,
              fontSizePt = fontSize,
              fontFamily = selectedFamily,
              isBold = isBold,
              isItalic = isItalic,
              textColorArgb = textColorArgb,
              maskBackgroundArgb = maskBgArgb,
              maskOriginalArea = maskOriginal
            )
          )
        },
        enabled = textValue.isNotBlank() || existingElement != null,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FolioPrimary),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("apply_text_edit_button")
      ) {
        Text(
          text = if (existingElement != null) "Apply Text Edit" else "Insert Text into PDF",
          style = MaterialTheme.typography.labelLarge
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageEditBottomSheet(
  element: PdfImageElement,
  onDismiss: () -> Unit,
  onDragResizeOnCanvas: () -> Unit = {},
  onReplaceWithPickedImage: (NormalizedRect, Float) -> Unit,
  onApplyTransform: (ImageEditRequest) -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var left by remember(element.id) { mutableFloatStateOf(element.bounds.left) }
  var top by remember(element.id) { mutableFloatStateOf(element.bounds.top) }
  var width by remember(element.id) { mutableFloatStateOf(element.bounds.width.coerceIn(0.08f, 0.96f)) }
  var height by remember(element.id) { mutableFloatStateOf(element.bounds.height.coerceIn(0.06f, 0.92f)) }
  var rotationDeg by remember(element.id) { mutableFloatStateOf(0f) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Edit Embedded Image",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        OutlinedButton(
          onClick = {
            onApplyTransform(
              ImageEditRequest(
                pageIndex = element.pageIndex,
                targetElement = element,
                newBitmap = null,
                targetBounds = element.bounds,
                deleteOnly = true
              )
            )
          },
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
          modifier = Modifier.testTag("delete_image_button")
        ) {
          Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Remove")
        }
      }

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            modifier = Modifier.size(68.dp)
          ) {
            if (element.previewBitmap != null) {
              Image(
                bitmap = element.previewBitmap.asImageBitmap(),
                contentDescription = "Selected PDF image",
                contentScale = ContentScale.Crop
              )
            } else {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = FolioPrimaryBright)
              }
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = element.xObjectName ?: "Embedded Graphic",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "${element.pixelWidth} × ${element.pixelHeight} px",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Button(
          onClick = onDragResizeOnCanvas,
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("drag_resize_on_page_button")
        ) {
          Icon(Icons.Rounded.OpenWith, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Drag & Resize",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White
          )
        }

        Button(
          onClick = {
            onReplaceWithPickedImage(
              NormalizedRect(left, top, width.coerceAtMost(1f - left), height.coerceAtMost(1f - top)),
              rotationDeg
            )
          },
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = FolioCyan),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("replace_image_picker_button")
        ) {
          Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Replace",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Position & Scale", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(modifier = Modifier.weight(1f)) {
            Text("X ${(left * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = left, onValueChange = { left = it.coerceAtMost(1f - width) }, valueRange = 0f..0.9f)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Y ${(top * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = top, onValueChange = { top = it.coerceAtMost(1f - height) }, valueRange = 0f..0.9f)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Width ${(width * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = width, onValueChange = { width = it }, valueRange = 0.08f..0.96f)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Height ${(height * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            Slider(value = height, onValueChange = { height = it }, valueRange = 0.06f..0.92f)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Rotate:", style = MaterialTheme.typography.labelLarge)
        listOf(0f, 90f, 180f, 270f).forEach { deg ->
          FilterChip(
            selected = rotationDeg == deg,
            onClick = { rotationDeg = deg },
            label = { Text("${deg.toInt()}°") }
          )
        }
      }

      Button(
        onClick = {
          onApplyTransform(
            ImageEditRequest(
              pageIndex = element.pageIndex,
              targetElement = element,
              newBitmap = null,
              targetBounds = NormalizedRect(
                left = left,
                top = top,
                width = width.coerceAtMost(1f - left),
                height = height.coerceAtMost(1f - top)
              ),
              rotationDegrees = rotationDeg,
              deleteOnly = false
            )
          )
        },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FolioPrimary),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("apply_image_transform_button")
      ) {
        Text("Apply Image Changes", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageOperationsBottomSheet(
  currentPageNumber: Int,
  totalPages: Int,
  onDismiss: () -> Unit,
  onOperation: (PageOperation) -> Unit
) {
  val sheetState = rememberModalBottomSheetState()
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "Page $currentPageNumber of $totalPages Tools",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
      )

      Surface(
        onClick = {
          onOperation(PageOperation.ROTATE_90_CW)
          onDismiss()
        },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Rounded.RotateRight, contentDescription = null, tint = FolioPrimaryBright)
          Column {
            Text("Rotate Page 90° Clockwise", style = MaterialTheme.typography.titleMedium)
            Text("Permanently rotates this page in the PDF", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      Surface(
        onClick = {
          onOperation(PageOperation.ADD_BLANK_PAGE_AFTER)
          onDismiss()
        },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Rounded.NoteAdd, contentDescription = null, tint = FolioCyan)
          Column {
            Text("Insert Blank Page After", style = MaterialTheme.typography.titleMedium)
            Text("Adds a new page matching current dimensions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      if (totalPages > 1) {
        Surface(
          onClick = {
            onOperation(PageOperation.DELETE_CURRENT_PAGE)
            onDismiss()
          },
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Column {
              Text("Delete Current Page", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
              Text("Removes page $currentPageNumber from document", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
            }
          }
        }
      }
    }
  }
}

private val SignatureInkPalette = listOf(
  Color(0xFF0B1021), // Ink Black
  Color(0xFF1D4ED8), // Executive Blue
  Color(0xFFDC2626), // Crimson Red
  Color(0xFF047857), // Forest Green
  Color(0xFF7C3AED)  // Royal Purple
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePadBottomSheet(
  initialColorArgb: Int,
  onColorChange: (Int) -> Unit,
  onDismiss: () -> Unit,
  onConfirmSignature: (List<List<NormalizedPoint>>, Int) -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedColorArgb by remember { mutableIntStateOf(initialColorArgb) }
  var completedStrokes by remember { mutableStateOf<List<List<NormalizedPoint>>>(emptyList()) }
  var activeStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
  var padSize by remember { mutableStateOf(IntSize(1, 1)) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Draw Signature",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "Pick an ink color and sign below",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // Signature Color Picker Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Ink Color",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SignatureInkPalette.forEach { swatch ->
          val argb = swatch.toArgb()
          val isSelected = selectedColorArgb == argb
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(swatch)
              .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) FolioElectricBlue else MaterialTheme.colorScheme.outline,
                shape = CircleShape
              )
              .clickable {
                selectedColorArgb = argb
                onColorChange(argb)
              }
              .testTag("sign_sheet_color_${argb}"),
            contentAlignment = Alignment.Center
          ) {
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected signature color",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }
      }

      // White Signature Drawing Canvas
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .fillMaxWidth()
          .height(200.dp)
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .onSizeChanged { padSize = it }
            .pointerInput(padSize) {
              detectDragGestures(
                onDragStart = { offset ->
                  if (padSize.width > 0 && padSize.height > 0) {
                    val p = NormalizedPoint(
                      x = (offset.x / padSize.width.toFloat()).coerceIn(0f, 1f),
                      y = (offset.y / padSize.height.toFloat()).coerceIn(0f, 1f)
                    )
                    activeStroke = listOf(p)
                  }
                },
                onDrag = { change, _ ->
                  change.consume()
                  if (padSize.width > 0 && padSize.height > 0) {
                    val p = NormalizedPoint(
                      x = (change.position.x / padSize.width.toFloat()).coerceIn(0f, 1f),
                      y = (change.position.y / padSize.height.toFloat()).coerceIn(0f, 1f)
                    )
                    activeStroke = activeStroke + p
                  }
                },
                onDragEnd = {
                  if (activeStroke.isNotEmpty()) {
                    completedStrokes = completedStrokes + listOf(activeStroke)
                    activeStroke = emptyList()
                  }
                },
                onDragCancel = {
                  activeStroke = emptyList()
                }
              )
            }
            .testTag("signature_canvas")
        ) {
          Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            // Subtle signature guide line
            val lineY = size.height * 0.76f
            drawLine(
              color = Color(0xFFCBD5E1),
              start = Offset(24.dp.toPx(), lineY),
              end = Offset(size.width - 24.dp.toPx(), lineY),
              strokeWidth = 1.5.dp.toPx()
            )

            val strokeColor = Color(selectedColorArgb)
            val allStrokes = if (activeStroke.isNotEmpty()) completedStrokes + listOf(activeStroke) else completedStrokes
            allStrokes.forEach { pts ->
              if (pts.isEmpty()) return@forEach
              val path = Path().apply {
                moveTo(pts[0].x * size.width, pts[0].y * size.height)
                for (i in 1 until pts.size) {
                  lineTo(pts[i].x * size.width, pts[i].y * size.height)
                }
              }
              drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(
                  width = 4.dp.toPx(),
                  cap = StrokeCap.Round,
                  join = StrokeJoin.Round
                )
              )
            }
          }

          if (completedStrokes.isEmpty() && activeStroke.isEmpty()) {
            Text(
              text = "Sign here",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF94A3B8),
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = 22.dp)
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedButton(
          onClick = {
            completedStrokes = emptyList()
            activeStroke = emptyList()
          },
          enabled = completedStrokes.isNotEmpty() || activeStroke.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("clear_signature_button")
        ) {
          Text("Clear", color = if (completedStrokes.isNotEmpty()) FolioRose else MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Button(
          onClick = { onConfirmSignature(completedStrokes, selectedColorArgb) },
          enabled = completedStrokes.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = FolioElectricBlue),
          modifier = Modifier
            .weight(1.6f)
            .height(48.dp)
            .testTag("confirm_signature_button")
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Place Signature", color = Color.White)
        }
      }
    }
  }
}
