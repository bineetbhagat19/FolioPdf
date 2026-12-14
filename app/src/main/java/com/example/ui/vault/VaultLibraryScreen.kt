package com.example.ui.vault

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PdfDocumentEntity
import com.example.data.ThemeMode
import com.example.pdf.PdfTemplateKind
import com.example.ui.theme.AgreementGreenEnd
import com.example.ui.theme.AgreementGreenStart
import com.example.ui.theme.FolioAmber
import com.example.ui.theme.FolioCyan
import com.example.ui.theme.FolioEmerald
import com.example.ui.theme.FolioPrimary
import com.example.ui.theme.InvoiceBlueEnd
import com.example.ui.theme.InvoiceBlueStart
import com.example.ui.theme.ProposalOrangeEnd
import com.example.ui.theme.ProposalOrangeStart
import com.example.ui.theme.ResumePurpleEnd
import com.example.ui.theme.ResumePurpleStart
import com.example.ui.theme.UploadHeroEnd
import com.example.ui.theme.UploadHeroMid
import com.example.ui.theme.UploadHeroStart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultLibraryScreen(
  uiState: VaultUiState,
  themeMode: ThemeMode,
  onCycleThemeMode: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onImportPdfUri: (android.net.Uri) -> Unit,
  onCreateSamplePdf: () -> Unit,
  onCreateTemplate: (PdfTemplateKind) -> Unit = { onCreateSamplePdf() },
  isAdFree: Boolean = false,
  onOpenRemoveAds: () -> Unit = {},
  onOpenDocument: (String) -> Unit,
  onRenameDocument: (String, String) -> Unit,
  onDeleteDocument: (String) -> Unit,
  onClearMessages: () -> Unit
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  var renameTarget by remember { mutableStateOf<PdfDocumentEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<PdfDocumentEntity?>(null) }

  val pdfPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      onImportPdfUri(uri)
    }
  }

  LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
    val msg = uiState.errorMessage ?: uiState.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      onClearMessages()
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 720.dp)
          .align(Alignment.TopCenter),
        contentPadding = PaddingValues(
          start = 18.dp,
          end = 18.dp,
          top = 12.dp,
          bottom = 36.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Minimal Header with Brand + Remove Ads + Theme Toggle
        item {
          StudioHeaderBar(
            themeMode = themeMode,
            isAdFree = isAdFree,
            onCycleThemeMode = onCycleThemeMode,
            onOpenRemoveAds = onOpenRemoveAds
          )
        }

        // Vibrant Blue -> Purple -> Pink Hero "Upload PDF" Card
        item {
          UploadPdfHeroButton(
            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
          )
        }

        // TEMPLATES Section Header
        item {
          SectionLabel(text = "TEMPLATES")
        }

        // 2x2 Gradient Template Grid (Invoice, Agreement, Resume, Proposal)
        item {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              TemplateGradientCard(
                title = "Invoice",
                icon = Icons.Outlined.ReceiptLong,
                gradientColors = listOf(InvoiceBlueStart, InvoiceBlueEnd),
                onClick = { onCreateTemplate(PdfTemplateKind.INVOICE) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("template_invoice_card")
              )
              TemplateGradientCard(
                title = "Agreement",
                icon = Icons.Outlined.Description,
                gradientColors = listOf(AgreementGreenStart, AgreementGreenEnd),
                onClick = { onCreateTemplate(PdfTemplateKind.AGREEMENT) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("template_agreement_card")
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              TemplateGradientCard(
                title = "Resume",
                icon = Icons.Rounded.AutoAwesome,
                gradientColors = listOf(ResumePurpleStart, ResumePurpleEnd),
                onClick = { onCreateTemplate(PdfTemplateKind.RESUME) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("template_resume_card")
              )
              TemplateGradientCard(
                title = "Proposal",
                icon = Icons.Outlined.Folder,
                gradientColors = listOf(ProposalOrangeStart, ProposalOrangeEnd),
                onClick = { onCreateTemplate(PdfTemplateKind.PROPOSAL) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("template_proposal_card")
              )
            }
          }
        }

        // Outlined Rainbow-Gradient-Border "Blank Document" Action Card
        item {
          BlankDocumentButton(
            onClick = { onCreateTemplate(PdfTemplateKind.BLANK) }
          )
        }

        // RECENT PROJECTS Section Header
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            SectionLabel(text = "RECENT PROJECTS")
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = FolioEmerald,
                modifier = Modifier.size(12.dp)
              )
              Text(
                text = "AES-256 OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        if (uiState.documents.size >= 3) {
          item {
            OutlinedTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchQueryChange,
              singleLine = true,
              placeholder = {
                Text(
                  text = stringResource(id = R.string.search_vault_hint),
                  style = MaterialTheme.typography.bodyLarge
                )
              },
              leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = "Search vault")
              },
              trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                  }
                }
              },
              shape = RoundedCornerShape(16.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = FolioPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("search_vault_input")
            )
          }
        }

        val filtered = uiState.filteredDocuments
        if (uiState.documents.isEmpty()) {
          item {
            EmptyRecentProjectsCard(
              onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
            )
          }
        } else if (filtered.isEmpty()) {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "No projects matching \"${uiState.searchQuery}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          items(filtered, key = { it.id }) { doc ->
            RecentProjectCard(
              document = doc,
              thumbnail = uiState.thumbnails[doc.id],
              formattedSize = Formatter.formatShortFileSize(context, doc.fileSizeBytes),
              onClick = { onOpenDocument(doc.id) },
              onRename = { renameTarget = doc },
              onDelete = { deleteTarget = doc }
            )
          }
        }
      }

      AnimatedVisibility(
        visible = uiState.isImporting,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f)),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              CircularProgressIndicator(color = FolioPrimary)
              Text(
                text = "Preparing Encrypted PDF…",
                style = MaterialTheme.typography.titleMedium
              )
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    RenameDocumentDialog(
      currentTitle = target.title,
      onDismiss = { renameTarget = null },
      onConfirm = { newName ->
        onRenameDocument(target.id, newName)
        renameTarget = null
      }
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete Encrypted PDF?") },
      text = {
        Text("\"${target.title}\" will be permanently erased from your local encrypted vault.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDocument(target.id)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun StudioHeaderBar(
  themeMode: ThemeMode,
  isAdFree: Boolean,
  onCycleThemeMode: () -> Unit,
  onOpenRemoveAds: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = stringResource(id = R.string.app_name),
      style = MaterialTheme.typography.displaySmall,
      color = MaterialTheme.colorScheme.onBackground
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Surface(
        onClick = onOpenRemoveAds,
        shape = CircleShape,
        color = if (isAdFree) FolioEmerald.copy(alpha = 0.16f) else FolioPrimary.copy(alpha = 0.16f),
        border = BorderStroke(
          1.dp,
          if (isAdFree) FolioEmerald.copy(alpha = 0.45f) else FolioPrimary.copy(alpha = 0.45f)
        ),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("remove_ads_header_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Icon(
            imageVector = if (isAdFree) Icons.Rounded.Lock else Icons.Rounded.AutoAwesome,
            contentDescription = if (isAdFree) "Ad-Free Pro" else "Remove Ads",
            tint = if (isAdFree) FolioEmerald else FolioPrimary,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = if (isAdFree) "Pro" else "No Ads",
            style = MaterialTheme.typography.labelMedium,
            color = if (isAdFree) FolioEmerald else FolioPrimary
          )
        }
      }

      Surface(
        onClick = onCycleThemeMode,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("theme_toggle_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          val icon = when (themeMode) {
            ThemeMode.DARK -> Icons.Rounded.DarkMode
            ThemeMode.LIGHT -> Icons.Rounded.LightMode
            ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
          }
          Icon(
            imageVector = icon,
            contentDescription = "Theme mode: ${themeMode.label}",
            tint = FolioPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = themeMode.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      }
    }
  }
}

