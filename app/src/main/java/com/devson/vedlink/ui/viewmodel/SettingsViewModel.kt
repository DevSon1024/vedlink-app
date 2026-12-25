package com.devson.vedlink.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.model.Link
import com.google.gson.GsonBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import com.google.gson.annotations.SerializedName
import com.devson.vedlink.ui.theme.AppThemePalette
import java.net.URI

data class SettingsUiState(
    val totalLinks: Int = 0,
    val favoriteLinks: Int = 0,
    val isDarkMode: Boolean = false,
    val autoFetchMetadata: Boolean = true
)

// Enhanced backup structure containing all database fields
data class BackupLinkItem(
    @SerializedName("url")
    val url: String,

    @SerializedName("canonical_url")
    val canonicalUrl: String? = null,

    @SerializedName("title")
    val title: String? = null,

    @SerializedName("description")
    val description: String? = null,

    @SerializedName("image_url")
    val imageUrl: String? = null,

    @SerializedName("favicon_url")
    val faviconUrl: String? = null,

    @SerializedName("domain")
    val domain: String? = null,

    @SerializedName("provider")
    val provider: String? = null,

    @SerializedName("folder_id")
    val folderId: Int? = null,

    @SerializedName("is_favorite")
    val isFavorite: Boolean = false,

    @SerializedName("is_pinned")
    val isPinned: Boolean = false,

    @SerializedName("is_archived")
    val isArchived: Boolean = false,

    @SerializedName("is_unread")
    val isUnread: Boolean = true,

    @SerializedName("notes")
    val notes: String? = null,

    @SerializedName("is_pinned_notes")
    val isPinnedNotes: Boolean = false,

    @SerializedName("notes_updated_at")
    val notesUpdatedAt: Long? = null,

    @SerializedName("metadata_state")
    val metadataState: String? = null,

    @SerializedName("created_at")
    val createdAt: Long? = null,

    @SerializedName("saved_at")
    val savedAt: Long? = null, // legacy fallback

    @SerializedName("updated_at")
    val updatedAt: Long? = null,

    @SerializedName("last_updated")
    val lastUpdated: Long? = null,

    @SerializedName("etag")
    val eTag: String? = null,

    @SerializedName("last_modified")
    val lastModified: String? = null,

    @SerializedName("tags")
    val tags: List<String>? = null
)

