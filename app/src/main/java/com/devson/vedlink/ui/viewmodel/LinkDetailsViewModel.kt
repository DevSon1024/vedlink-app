package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.worker.WorkManagerHelper
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.usecase.DeleteLinkUseCase
import com.devson.vedlink.domain.usecase.GetAllTagsUseCase
import com.devson.vedlink.domain.usecase.GetFoldersUseCase
import com.devson.vedlink.domain.usecase.GetLinkByIdUseCase
import com.devson.vedlink.domain.usecase.ToggleFavoriteUseCase
import com.devson.vedlink.domain.usecase.UpdateLinkUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

enum class SaveState {
    Saved,
    Saving
}

enum class ReaderTheme {
    LIGHT,
    DARK,
    SEPIA
}

enum class ReaderFontSize(val label: String, val sizeSp: Float) {
    SMALL("Small", 14f),
    MEDIUM("Medium", 16f),
    LARGE("Large", 19f),
    EXTRA_LARGE("XL", 23f)
}

data class LinkDetailsUiState(
    val link: Link? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val showQrCodeDialog: Boolean = false,
    val readabilityText: String? = null,
    val readabilityTitle: String? = null,
    val readabilityAuthor: String? = null,
    val readabilityReadingTime: Int = 1,
    val isReadingModeActive: Boolean = false,
    val isExtractingReaderText: Boolean = false,
    val readerError: String? = null,
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val readerFontSize: ReaderFontSize = ReaderFontSize.MEDIUM,
    val isCheckingHealth: Boolean = false,
    val healthCheckResult: com.devson.vedlink.data.network.health.LinkHealthResult? = null,
    val noteTitle: String = "",
    val noteBodyMarkdown: String = "",
    val isPinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val folderId: Int? = null,
    val saveState: SaveState = SaveState.Saved,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

private data class HistorySnapshot(val title: String, val body: String)

@OptIn(FlowPreview::class)
@HiltViewModel
class LinkDetailsViewModel @Inject constructor(
    private val getLinkByIdUseCase: GetLinkByIdUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val deleteLinkUseCase: DeleteLinkUseCase,
    private val updateLinkUseCase: UpdateLinkUseCase,
    private val getAllTagsUseCase: GetAllTagsUseCase,
    private val workManagerHelper: WorkManagerHelper,
    private val createNoteUseCase: com.devson.vedlink.domain.usecase.CreateNoteUseCase,
    private val reminderScheduler: com.devson.vedlink.data.reminder.ReminderScheduler,
    private val articleExtractor: com.devson.vedlink.data.network.reader.ArticleExtractor,
    private val checkLinkHealthUseCase: com.devson.vedlink.domain.usecase.CheckLinkHealthUseCase,
    private val linkRepository: com.devson.vedlink.domain.repository.LinkRepository,
    getFoldersUseCase: GetFoldersUseCase
) : ViewModel() {

    val folders: StateFlow<List<Folder>> = getFoldersUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<String>> = getAllTagsUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(LinkDetailsUiState())
    val uiState: StateFlow<LinkDetailsUiState> = _uiState.asStateFlow()

    private val undoStack = mutableListOf<HistorySnapshot>()
    private val redoStack = mutableListOf<HistorySnapshot>()
    private var lastSnapshotTime = 0L

    fun loadLink(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            getLinkByIdUseCase(id)
                .onSuccess { link ->
                    val initialTitle = link.noteTitle ?: ""
                    val initialBody = link.noteBodyMarkdown ?: link.notes ?: ""
                    val initialSnapshot = HistorySnapshot(initialTitle, initialBody)

                    undoStack.clear()
                    redoStack.clear()
                    undoStack.add(initialSnapshot)
                    lastSnapshotTime = System.currentTimeMillis()

                    _uiState.update {
                        it.copy(
                            link = link,
                            isLoading = false,
                            error = null,
                            noteTitle = initialTitle,
                            noteBodyMarkdown = initialBody,
                            isPinned = link.isPinned,
                            tags = link.tags,
                            folderId = link.folderId,
                            saveState = SaveState.Saved,
                            canUndo = false,
                            canRedo = false
                        )
                    }
                }
                .onFailure { exception ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = exception.message
                        )
                    }
                }
        }
    }

    fun onNoteTitleChanged(newTitle: String) {
        val oldTitle = _uiState.value.noteTitle
        val currentBody = _uiState.value.noteBodyMarkdown
        if (newTitle == oldTitle) return

        val now = System.currentTimeMillis()
        val isWordBreak = newTitle.endsWith(" ") || (oldTitle.isNotEmpty() && newTitle.isEmpty())
        val isSignificantDelete = (oldTitle.length - newTitle.length) > 1
        val shouldCapture = (now - lastSnapshotTime > 500L) || isWordBreak || isSignificantDelete

        if (shouldCapture) {
            if (undoStack.isEmpty() || undoStack.last().title != oldTitle || undoStack.last().body != currentBody) {
                undoStack.add(HistorySnapshot(oldTitle, currentBody))
                if (undoStack.size > 50) undoStack.removeAt(0)
            }
            redoStack.clear()
            lastSnapshotTime = now
        }

        _uiState.update {
            it.copy(
                noteTitle = newTitle,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun onNoteBodyChanged(newBody: String) {
        val currentTitle = _uiState.value.noteTitle
        val oldBody = _uiState.value.noteBodyMarkdown
        if (newBody == oldBody) return

        val now = System.currentTimeMillis()
        val isWordBreak = newBody.endsWith(" ") || newBody.endsWith("\n") || (oldBody.isNotEmpty() && newBody.isEmpty())
        val isSignificantDelete = (oldBody.length - newBody.length) > 1
        val shouldCapture = (now - lastSnapshotTime > 500L) || isWordBreak || isSignificantDelete

        if (shouldCapture) {
            if (undoStack.isEmpty() || undoStack.last().title != currentTitle || undoStack.last().body != oldBody) {
                undoStack.add(HistorySnapshot(currentTitle, oldBody))
                if (undoStack.size > 50) undoStack.removeAt(0)
            }
            redoStack.clear()
            lastSnapshotTime = now
        }

        _uiState.update {
            it.copy(
                noteBodyMarkdown = newBody,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun appendToNoteBody(textToAppend: String) {
        val currentTitle = _uiState.value.noteTitle
        val currentBody = _uiState.value.noteBodyMarkdown

        if (undoStack.isEmpty() || undoStack.last().title != currentTitle || undoStack.last().body != currentBody) {
            undoStack.add(HistorySnapshot(currentTitle, currentBody))
            if (undoStack.size > 50) undoStack.removeAt(0)
        }
        redoStack.clear()
        lastSnapshotTime = System.currentTimeMillis()

        val newBody = if (currentBody.isBlank()) {
            textToAppend
        } else if (currentBody.endsWith("\n\n") || currentBody.endsWith("\n")) {
            currentBody + textToAppend
        } else {
            currentBody + "\n" + textToAppend
        }

        _uiState.update {
            it.copy(
                noteBodyMarkdown = newBody,
                canUndo = true,
                canRedo = false
            )
        }
    }

    fun undo() {
        val currentTitle = _uiState.value.noteTitle
        val currentBody = _uiState.value.noteBodyMarkdown

        if (undoStack.isEmpty()) return

        val lastItem = undoStack.last()
        if (lastItem.title != currentTitle || lastItem.body != currentBody) {
            redoStack.add(HistorySnapshot(currentTitle, currentBody))
            _uiState.update {
                it.copy(
                    noteTitle = lastItem.title,
                    noteBodyMarkdown = lastItem.body,
                    canUndo = undoStack.size > 1,
                    canRedo = true
                )
            }
            return
        }

        if (undoStack.size > 1) {
            val popping = undoStack.removeAt(undoStack.lastIndex)
            redoStack.add(popping)
            val target = undoStack.last()
            _uiState.update {
                it.copy(
                    noteTitle = target.title,
                    noteBodyMarkdown = target.body,
                    canUndo = undoStack.size > 1,
                    canRedo = true
                )
            }
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return

        val currentTitle = _uiState.value.noteTitle
        val currentBody = _uiState.value.noteBodyMarkdown

        val target = redoStack.removeAt(redoStack.lastIndex)
        if (undoStack.isEmpty() || undoStack.last().title != currentTitle || undoStack.last().body != currentBody) {
            undoStack.add(HistorySnapshot(currentTitle, currentBody))
        }
        undoStack.add(target)

        _uiState.update {
            it.copy(
                noteTitle = target.title,
                noteBodyMarkdown = target.body,
                canUndo = true,
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun flushPendingSave() {
        val currentLink = _uiState.value.link ?: return
        val title = _uiState.value.noteTitle
        val body = _uiState.value.noteBodyMarkdown
        if (title != (currentLink.noteTitle ?: "") || body != (currentLink.noteBodyMarkdown ?: currentLink.notes ?: "")) {
            GlobalScope.launch(Dispatchers.IO + NonCancellable) {
                try {
                    updateLinkUseCase.updateNote(
                        linkId = currentLink.id,
                        noteTitle = title,
                        noteBodyMarkdown = body
                    )
                } catch (_: Exception) {}
            }
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCleared() {
        super.onCleared()
        flushPendingSave()
    }

    fun togglePin() {
        val currentLink = _uiState.value.link ?: return
        val newPinned = !_uiState.value.isPinned
        _uiState.update { it.copy(isPinned = newPinned) }
        viewModelScope.launch {
            updateLinkUseCase.togglePin(currentLink.id.toLong(), newPinned)
            _uiState.update { it.copy(link = currentLink.copy(isPinned = newPinned)) }
        }
    }

    fun refreshMetadata() {
        val currentLink = _uiState.value.link ?: return
        workManagerHelper.enqueueMetadataFetch(
            url = currentLink.url,
            linkId = currentLink.id,
            isForcedRefresh = true
        )
    }

    fun toggleFavorite() {
        val currentLink = _uiState.value.link ?: return
        viewModelScope.launch {
            toggleFavoriteUseCase(currentLink.id, currentLink.isFavorite)
            _uiState.update {
                it.copy(
                    link = currentLink.copy(isFavorite = !currentLink.isFavorite)
                )
            }
        }
    }

    fun deleteLink() {
        val currentLink = _uiState.value.link ?: return
        viewModelScope.launch {
            deleteLinkUseCase(currentLink)
        }
    }

    fun setAccentColor(colorHex: Int?) {
        val currentLink = _uiState.value.link ?: return
        val updated = currentLink.copy(
            accentColorHex = colorHex,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun toggleArchive() {
        val currentLink = _uiState.value.link ?: return
        val newArchived = !currentLink.isArchived
        val updated = currentLink.copy(
            isArchived = newArchived,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun updateNotes(notes: String) {
        onNoteBodyChanged(notes)
    }

    fun assignFolder(folderId: Int?) {
        val currentLink = _uiState.value.link ?: return
        _uiState.update { it.copy(folderId = folderId) }
        val updated = currentLink.copy(
            folderId = folderId,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun addTag(tag: String) {
        val currentLink = _uiState.value.link ?: return
        val cleanTag = tag.trim().lowercase().removePrefix("#")
        if (cleanTag.isBlank() || _uiState.value.tags.contains(cleanTag)) return
        val updatedTags = _uiState.value.tags + cleanTag
        _uiState.update { it.copy(tags = updatedTags) }
        val updated = currentLink.copy(
            tags = updatedTags,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun removeTag(tag: String) {
        val currentLink = _uiState.value.link ?: return
        val updatedTags = _uiState.value.tags - tag
        _uiState.update { it.copy(tags = updatedTags) }
        val updated = currentLink.copy(
            tags = updatedTags,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun updateUrl(newUrl: String) {
        val currentLink = _uiState.value.link ?: return
        val trimmedUrl = newUrl.trim()
        val domain = try {
            val uri = java.net.URI(trimmedUrl)
            uri.host?.removePrefix("www.") ?: currentLink.domain
        } catch (e: Exception) {
            currentLink.domain
        }
        val updated = currentLink.copy(
            url = trimmedUrl,
            canonicalUrl = trimmedUrl,
            domain = domain,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun updateTitleAndDescription(newTitle: String, newDescription: String?) {
        val currentLink = _uiState.value.link ?: return
        val updated = currentLink.copy(
            title = newTitle.trim().ifBlank { currentLink.title },
            description = newDescription?.trim()?.ifBlank { null },
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            updateLinkUseCase(updated)
            _uiState.update { it.copy(link = updated) }
        }
    }

    fun showQrCodeDialog(show: Boolean) {
        _uiState.update { it.copy(showQrCodeDialog = show) }
    }

    fun extractReadabilityText(url: String) {
        val link = _uiState.value.link
        _uiState.update {
            it.copy(
                isReadingModeActive = true,
                readerError = null
            )
        }

        // 1. If article is already cached offline, use it immediately!
        if (link != null && !link.cachedArticleContent.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    isExtractingReaderText = false,
                    readabilityText = link.cachedArticleContent,
                    readabilityTitle = link.title,
                    readabilityAuthor = link.cachedArticleAuthor,
                    readabilityReadingTime = link.readingTimeMinutes ?: 1
                )
            }
            return
        }

        // 2. Fetch and extract cleanly using ArticleExtractor
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingReaderText = true) }
            val extracted = articleExtractor.extractFromUrl(url)
            if (extracted.isSuccessful && !extracted.contentText.isNullOrBlank()) {
                if (link != null) {
                    linkRepository.updateCachedArticle(
                        linkId = link.id,
                        content = extracted.contentText,
                        author = extracted.author,
                        readingTime = extracted.readingTimeMinutes
                    )
                }
                _uiState.update {
                    it.copy(
                        isExtractingReaderText = false,
                        readabilityText = extracted.contentText,
                        readabilityTitle = extracted.title ?: link?.title,
                        readabilityAuthor = extracted.author ?: link?.cachedArticleAuthor,
                        readabilityReadingTime = extracted.readingTimeMinutes,
                        link = link?.copy(
                            cachedArticleContent = extracted.contentText,
                            cachedArticleAuthor = extracted.author,
                            readingTimeMinutes = extracted.readingTimeMinutes
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isExtractingReaderText = false,
                        readerError = extracted.errorMessage ?: "Could not extract readable article content."
                    )
                }
            }
        }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        _uiState.update { it.copy(readerTheme = theme) }
    }

    fun setReaderFontSize(size: ReaderFontSize) {
        _uiState.update { it.copy(readerFontSize = size) }
    }

    fun checkLinkHealth() {
        val link = _uiState.value.link ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingHealth = true) }
            val result = checkLinkHealthUseCase(link.id, link.url)
            result.onSuccess { healthResult ->
                _uiState.update {
                    it.copy(
                        isCheckingHealth = false,
                        healthCheckResult = healthResult,
                        link = link.copy(
                            lastHealthCheckAt = healthResult.checkedAt,
                            healthStatus = healthResult.status,
                            healthStatusCode = healthResult.statusCode
                        )
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        isCheckingHealth = false,
                        healthCheckResult = com.devson.vedlink.data.network.health.LinkHealthResult(
                            status = "BROKEN",
                            statusCode = null,
                            redirectUrl = null,
                            checkedAt = System.currentTimeMillis(),
                            errorMessage = ex.message
                        )
                    )
                }
            }
        }
    }

    fun exitReadingMode() {
        _uiState.update {
            it.copy(
                isReadingModeActive = false,
                readabilityText = null,
                readerError = null
            )
        }
    }

    fun createStandaloneNote() {
        val link = _uiState.value.link ?: return
        viewModelScope.launch {
            createNoteUseCase(
                title = _uiState.value.noteTitle.ifBlank { link.title ?: link.domain ?: "Note" },
                content = _uiState.value.noteBodyMarkdown.ifBlank { "${link.url}\n\n${link.description ?: ""}" },
                colorHex = link.accentColorHex,
                isPinned = link.isPinned
            )
        }
    }

    fun scheduleReminder(timeMillis: Long) {
        val link = _uiState.value.link ?: return
        reminderScheduler.scheduleReminder(
            itemId = link.id.toLong(),
            itemType = "link",
            title = link.title ?: link.domain ?: "VedLink Reminder",
            message = link.description ?: link.url,
            timeMillis = timeMillis
        )
    }
}