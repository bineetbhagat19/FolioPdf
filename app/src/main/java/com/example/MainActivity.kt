package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ThemeMode
import com.example.ui.editor.PdfEditorScreen
import com.example.ui.editor.PdfEditorViewModel
import com.example.ui.monetization.MonetizationViewModel
import com.example.ui.monetization.RemoveAdsBottomSheet
import com.example.ui.monetization.findActivity
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.FolioPdfTheme
import com.example.ui.vault.VaultLibraryScreen
import com.example.ui.vault.VaultViewModel

object FolioRoutes {
  const val SPLASH = "splash"
  const val LIBRARY = "library"
  const val EDITOR = "editor/{docId}"

  fun editorRoute(docId: String): String = "editor/$docId"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      val vaultViewModel: VaultViewModel = viewModel()
      val monetizationViewModel: MonetizationViewModel = viewModel()
      val themeMode by vaultViewModel.themeMode.collectAsStateWithLifecycle()
      val isAdFree by monetizationViewModel.isAdFree.collectAsStateWithLifecycle()
      val rewardedCredits by monetizationViewModel.rewardedCredits.collectAsStateWithLifecycle()
      val billingState by monetizationViewModel.billingState.collectAsStateWithLifecycle()
      val rewardedAdState by monetizationViewModel.rewardedAdState.collectAsStateWithLifecycle()
      val monetizationToast by monetizationViewModel.monetizationToast.collectAsStateWithLifecycle()

      val context = LocalContext.current
      val hostActivity = remember(context) { context.findActivity() ?: this@MainActivity }
      var showRemoveAdsSheet by remember { mutableStateOf(false) }

