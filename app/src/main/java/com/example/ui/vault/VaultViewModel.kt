package com.example.ui.vault

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FolioApplication
import com.example.data.PdfDocumentEntity
import com.example.data.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultUiState(
  val documents: List<PdfDocumentEntity> = emptyList(),
  val searchQuery: String = "",
  val thumbnails: Map<String, Bitmap> = emptyMap(),
  val isImporting: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null
) {
  val filteredDocuments: List<PdfDocumentEntity>
    get() = if (searchQuery.isBlank()) {
      documents
    } else {
      val q = searchQuery.trim().lowercase()
      documents.filter { it.title.lowercase().contains(q) }
    }
}

class VaultViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as FolioApplication
  private val repository = app.repository
  private val themePreferences = app.themePreferences

  private val searchQuery = MutableStateFlow("")
  private val thumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
  private val isImporting = MutableStateFlow(false)
  private val errorMessage = MutableStateFlow<String?>(null)
  private val statusMessage = MutableStateFlow<String?>(null)

  val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = ThemeMode.DARK
  )

  val uiState: StateFlow<VaultUiState> = combine(
    repository.documents,
    searchQuery,
    thumbnails,
    isImporting,
    errorMessage,
    statusMessage
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val docs = values[0] as List<PdfDocumentEntity>
    val query = values[1] as String
    @Suppress("UNCHECKED_CAST")
    val thumbs = values[2] as Map<String, Bitmap>
    val busy = values[3] as Boolean
    val err = values[4] as String?
    val status = values[5] as String?

    VaultUiState(
      documents = docs,
      searchQuery = query,
      thumbnails = thumbs,
      isImporting = busy,
      errorMessage = err,
      statusMessage = status
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = VaultUiState()
  )

  init {
    viewModelScope.launch {
      repository.documents.collect { docs ->
        docs.forEach { doc ->
          if (!thumbnails.value.containsKey(doc.id)) {
            loadThumbnail(doc.id)
          }
        }
      }
    }
  }

  fun refreshThumbnail(docId: String) {
    viewModelScope.launch {
      loadThumbnail(docId)
    }
  }

  private suspend fun loadThumbnail(docId: String) {
    val bmp = repository.readThumbnail(docId)
    if (bmp != null) {
      thumbnails.update { it + (docId to bmp) }
    }
  }

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun cycleThemeMode() {
    viewModelScope.launch {
      val next = when (themeMode.value) {
        ThemeMode.SYSTEM -> ThemeMode.DARK
        ThemeMode.DARK -> ThemeMode.LIGHT
        ThemeMode.LIGHT -> ThemeMode.SYSTEM
      }
      themePreferences.setThemeMode(next)
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch {
      themePreferences.setThemeMode(mode)
    }
  }

  fun importPdf(uri: Uri, onImported: (String) -> Unit) {
    viewModelScope.launch {
      isImporting.value = true
      errorMessage.value = null
      runCatching {
        repository.importPdfFromUri(app.applicationContext, uri)
      }.onSuccess { entity ->
        loadThumbnail(entity.id)
        statusMessage.value = "Encrypted & saved '${entity.title}' to offline vault"
        onImported(entity.id)
      }.onFailure { t ->
        errorMessage.value = t.message ?: "Failed to import PDF"
      }
      isImporting.value = false
    }
  }

  fun createSamplePdf(onCreated: (String) -> Unit) {
    createTemplatePdf(com.example.pdf.PdfTemplateKind.PROPOSAL, onCreated)
  }

  fun createTemplatePdf(
    kind: com.example.pdf.PdfTemplateKind,
    onCreated: (String) -> Unit
  ) {
    viewModelScope.launch {
      isImporting.value = true
      errorMessage.value = null
      runCatching {
        repository.createTemplatePdf(kind)
      }.onSuccess { entity ->
        loadThumbnail(entity.id)
        statusMessage.value = "${entity.title} ready for offline editing"
        onCreated(entity.id)
      }.onFailure { t ->
        errorMessage.value = t.message ?: "Unable to create PDF document"
      }
      isImporting.value = false
    }
  }

  fun renameDocument(docId: String, newTitle: String) {
    if (newTitle.isBlank()) return
    viewModelScope.launch {
      repository.renameDocument(docId, newTitle)
      statusMessage.value = "Document renamed"
    }
  }

  fun deleteDocument(docId: String) {
    viewModelScope.launch {
      repository.deleteDocument(docId)
      thumbnails.update { it - docId }
      statusMessage.value = "Removed from local vault"
    }
  }

  fun clearMessages() {
    errorMessage.value = null
    statusMessage.value = null
  }
}