@Composable
private fun UploadPdfHeroButton(onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = Color.Transparent,
    shadowElevation = 10.dp,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
    modifier = Modifier
      .fillMaxWidth()
      .height(112.dp)
      .clip(RoundedCornerShape(24.dp))
      .clickable(onClick = onClick)
      .testTag("empty_import_pdf_button")
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.horizontalGradient(
            colors = listOf(UploadHeroStart, UploadHeroMid, UploadHeroEnd)
          )
        )
        .padding(horizontal = 24.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
      ) {
        Box(
          modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(34.dp)
          )
        }
        Text(
          text = "Upload PDF",
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall,
    letterSpacing = 1.8.sp,
    fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = 4.dp)
  )
}

@Composable
private fun TemplateGradientCard(
  title: String,
  icon: ImageVector,
  gradientColors: List<Color>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = Color.Transparent,
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    modifier = modifier
      .height(154.dp)
      .clip(RoundedCornerShape(22.dp))
      .clickable(onClick = onClick)
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Brush.linearGradient(gradientColors))
        .padding(18.dp)
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
      ) {
        Box(
          modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = Color.White,
            modifier = Modifier.size(32.dp)
          )
        }

        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}

@Composable
private fun BlankDocumentButton(onClick: () -> Unit) {
  val borderBrush = Brush.horizontalGradient(
    colors = listOf(FolioPrimary, FolioCyan, FolioAmber.copy(alpha = 0.7f))
  )
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .height(66.dp)
      .border(width = 1.5.dp, brush = borderBrush, shape = RoundedCornerShape(18.dp))
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .testTag("blank_document_button")
  ) {
    Row(
      modifier = Modifier.fillMaxSize(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(FolioCyan, FolioPrimary))),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(24.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = "Blank Document",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
private fun EmptyRecentProjectsCard(onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier
      .fillMaxWidth()
      .height(164.dp)
      .clip(RoundedCornerShape(22.dp))
      .clickable(onClick = onClick)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(FolioPrimary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.Description,
          contentDescription = "Recent projects placeholder",
          tint = FolioPrimary,
          modifier = Modifier.size(36.dp)
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "Tap Upload PDF or choose a template above",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun RecentProjectCard(
  document: PdfDocumentEntity,
  thumbnail: android.graphics.Bitmap?,
  formattedSize: String,
  onClick: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val dateStr = remember(document.updatedAtMillis) {
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(document.updatedAtMillis))
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .testTag("pdf_card_${document.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(width = 68.dp, height = 86.dp)
      ) {
        if (thumbnail != null) {
          Image(
            bitmap = thumbnail.asImageBitmap(),
            contentDescription = "Preview of ${document.title}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Description,
              contentDescription = null,
              tint = FolioPrimary,
              modifier = Modifier.size(34.dp)
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Text(
          text = document.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          color = MaterialTheme.colorScheme.onSurface
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "${document.pageCount} ${if (document.pageCount == 1) "pg" else "pgs"} • $formattedSize",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          if (document.editCount > 0) {
            Surface(
              shape = CircleShape,
              color = FolioPrimary.copy(alpha = 0.16f)
            ) {
              Text(
                text = "${document.editCount} edits",
                style = MaterialTheme.typography.labelSmall,
                color = FolioPrimary,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
          }
        }
        Text(
          text = "Encrypted • $dateStr",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "Document options")
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false }
        ) {
          DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onRename()
            }
          )
          DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
              Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
              )
            },
            onClick = {
              menuExpanded = false
              onDelete()
            }
          )
        }
      }
    }
  }
}

@Composable
private fun RenameDocumentDialog(
  currentTitle: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit
) {
  var text by remember(currentTitle) { mutableStateOf(currentTitle.removeSuffix(".pdf")) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Rename PDF", fontWeight = FontWeight.SemiBold) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        label = { Text("Document title") },
        modifier = Modifier.fillMaxWidth()
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(text) },
        enabled = text.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = FolioPrimary)
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}
