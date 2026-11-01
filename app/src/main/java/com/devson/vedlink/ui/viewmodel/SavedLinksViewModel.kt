package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.data.worker.WorkManagerHelper
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.ScrapedMetadata
import com.devson.vedlink.domain.usecase.*
import com.devson.vedlink.ui.presentation.components.LinkViewSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SavedLinksViewModel @Inject constructor(
    private val getAllLinksUseCase: GetAllLinksUseCase,
    private val saveLinkUseCase: SaveLinkUseCase,
    private val deleteLinkUseCase: DeleteLinkUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val searchLinksUseCase: SearchLinksUseCase,
    private val updateLinkUseCase: UpdateLinkUseCase,
    private val getAllTagsUseCase: GetAllTagsUseCase,
    private val workManagerHelper: WorkManagerHelper,
    private val themePreferences: ThemePreferences,
    getFoldersUseCase: com.devson.vedlink.domain.usecase.GetFoldersUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SavedLinksUiState())
    val uiState: StateFlow<SavedLinksUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SavedLinksUiEvent>()
    val uiEvent: SharedFlow<SavedLinksUiEvent> = _uiEvent.asSharedFlow()

    val allTags: StateFlow<List<String>> = getAllTagsUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<Folder>> = getFoldersUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(FlowPreview::class)
    private val rawSearchQuery = MutableStateFlow("")

    private val _rawLinks = MutableStateFlow<List<Link>>(emptyList())
    private val _filterFavorite = MutableStateFlow(false)
    private val _filterPinned = MutableStateFlow(false)
    private val _filterArchived = MutableStateFlow(false)
    private val _filterUnread = MutableStateFlow(false)
    private val _selectedDomain = MutableStateFlow<String?>(null)
    private val _selectedTag = MutableStateFlow<String?>(null)

    init {
        loadPreferences()
        loadLinks()
        setupSearchDebouncing()
        observeSortedLinks()
    }

    private fun observeSortedLinks() {
        viewModelScope.launch {
            combine(
                _rawLinks,
                themePreferences.sortOrder,
                _filterFavorite,
                _filterPinned,
                _filterArchived,
                _filterUnread,
                _selectedDomain,
                _selectedTag
            ) { args: Array<Any?> ->
                @Suppress("UNCHECKED_CAST")
                val raw = args[0] as List<Link>
                val order = args[1] as String
                val fav = args[2] as Boolean
                val pin = args[3] as Boolean
                val arch = args[4] as Boolean
                val unread = args[5] as Boolean
                val domain = args[6] as String?
                val tag = args[7] as String?

                val availableDomains = raw.mapNotNull { it.domain }.filter { it.isNotBlank() }.distinct().sorted()

                var filtered = raw
                if (fav) filtered = filtered.filter { it.isFavorite }
                if (pin) filtered = filtered.filter { it.isPinned }
                if (arch) filtered = filtered.filter { it.isArchived }
                if (unread) filtered = filtered.filter { it.isUnread }
                if (domain != null) filtered = filtered.filter { it.domain.equals(domain, ignoreCase = true) }
                if (tag != null) filtered = filtered.filter { it.tags.any { t -> t.equals(tag, ignoreCase = true) } }

                val sorted = if (order == "ASC") filtered.sortedBy { it.createdAt }
                else filtered.sortedByDescending { it.createdAt }

                Pair(sorted, availableDomains)
            }.collect { (sorted, domains) ->
                _uiState.update {
                    it.copy(
                        links = sorted,
                        availableDomains = domains,
                        filterFavorite = _filterFavorite.value,
                        filterPinned = _filterPinned.value,
                        filterArchived = _filterArchived.value,
                        filterUnread = _filterUnread.value,
                        selectedDomain = _selectedDomain.value,
                        selectedTag = _selectedTag.value
                    )
                }
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun setupSearchDebouncing() {
        viewModelScope.launch {
            rawSearchQuery
                .debounce(300)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.isNotEmpty()) {
                        searchLinks(query)
                    } else if (_uiState.value.isSearchActive) {
                        loadLinks()
                    }
                }
        }
    }

    private fun loadPreferences() {
        viewModelScope.launch {
            val initialLayoutMode = themePreferences.linkLayoutMode.first()
            val initialGridColumns = themePreferences.linkGridColumns.first()
            val initialSort = themePreferences.sortOrder.first()
            val initialShowFavicon = themePreferences.linkShowFavicon.first()
            val initialShowUrl = themePreferences.linkShowUrl.first()
            val initialShowTags = themePreferences.linkShowTags.first()
            val initialShowDateSaved = themePreferences.linkShowDateSaved.first()

            _uiState.update {
                it.copy(
                    layoutMode = initialLayoutMode,
                    gridColumns = initialGridColumns,
                    gridCellsCount = if (initialLayoutMode.equals("list", ignoreCase = true)) 1 else initialGridColumns,
                    sortOrder = initialSort,
                    viewSettings = LinkViewSettings(
                        showFavicon = initialShowFavicon,
                        showUrl = initialShowUrl,
                        showTags = initialShowTags,
                        showDateSaved = initialShowDateSaved
                    ),
                    isPrefsLoaded = true
                )
            }

            launch {
                combine(
                    themePreferences.linkLayoutMode,
                    themePreferences.linkGridColumns
                ) { mode, cols ->
                    Pair(mode, cols)
                }.collect { (mode, cols) ->
                    _uiState.update {
                        it.copy(
                            layoutMode = mode,
                            gridColumns = cols,
                            gridCellsCount = if (mode.equals("list", ignoreCase = true)) 1 else cols
                        )
                    }
                }
            }

            launch {
                themePreferences.sortOrder.collect { order ->
                    _uiState.update { it.copy(sortOrder = order) }
                }
            }

            launch {
                combine(
                    themePreferences.linkShowFavicon,
                    themePreferences.linkShowUrl,
                    themePreferences.linkShowTags,
                    themePreferences.linkShowDateSaved
                ) { favicon, url, tags, date ->
                    LinkViewSettings(
                        showFavicon = favicon,
                        showUrl = url,
                        showTags = tags,
                        showDateSaved = date
                    )
                }.collect { settings ->
                    _uiState.update { it.copy(viewSettings = settings) }
                }
            }
        }
    }

    private fun loadLinks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            getAllLinksUseCase()
                .catch { exception ->
                    _uiState.update { it.copy(isLoading = false) }
                    _uiEvent.emit(SavedLinksUiEvent.ShowError(exception.message ?: "Unknown error"))
                }
                .collect { links ->
                    _rawLinks.value = links
                    _uiState.update { it.copy(isLoading = false) }
                }
        }
    }

    fun toggleFilterFavorite() {
        _filterFavorite.value = !_filterFavorite.value
    }

    fun toggleFilterPinned() {
        _filterPinned.value = !_filterPinned.value
    }

    fun toggleFilterArchived() {
        _filterArchived.value = !_filterArchived.value
    }

    fun toggleFilterUnread() {
        _filterUnread.value = !_filterUnread.value
    }

    fun selectDomain(domain: String?) {
        _selectedDomain.value = if (_selectedDomain.value == domain) null else domain
    }

    fun selectTag(tag: String?) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun clearAllFilters() {
        _filterFavorite.value = false
        _filterPinned.value = false
        _filterArchived.value = false
        _filterUnread.value = false
        _selectedDomain.value = null
        _selectedTag.value = null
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
                    _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Link saved successfully"))
                }
                .onFailure { exception ->
                    _uiEvent.emit(SavedLinksUiEvent.ShowError(exception.message ?: "Failed to save link"))
                }
        }
    }

    fun deleteLink(link: Link) {
        viewModelScope.launch {
            try {
                deleteLinkUseCase(link)
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Link deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to delete link"))
            }
        }
    }

    fun deleteLinks(linkIds: List<Int>) {
        viewModelScope.launch {
            try {
                val linksToDelete = _uiState.value.links.filter { it.id in linkIds }
                linksToDelete.forEach { link -> deleteLinkUseCase(link) }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("${linkIds.size} link(s) deleted"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to delete links"))
            }
        }
    }

    fun toggleFavorite(id: Int, isFavorite: Boolean) {
        viewModelScope.launch {
            try {
                toggleFavoriteUseCase(id, isFavorite)
                val message = if (!isFavorite) "Added to favorites" else "Removed from favorites"
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess(message))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to update favorite"))
            }
        }
    }

    fun toggleFavoriteMultiple(linkIds: List<Int>) {
        viewModelScope.launch {
            try {
                val selectedLinksData = _uiState.value.links.filter { it.id in linkIds }
                val shouldBeFavorite = selectedLinksData.any { !it.isFavorite }
                linkIds.forEach { linkId ->
                    toggleFavoriteUseCase(linkId, !shouldBeFavorite)
                }
                val message = if (shouldBeFavorite) {
                    "${linkIds.size} link(s) added to favorites"
                } else {
                    "${linkIds.size} link(s) removed from favorites"
                }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess(message))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to update favorites"))
            }
        }
    }

    fun togglePinMultiple(linkIds: List<Int>) {
        viewModelScope.launch {
            try {
                val selectedLinksData = _uiState.value.links.filter { it.id in linkIds }
                val shouldPin = selectedLinksData.any { !it.isPinned }
                selectedLinksData.forEach { link ->
                    updateLinkUseCase(link.copy(isPinned = shouldPin, updatedAt = System.currentTimeMillis()))
                }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess(if (shouldPin) "Pinned selected links" else "Unpinned selected links"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to update pin status"))
            }
        }
    }

    fun toggleArchiveMultiple(linkIds: List<Int>) {
        viewModelScope.launch {
            try {
                val selectedLinksData = _uiState.value.links.filter { it.id in linkIds }
                val shouldArchive = selectedLinksData.any { !it.isArchived }
                selectedLinksData.forEach { link ->
                    updateLinkUseCase(link.copy(isArchived = shouldArchive, updatedAt = System.currentTimeMillis()))
                }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess(if (shouldArchive) "Archived selected links" else "Unarchived selected links"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to update archive status"))
            }
        }
    }

    fun bulkAssignTag(linkIds: List<Int>, tag: String) {
        viewModelScope.launch {
            try {
                val selected = _uiState.value.links.filter { it.id in linkIds }
                selected.forEach { link ->
                    val currentTags = link.tags.toMutableList()
                    val clean = tag.trim().lowercase().removePrefix("#")
                    if (!currentTags.contains(clean)) {
                        currentTags.add(clean)
                        updateLinkUseCase(link.copy(tags = currentTags, updatedAt = System.currentTimeMillis()))
                    }
                }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Assigned #$tag to ${linkIds.size} link(s)"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to assign tags"))
            }
        }
    }

    fun bulkMoveToFolder(linkIds: List<Int>, folderId: Int?) {
        viewModelScope.launch {
            try {
                val selected = _uiState.value.links.filter { it.id in linkIds }
                selected.forEach { link ->
                    updateLinkUseCase(link.copy(folderId = folderId, updatedAt = System.currentTimeMillis()))
                }
                _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Moved ${linkIds.size} link(s) to folder"))
            } catch (e: Exception) {
                _uiEvent.emit(SavedLinksUiEvent.ShowError(e.message ?: "Failed to move links to folder"))
            }
        }
    }

    fun toggleSearchActive() {
        _uiState.update {
            it.copy(
                isSearchActive = !it.isSearchActive,
                searchQuery = if (!it.isSearchActive) "" else it.searchQuery
            )
        }
        if (!_uiState.value.isSearchActive) {
            loadLinks()
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        rawSearchQuery.value = query
    }

    private fun searchLinks(query: String) {
        viewModelScope.launch {
            searchLinksUseCase(query)
                .catch { exception ->
                    _uiEvent.emit(SavedLinksUiEvent.ShowError(exception.message ?: "Search failed"))
                }
                .collect { links ->
                    _rawLinks.value = links
                }
        }
    }

    fun setLayoutMode(mode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    layoutMode = mode,
                    gridCellsCount = if (mode.equals("list", ignoreCase = true) || mode.equals("compact", ignoreCase = true)) 1 else it.gridColumns
                )
            }
            themePreferences.setLinkLayoutMode(mode)
        }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    gridColumns = columns,
                    gridCellsCount = if (it.layoutMode.equals("list", ignoreCase = true) || it.layoutMode.equals("compact", ignoreCase = true)) 1 else columns
                )
            }
            themePreferences.setLinkGridColumns(columns)
        }
    }

    fun setViewSettings(settings: LinkViewSettings) {
        viewModelScope.launch {
            _uiState.update { it.copy(viewSettings = settings) }
            themePreferences.setLinkShowFavicon(settings.showFavicon)
            themePreferences.setLinkShowUrl(settings.showUrl)
            themePreferences.setLinkShowTags(settings.showTags)
            themePreferences.setLinkShowDateSaved(settings.showDateSaved)
        }
    }

    fun setSortOrder(order: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(sortOrder = order) }
            themePreferences.setSortOrder(order)
        }
    }

    fun refreshMetadata() {
        viewModelScope.launch {
            _uiState.value.links.forEach { link ->
                workManagerHelper.enqueueMetadataFetch(link.url, link.id, isForcedRefresh = true)
            }
            _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Refreshing metadata..."))
        }
    }

    fun refreshLink(linkId: Int) {
        viewModelScope.launch {
            val link = _uiState.value.links.find { it.id == linkId }
            link?.let {
                workManagerHelper.enqueueMetadataFetch(it.url, it.id, isForcedRefresh = true)
            }
            _uiEvent.emit(SavedLinksUiEvent.ShowSuccess("Refreshing link..."))
        }
    }
}

data class SavedLinksUiState(
    val links: List<Link> = emptyList(),
    val availableDomains: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val gridCellsCount: Int = 1,
    val sortOrder: String = "DESC",
    val layoutMode: String = "list", // "list", "grid", "compact"
    val gridColumns: Int = 2,
    val viewSettings: LinkViewSettings = LinkViewSettings(),
    val isPrefsLoaded: Boolean = false,
    val filterFavorite: Boolean = false,
    val filterPinned: Boolean = false,
    val filterArchived: Boolean = false,
    val filterUnread: Boolean = false,
    val selectedDomain: String? = null,
    val selectedTag: String? = null
)

sealed class SavedLinksUiEvent {
    data class ShowError(val message: String) : SavedLinksUiEvent()
    data class ShowSuccess(val message: String) : SavedLinksUiEvent()
}