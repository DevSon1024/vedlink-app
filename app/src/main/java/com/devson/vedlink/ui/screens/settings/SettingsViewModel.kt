package com.devson.vedlink.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.devson.vedlink.data.ai.AiFeatureState
import com.devson.vedlink.data.ai.OnDeviceSummarizer
import com.devson.vedlink.data.ai.SemanticSearchEngine
import com.devson.vedlink.data.backup.BackupManager
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.preferences.ThemeMode
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.worker.WorkManagerHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val liquidGlassNavBar: Boolean = true,
    val useCustomTabs: Boolean = true,
    val smartFeaturesEnabled: Boolean = false,
    val aiFeatureState: AiFeatureState = AiFeatureState.Checking,
    val semanticSearchEnabled: Boolean = false,
    val semanticFeatureState: AiFeatureState = AiFeatureState.Checking,
    val semanticIndexedCount: Int = 0,
    val missingMetadataCount: Int = 0,
    val cacheSizeBytes: Long = 0L,
    val isBusy: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val backupManager: BackupManager,
    private val linkRepository: LinkRepository,
    private val onDeviceSummarizer: OnDeviceSummarizer,
    private val semanticSearchEngine: SemanticSearchEngine,
    private val workManagerHelper: WorkManagerHelper
) : ViewModel() {

    private val cacheSizeBytes = MutableStateFlow(0L)
    private val isBusy = MutableStateFlow(false)
    private val aiFeatureState = MutableStateFlow<AiFeatureState>(AiFeatureState.Checking)
    private val semanticFeatureState = MutableStateFlow<AiFeatureState>(AiFeatureState.Checking)
    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private val aiUiFlow = combine(
        appPreferences.smartFeaturesEnabled,
        aiFeatureState,
        appPreferences.semanticSearchEnabled,
        semanticFeatureState,
        appPreferences.semanticIndexedCount
    ) { smartEnabled, aiState, semanticEnabled, semanticState, indexedCount ->
        AiSettingsSlice(smartEnabled, aiState, semanticEnabled, semanticState, indexedCount)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        appPreferences.themeMode,
        appPreferences.dynamicColor,
        appPreferences.liquidGlassNavBar,
        appPreferences.useCustomTabs,
        aiUiFlow,
        linkRepository.getMissingMetadataCount(),
        cacheSizeBytes,
        isBusy
    ) { values ->
        val aiSlice = values[4] as AiSettingsSlice
        SettingsUiState(
            themeMode = values[0] as ThemeMode,
            dynamicColor = values[1] as Boolean,
            liquidGlassNavBar = values[2] as Boolean,
            useCustomTabs = values[3] as Boolean,
            smartFeaturesEnabled = aiSlice.smartEnabled,
            aiFeatureState = aiSlice.aiState,
            semanticSearchEnabled = aiSlice.semanticEnabled,
            semanticFeatureState = aiSlice.semanticState,
            semanticIndexedCount = aiSlice.indexedCount,
            missingMetadataCount = values[5] as Int,
            cacheSizeBytes = values[6] as Long,
            isBusy = values[7] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    init {
        refreshCacheSize()
        refreshAiFeatureStatus()
    }

    fun refreshAiFeatureStatus() = viewModelScope.launch {
        aiFeatureState.value = AiFeatureState.Checking
        aiFeatureState.value = onDeviceSummarizer.checkStatus()
        semanticFeatureState.value = AiFeatureState.Checking
        semanticFeatureState.value = semanticSearchEngine.checkAvailability()
    }

    fun setSmartFeaturesEnabled(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setSmartFeaturesEnabled(enabled)
        if (enabled) {
            aiFeatureState.value = onDeviceSummarizer.checkStatus()
        }
    }

    fun setSemanticSearchEnabled(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setSemanticSearchEnabled(enabled)
        if (enabled) {
            semanticFeatureState.value = semanticSearchEngine.checkAvailability()
            workManagerHelper.enqueueSemanticIndex(rebuild = false)
        }
    }

    fun rebuildSemanticIndex() = viewModelScope.launch {
        workManagerHelper.enqueueSemanticIndex(rebuild = true)
        _events.emit("Rebuilding semantic search index in background")
    }

    fun downloadAiModel() = viewModelScope.launch {
        onDeviceSummarizer.downloadModel().collect { state ->
            aiFeatureState.value = state
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        appPreferences.setThemeMode(mode)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setDynamicColor(enabled)
    }

    fun setLiquidGlassNavBar(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setLiquidGlassNavBar(enabled)
    }

    fun setUseCustomTabs(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setUseCustomTabs(enabled)
    }

    fun fetchMissingPreviews() = runBackupTask("Refreshed missing previews") {
        linkRepository.refreshAllMissingMetadata()
    }

    fun refreshCacheSize() = viewModelScope.launch {
        val bytes = withContext(Dispatchers.IO) {
            directorySize(File(context.cacheDir, "image_cache"))
        }
        cacheSizeBytes.value = bytes
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearPreviewCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        refreshCacheSize()
        _events.emit("Image cache cleared")
    }

    fun exportJson(uri: Uri) = runBackupTask("Exported JSON backup") {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            backupManager.exportJson(stream).getOrThrow()
        } ?: error("Cannot open output file")
    }

    fun importJson(uri: Uri) = runBackupTask("Imported JSON backup") {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            backupManager.importJson(stream).getOrThrow()
        } ?: error("Cannot open input file")
    }

    fun exportHtml(uri: Uri) = runBackupTask("Exported HTML bookmarks") {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            backupManager.exportHtmlBookmarks(stream).getOrThrow()
        } ?: error("Cannot open output file")
    }

    fun importHtml(uri: Uri) = runBackupTask("Imported HTML bookmarks") {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            backupManager.importHtmlBookmarks(stream).getOrThrow()
        } ?: error("Cannot open input file")
    }

    private fun runBackupTask(label: String, block: suspend () -> Int) = viewModelScope.launch {
        isBusy.value = true
        try {
            val count = block()
            _events.emit("$label ($count items)")
        } catch (e: Exception) {
            _events.emit("Failed: ${e.message ?: "Unknown error"}")
        } finally {
            isBusy.value = false
        }
    }

    private data class AiSettingsSlice(
        val smartEnabled: Boolean,
        val aiState: AiFeatureState,
        val semanticEnabled: Boolean,
        val semanticState: AiFeatureState,
        val indexedCount: Int
    )

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