      val systemDark = isSystemInDarkTheme()
      val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }

      LaunchedEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle = if (isDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT
            )
          },
          navigationBarStyle = if (isDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT
            )
          }
        )
      }

      LaunchedEffect(monetizationToast, billingState.statusMessage) {
        val message = monetizationToast ?: billingState.statusMessage
        if (!message.isNullOrBlank()) {
          Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
          monetizationViewModel.clearMessages()
        }
      }

      FolioPdfTheme(themeMode = themeMode) {
        val navController = rememberNavController()
        val vaultUiState by vaultViewModel.uiState.collectAsStateWithLifecycle()

        NavHost(
          navController = navController,
          startDestination = FolioRoutes.SPLASH
        ) {
          composable(FolioRoutes.SPLASH) {
            SplashScreen(
              isDarkTheme = isDark,
              onSplashFinished = {
                navController.navigate(FolioRoutes.LIBRARY) {
                  popUpTo(FolioRoutes.SPLASH) { inclusive = true }
                }
              }
            )
          }

          composable(FolioRoutes.LIBRARY) {
            VaultLibraryScreen(
              uiState = vaultUiState,
              themeMode = themeMode,
              onCycleThemeMode = { vaultViewModel.cycleThemeMode() },
              onSearchQueryChange = { vaultViewModel.onSearchQueryChange(it) },
              onImportPdfUri = { uri ->
                vaultViewModel.importPdf(uri) { docId ->
                  navController.navigate(FolioRoutes.editorRoute(docId))
                }
              },
              onCreateSamplePdf = {
                vaultViewModel.createSamplePdf { docId ->
                  navController.navigate(FolioRoutes.editorRoute(docId))
                }
              },
              onCreateTemplate = { kind ->
                vaultViewModel.createTemplatePdf(kind) { docId ->
                  navController.navigate(FolioRoutes.editorRoute(docId))
                }
              },
              isAdFree = isAdFree,
              onOpenRemoveAds = { showRemoveAdsSheet = true },
              onOpenDocument = { docId ->
                navController.navigate(FolioRoutes.editorRoute(docId))
              },
              onRenameDocument = { docId, title ->
                vaultViewModel.renameDocument(docId, title)
              },
              onDeleteDocument = { docId ->
                vaultViewModel.deleteDocument(docId)
              },
              onClearMessages = { vaultViewModel.clearMessages() }
            )
          }

          composable(
            route = FolioRoutes.EDITOR,
            arguments = listOf(navArgument("docId") { type = NavType.StringType })
          ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId").orEmpty()
            val editorViewModel: PdfEditorViewModel = viewModel()
            val editorUiState by editorViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(docId) {
              if (docId.isNotEmpty()) {
                editorViewModel.openDocument(docId)
              }
            }

            PdfEditorScreen(
              uiState = editorUiState,
              onNavigateBack = {
                vaultViewModel.refreshThumbnail(docId)
                navController.popBackStack()
              },
              onSelectPage = { editorViewModel.selectPage(it) },
              onSelectTool = { editorViewModel.setTool(it) },
              onToggleGuides = { editorViewModel.toggleElementGuides() },
              onCanvasTap = { nx, ny -> editorViewModel.onCanvasTap(nx, ny) },
              onDismissSheets = { editorViewModel.dismissSelectionSheets() },
              onCommitTextEdit = { editorViewModel.commitTextEdit(it) },
              onCommitImageEdit = { editorViewModel.commitImageEdit(it) },
              onReplaceImageWithUri = { el, uri, rect, rot ->
                editorViewModel.commitImageReplacementFromUri(el, uri, rect, rot)
              },
              onStartNewImagePlacement = { uri ->
                editorViewModel.startNewImagePlacement(uri)
              },
              onUpdatePendingImageBounds = { rect, rot ->
                editorViewModel.updatePendingImageBounds(rect, rot)
              },
              onRotatePendingImage = { editorViewModel.rotatePendingImage90() },
              onCancelPendingImage = { editorViewModel.cancelPendingImagePlacement() },
              onCommitPendingImage = { editorViewModel.commitPendingImagePlacement() },
              onUpdatePendingWhiteoutBounds = { rect ->
                editorViewModel.updatePendingWhiteoutBounds(rect)
              },
              onCancelPendingWhiteout = { editorViewModel.cancelPendingWhiteoutPlacement() },
              onCommitPendingWhiteout = { editorViewModel.commitPendingWhiteoutPlacement() },
              onSetPenColor = { editorViewModel.setPenColor(it) },
              onCyclePenWidth = { editorViewModel.cyclePenWidth() },
              onSetHighlightColor = { editorViewModel.setHighlightColor(it) },
              onCycleHighlightWidth = { editorViewModel.cycleHighlightWidth() },
              onSetSignColor = { editorViewModel.setSignColor(it) },
              onSetAddTextColor = { editorViewModel.setAddTextColor(it) },
              onAddCompletedInkStroke = { editorViewModel.addCompletedInkStroke(it) },
              onUndoPendingInkStroke = { editorViewModel.undoLastPendingInkStroke() },
              onClearPendingInkStrokes = { editorViewModel.clearPendingInkStrokes() },
              onCommitPendingInkStrokes = { editorViewModel.commitPendingInkStrokes() },
              onStartSignaturePlacement = { strokes, color ->
                editorViewModel.startSignaturePlacement(strokes, color)
              },
              onStartCanvasEditForImage = { img ->
                editorViewModel.startEditingExistingImageOnCanvas(img)
              },
              onPageOperation = { editorViewModel.performPageOperation(it) },
              onUndo = { editorViewModel.undo() },
              onRedo = { editorViewModel.redo() },
              onExportToUri = { editorViewModel.exportToUri(it) },
              onPrepareShareFile = { cb -> editorViewModel.prepareShareFile(cb) },
              onClearMessages = { editorViewModel.clearMessages() },
              isAdFree = isAdFree,
              rewardedCredits = rewardedCredits,
              rewardedAdState = rewardedAdState,
              onConsumeExportCredit = { monetizationViewModel.consumeExportCreditIfNeeded() },
              onWatchRewardedAdForExport = { onReady ->
                monetizationViewModel.watchRewardedAd(
                  activity = hostActivity,
                  grantCredit = true,
                  onRewarded = onReady
                )
              },
              onOpenRemoveAds = { showRemoveAdsSheet = true }
            )
          }
        }

        if (showRemoveAdsSheet) {
          RemoveAdsBottomSheet(
            isAdFree = isAdFree,
            rewardedCredits = rewardedCredits,
            billingState = billingState,
            rewardedAdState = rewardedAdState,
            onDismiss = { showRemoveAdsSheet = false },
            onPurchaseRemoveAds = {
              monetizationViewModel.purchaseRemoveAds(hostActivity)
            },
            onRestorePurchases = {
              monetizationViewModel.restorePurchases()
            },
            onWatchTestRewardedAd = {
              monetizationViewModel.watchRewardedAd(
                activity = hostActivity,
                grantCredit = true
              )
            },
            onReloadRewardedAd = {
              monetizationViewModel.reloadRewardedAd()
            }
          )
        }
      }
    }
  }
}