// Root backup structure
data class BackupData(
    @SerializedName("version")
    val version: Int = 2,

    @SerializedName("app_name")
    val appName: String = "VedLink",

    @SerializedName("export_timestamp")
    val exportTimestamp: Long = System.currentTimeMillis(),

    @SerializedName("total_links")
    val totalLinks: Int,

    @SerializedName("links")
    val links: List<BackupLinkItem>
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: LinkRepository,
    private val themePreferences: ThemePreferences,
    private val backupUseCase: com.devson.vedlink.domain.usecase.BackupUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _importPreview = MutableStateFlow<com.devson.vedlink.data.backup.model.ImportPreview?>(null)
    val importPreview: StateFlow<com.devson.vedlink.data.backup.model.ImportPreview?> = _importPreview.asStateFlow()

    private var pendingImportUri: Uri? = null

    // --- Appearance / Theme Flows ---
    val isDarkTheme: StateFlow<Boolean?> = themePreferences.themeMode.map { mode ->
        when (mode) {
            1 -> false
            2 -> true
            else -> null // System default
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val dynamicColor: StateFlow<Boolean> = themePreferences.dynamicColor
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val selectedPalette: StateFlow<AppThemePalette> = themePreferences.colorScheme.map { schemeIndex ->
        try {
            AppThemePalette.entries[schemeIndex]
        } catch (e: Exception) {
            AppThemePalette.BLUE
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, AppThemePalette.BLUE)

    val isNavBarTransparent: StateFlow<Boolean> = themePreferences.navBarTransparent
        .stateIn(viewModelScope, SharingStarted.Lazily, false)

    val isLiquidGlassEnabled: StateFlow<Boolean> = themePreferences.liquidGlassEnabled
        .stateIn(viewModelScope, SharingStarted.Lazily, true)

    init {
        loadStats()
        loadPreferences()
    }

    private fun loadStats() {
        viewModelScope.launch {
            val total = repository.getLinksCount()
            _uiState.update { it.copy(totalLinks = total) }
        }
    }

    private fun loadPreferences() {
        viewModelScope.launch {
            themePreferences.isDarkMode.collect { isDark ->
                _uiState.update { it.copy(isDarkMode = isDark) }
            }
        }

        viewModelScope.launch {
            themePreferences.autoFetchMetadata.collect { autoFetch ->
                _uiState.update { it.copy(autoFetchMetadata = autoFetch) }
            }
        }
    }

    // --- Theme Setters ---
    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            themePreferences.setThemeMode(if (isDark) 2 else 1)
        }
    }

    fun resetDarkTheme() {
        viewModelScope.launch {
            themePreferences.setThemeMode(0) // System default
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setDynamicColor(enabled)
        }
    }

    fun setSelectedPalette(palette: AppThemePalette) {
        viewModelScope.launch {
            themePreferences.setColorScheme(palette.ordinal)
        }
    }

    fun setNavBarTransparent(transparent: Boolean) {
        viewModelScope.launch {
            themePreferences.setNavBarTransparent(transparent)
        }
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setLiquidGlassEnabled(enabled)
        }
    }

    // --- Legacy / General Setters ---
    fun toggleDarkMode() {
        viewModelScope.launch {
            val newValue = !_uiState.value.isDarkMode
            themePreferences.setDarkMode(newValue)
        }
    }

    fun toggleAutoFetchMetadata() {
        viewModelScope.launch {
            val newValue = !_uiState.value.autoFetchMetadata
            themePreferences.setAutoFetchMetadata(newValue)
        }
    }

    fun exportData(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val outputStream = context.contentResolver.openOutputStream(uri)
                if (outputStream == null) {
                    _toastMessage.emit("Failed to open file for writing")
                    return@launch
                }
                val res = backupUseCase.exportToJson(outputStream)
                res.onSuccess { count ->
                    _toastMessage.emit("Exported $count records successfully")
                }.onFailure { ex ->
                    _toastMessage.emit("Export failed: ${ex.message}")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Export failed: ${e.message}")
            }
        }
    }

    fun previewImport(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    _toastMessage.emit("Failed to open backup file")
                    return@launch
                }
                pendingImportUri = uri
                val preview = backupUseCase.previewJsonImport(inputStream)
                _importPreview.value = preview
                if (!preview.isValid) {
                    _toastMessage.emit(preview.errorMessage ?: "Invalid backup file")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Failed reading backup: ${e.message}")
            }
        }
    }

    fun cancelImportPreview() {
        _importPreview.value = null
        pendingImportUri = null
    }

    fun confirmImport(context: Context, strategy: com.devson.vedlink.data.backup.model.ConflictStrategy) {
        val uri = pendingImportUri ?: return
        viewModelScope.launch {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    _toastMessage.emit("Failed to open backup file for import")
                    return@launch
                }
                val report = backupUseCase.executeJsonImport(inputStream, strategy)
                _importPreview.value = null
                pendingImportUri = null

                if (report.success) {
                    _toastMessage.emit(
                        "Imported: ${report.linksImported} links, ${report.notesImported} notes, ${report.foldersImported} folders (${report.skippedDuplicates} skipped)"
                    )
                    loadStats()
                } else {
                    _toastMessage.emit("Import error: ${report.errorMessage}")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Import failed: ${e.message}")
            }
        }
    }

    fun importBookmarks(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    _toastMessage.emit("Failed to open bookmarks HTML file")
                    return@launch
                }
                val report = backupUseCase.importNetscapeBookmarks(inputStream)
                if (report.success) {
                    _toastMessage.emit("Imported ${report.linksImported} bookmarks across ${report.foldersImported} folders (${report.skippedDuplicates} duplicates skipped)")
                    loadStats()
                } else {
                    _toastMessage.emit("Bookmark import failed: ${report.errorMessage}")
                }
            } catch (e: Exception) {
                _toastMessage.emit("Bookmark import failed: ${e.message}")
            }
        }
    }

    fun exportNotesMarkdown(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val markdown = backupUseCase.exportNotesToMarkdown(emptyList())
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(markdown.toByteArray())
                }
                _toastMessage.emit("Notes exported to Markdown successfully")
            } catch (e: Exception) {
                _toastMessage.emit("Failed exporting notes: ${e.message}")
            }
        }
    }
}