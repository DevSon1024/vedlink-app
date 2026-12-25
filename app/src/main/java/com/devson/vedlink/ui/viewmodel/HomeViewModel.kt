package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.data.network.scraper.MetadataPipeline
import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.LibraryItem
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.ScrapedMetadata
import com.devson.vedlink.domain.repository.NoteRepository
import com.devson.vedlink.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getAllLinksUseCase: GetAllLinksUseCase,
    private val saveLinkUseCase: SaveLinkUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val deleteLinkUseCase: DeleteLinkUseCase,
    private val noteRepository: NoteRepository,
    private val createNoteUseCase: CreateNoteUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val themePreferences: ThemePreferences,
    private val metadataPipeline: MetadataPipeline
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(isLoading = true))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<HomeUiEvent>()
    val uiEvent: SharedFlow<HomeUiEvent> = _uiEvent.asSharedFlow()

    private val urlInputFlow = MutableStateFlow("")

    init {
        loadHomeData()
        loadSectionPreferences()

        viewModelScope.launch {
            urlInputFlow
                .debounce(500)
                .distinctUntilChanged()
                .collect { url ->
                    if (isValidUrl(url)) {
                        _uiState.update { it.copy(isPreviewLoading = true) }
                        try {
                            val metadata = metadataPipeline.resolveMetadata(url)
                            _uiState.update { it.copy(previewMetadata = metadata, isPreviewLoading = false) }
                        } catch (e: Exception) {
                            _uiState.update { it.copy(previewMetadata = null, isPreviewLoading = false) }
                        }
                    } else {
                        _uiState.update { it.copy(previewMetadata = null, isPreviewLoading = false) }
                    }
                }
        }
    }

    private fun isValidUrl(url: String): Boolean {
        return url.startsWith("http://") || url.startsWith("https://")
    }

    fun onAddLinkUrlChanged(url: String) {
        urlInputFlow.value = url
    }

    fun clearPreviewState() {
        urlInputFlow.value = ""
        _uiState.update { it.copy(previewMetadata = null, isPreviewLoading = false) }
    }

    private fun loadHomeData() {
        viewModelScope.launch {
            combine(
                getAllLinksUseCase(),
                noteRepository.getAllNotes(),
                getLibraryItemsUseCase()
            ) { links, notes, libraryItems ->
                val recentLinks = links.sortedByDescending { it.createdAt }.take(6)
                val recentNotes = notes.sortedByDescending { it.updatedAt }.take(6)
                val pinnedItems = libraryItems.filter { it.itemPinned }
                val totalLinks = links.size
                val totalNotes = notes.size
                val totalFavorites = links.count { it.isFavorite }

                HomeDataBundle(
                    recentLinks = recentLinks,
                    recentNotes = recentNotes,
                    pinnedItems = pinnedItems,
                    allLibraryItems = libraryItems,
                    totalLinks = totalLinks,
                    totalNotes = totalNotes,
                    totalFavorites = totalFavorites
                )
            }.catch { e ->
                _uiState.update { it.copy(isLoading = false) }
                _uiEvent.emit(HomeUiEvent.ShowError(e.message ?: "Failed to load dashboard data"))
            }.collect { bundle ->
                _uiState.update { current ->
                    val filtered = if (current.searchQuery.isNotBlank()) {
                        bundle.allLibraryItems.filter { item ->
                            when (item) {
                                is LibraryItem.LinkItem -> {
                                    (item.link.title?.contains(current.searchQuery, ignoreCase = true) == true) ||
                                            item.link.url.contains(current.searchQuery, ignoreCase = true) ||
                                            item.link.tags.any { it.contains(current.searchQuery, ignoreCase = true) }
                                }
                                is LibraryItem.NoteItem -> {
                                    item.note.title.contains(current.searchQuery, ignoreCase = true) ||
                                            item.note.content.contains(current.searchQuery, ignoreCase = true) ||
                                            item.tags.any { it.name.contains(current.searchQuery, ignoreCase = true) }
                                }
                            }
                        }
                    } else {
                        emptyList()
                    }

                    current.copy(
                        recentLinks = bundle.recentLinks,
                        recentNotes = bundle.recentNotes,
                        pinnedItems = bundle.pinnedItems,
                        allLibraryItems = bundle.allLibraryItems,
                        searchResults = filtered,
                        totalLinks = bundle.totalLinks,
                        totalNotes = bundle.totalNotes,
                        totalFavorites = bundle.totalFavorites,
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun loadSectionPreferences() {
        viewModelScope.launch {
            themePreferences.homeShowStats.collect { v ->
                _uiState.update { it.copy(showStats = v) }
            }
        }
        viewModelScope.launch {
            themePreferences.homeShowQuickActions.collect { v ->
                _uiState.update { it.copy(showQuickActions = v) }
            }
        }
        viewModelScope.launch {
            themePreferences.homeShowRecentLinks.collect { v ->
                _uiState.update { it.copy(showRecentLinks = v) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { state ->
            val filtered = if (query.isNotBlank()) {
                state.allLibraryItems.filter { item ->
                    when (item) {
                        is LibraryItem.LinkItem -> {
                            (item.link.title?.contains(query, ignoreCase = true) == true) ||
                                    item.link.url.contains(query, ignoreCase = true) ||
                                    item.link.tags.any { it.contains(query, ignoreCase = true) }
                        }
                        is LibraryItem.NoteItem -> {
                            item.note.title.contains(query, ignoreCase = true) ||
                                    item.note.content.contains(query, ignoreCase = true) ||
                                    item.tags.any { it.name.contains(query, ignoreCase = true) }
                        }
                    }
                }
            } else {
                emptyList()
            }
            state.copy(searchQuery = query, searchResults = filtered)
        }
    }

    fun saveLink(url: String, metadata: ScrapedMetadata? = null) {
        viewModelScope.launch {
            saveLinkUseCase(
                url = url,
                title = metadata?.title,
                description = metadata?.description,
                imageUrl = metadata?.imageUrl
            )
                .onSuccess {
                    _uiEvent.emit(HomeUiEvent.ShowSuccess("Link saved successfully"))
                }
                .onFailure { exception ->
                    _uiEvent.emit(HomeUiEvent.ShowError(exception.message ?: "Failed to save link"))
                }
        }
    }

    fun createNote(
        title: String,
        content: String,
        isPinned: Boolean = false,
        colorHex: Int? = null,
        checklists: List<ChecklistItem> = emptyList()
    ) {
        viewModelScope.launch {
            val checklistTexts = checklists.map { it.text }
            createNoteUseCase(
                title = title,
                content = content,
                isPinned = isPinned,
                colorHex = colorHex,
                checklistItems = checklistTexts
            ).onSuccess {
                _uiEvent.emit(HomeUiEvent.ShowSuccess("Note created"))
            }.onFailure { e ->
                _uiEvent.emit(HomeUiEvent.ShowError(e.message ?: "Failed to create note"))
            }
        }
    }

    fun toggleFavorite(id: Int, currentFavorite: Boolean) {
        viewModelScope.launch {
            try {
                toggleFavoriteUseCase(id, currentFavorite)
            } catch (e: Exception) {
                _uiEvent.emit(HomeUiEvent.ShowError(e.message ?: "Failed to update favorite"))
            }
        }
    }

    fun deleteLink(link: Link) {
        viewModelScope.launch {
            try {
                deleteLinkUseCase(link)
                _uiEvent.emit(HomeUiEvent.ShowSuccess("Link deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(HomeUiEvent.ShowError(e.message ?: "Failed to delete link"))
            }
        }
    }
}

private data class HomeDataBundle(
    val recentLinks: List<Link>,
    val recentNotes: List<Note>,
    val pinnedItems: List<LibraryItem>,
    val allLibraryItems: List<LibraryItem>,
    val totalLinks: Int,
    val totalNotes: Int,
    val totalFavorites: Int
)

data class HomeUiState(
    val recentLinks: List<Link> = emptyList(),
    val recentNotes: List<Note> = emptyList(),
    val pinnedItems: List<LibraryItem> = emptyList(),
    val allLibraryItems: List<LibraryItem> = emptyList(),
    val searchResults: List<LibraryItem> = emptyList(),
    val searchQuery: String = "",
    val totalLinks: Int = 0,
    val totalNotes: Int = 0,
    val totalFavorites: Int = 0,
    val isLoading: Boolean = false,
    val showStats: Boolean = true,
    val showQuickActions: Boolean = true,
    val showRecentLinks: Boolean = true,
    val previewMetadata: ScrapedMetadata? = null,
    val isPreviewLoading: Boolean = false
)

sealed class HomeUiEvent {
    data class ShowError(val message: String) : HomeUiEvent()
    data class ShowSuccess(val message: String) : HomeUiEvent()
}
