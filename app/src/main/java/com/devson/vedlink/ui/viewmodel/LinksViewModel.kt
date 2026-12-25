package com.devson.vedlink.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.preferences.SortOrder
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.TagRepository
import com.devson.vedlink.ui.components.LinkCardDisplayOptions
import com.devson.vedlink.ui.components.LinkUiItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed interface LinkFilter {
    data object All : LinkFilter
    data object Favorites : LinkFilter
    data object Unread : LinkFilter
    data class ByTag(val tagId: Long, val tagName: String) : LinkFilter
}

data class LinksUiState(
    val links: List<LinkUiItem> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val searchQuery: String = "",
    val activeFilter: LinkFilter = LinkFilter.All,
    val layoutMode: LayoutMode = LayoutMode.GRID,
    val gridColumns: Int = 2,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val displayOptions: LinkCardDisplayOptions = LinkCardDisplayOptions()
)

@HiltViewModel
class LinksViewModel @Inject constructor(
    private val linkRepository: LinkRepository,
    private val folderRepository: FolderRepository,
    private val tagRepository: TagRepository,
    private val appPreferences: AppPreferences,
    private val metadataFetcher: LinkMetadataFetcher,
    private val urlSanitizer: UrlSanitizer
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow<LinkFilter>(LinkFilter.All)
    private val dateFormatter = SimpleDateFormat("MMM d", Locale.getDefault())

    private val displayOptionsFlow = combine(
        appPreferences.showFavicon,
        appPreferences.showUrl,
        appPreferences.showTags,
        appPreferences.showDate
    ) { favicon, url, tags, date ->
        LinkCardDisplayOptions(
            showFavicon = favicon,
            showUrl = url,
            showTags = tags,
            showDate = date
        )
    }

    private val viewPrefsFlow = combine(
        appPreferences.linkLayoutMode,
        appPreferences.linkGridColumns,
        appPreferences.linkSortOrder,
        displayOptionsFlow
    ) { layout, cols, sort, display ->
        Quad(layout, cols, sort, display)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val filteredLinksFlow = combine(searchQuery, activeFilter) { query, filter ->
        query.trim() to filter
    }.flatMapLatest { (query, filter) ->
        when {
            query.isNotBlank() -> linkRepository.searchLinks(query)
            filter is LinkFilter.Favorites -> linkRepository.getFavoriteLinks()
            filter is LinkFilter.ByTag -> linkRepository.getLinksByTag(filter.tagId)
            else -> linkRepository.getAllLinks()
        }
    }

    val uiState: StateFlow<LinksUiState> = combine(
        filteredLinksFlow,
        folderRepository.getAllFolders(),
        tagRepository.getAllTags(),
        viewPrefsFlow,
        combine(searchQuery, activeFilter) { q, f -> q to f }
    ) { entities, folders, tags, prefs, (query, filter) ->
        val (layoutMode, gridColumns, sortOrder, displayOptions) = prefs

        val filtered = when (filter) {
            is LinkFilter.Unread -> entities.filter { !it.isRead }
            else -> entities
        }

        val sorted = when (sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.createdAt }
            SortOrder.TITLE_AZ -> filtered.sortedBy { (it.title ?: it.url).lowercase() }
            SortOrder.DOMAIN -> filtered.sortedBy { (it.domain ?: "").lowercase() }
        }

        val items = sorted.map { it.toUiItem() }

        LinksUiState(
            links = items,
            folders = folders,
            tags = tags,
            searchQuery = query,
            activeFilter = filter,
            layoutMode = layoutMode,
            gridColumns = gridColumns,
            sortOrder = sortOrder,
            displayOptions = displayOptions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LinksUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterChange(filter: LinkFilter) {
        activeFilter.value = filter
    }

    fun setLayoutMode(mode: LayoutMode) = viewModelScope.launch { appPreferences.setLinkLayoutMode(mode) }
    fun setGridColumns(cols: Int) = viewModelScope.launch { appPreferences.setLinkGridColumns(cols) }
    fun setSortOrder(order: SortOrder) = viewModelScope.launch { appPreferences.setLinkSortOrder(order) }
    fun setShowFavicon(show: Boolean) = viewModelScope.launch { appPreferences.setShowFavicon(show) }
    fun setShowUrl(show: Boolean) = viewModelScope.launch { appPreferences.setShowUrl(show) }
    fun setShowDate(show: Boolean) = viewModelScope.launch { appPreferences.setShowDate(show) }
    fun setShowTags(show: Boolean) = viewModelScope.launch { appPreferences.setShowTags(show) }

    fun toggleFavorite(id: Long, current: Boolean) = viewModelScope.launch {
        linkRepository.setFavorite(id, !current)
    }

    fun toggleFavoriteMultiple(ids: List<Long>) = viewModelScope.launch {
        linkRepository.setFavoriteMultiple(ids, true)
    }

    fun moveToFolder(ids: List<Long>, folderId: Long?) = viewModelScope.launch {
        linkRepository.moveToFolder(ids, folderId)
    }

    fun addTagToLinks(ids: List<Long>, tagName: String) = viewModelScope.launch {
        ids.forEach { linkId -> tagRepository.addTagToLink(linkId, tagName) }
    }

    fun deleteLinks(ids: List<Long>) = viewModelScope.launch {
        linkRepository.deleteLinksByIds(ids)
    }

    suspend fun fetchPreview(rawUrl: String): LinkMetadata? {
        val clean = urlSanitizer.sanitize(rawUrl) ?: return null
        return runCatching { metadataFetcher.fetch(clean) }.getOrNull()
    }

    fun sanitizeUrl(raw: String?): String? = urlSanitizer.extractFirstUrl(raw)

    fun saveLink(
        editingId: Long?,
        originalUrl: String?,
        rawUrl: String,
        title: String?,
        description: String?,
        previewImageUrl: String?,
        faviconUrl: String?,
        folderId: Long?,
        personalNote: String?,
        tagNames: List<String>
    ) = viewModelScope.launch {
        val normalized = urlSanitizer.normalize(rawUrl)
        val domain = urlSanitizer.extractDomain(normalized)
        val now = System.currentTimeMillis()
        val hasMetadata = !title.isNullOrBlank() || !previewImageUrl.isNullOrBlank()

        if (editingId != null) {
            val existing = linkRepository.getLinkByIdSync(editingId) ?: return@launch
            val updated = existing.copy(
                url = rawUrl.trim(),
                originalUrl = originalUrl ?: existing.originalUrl,
                normalizedUrl = normalized,
                title = title?.takeIf { it.isNotBlank() },
                description = description?.takeIf { it.isNotBlank() },
                domain = domain ?: existing.domain,
                previewImageUrl = previewImageUrl?.takeIf { it.isNotBlank() },
                faviconUrl = faviconUrl?.takeIf { it.isNotBlank() } ?: existing.faviconUrl,
                folderId = folderId,
                personalNote = personalNote?.takeIf { it.isNotBlank() },
                metadataStatus = if (hasMetadata) MetadataStatus.LOADED.name else existing.metadataStatus,
                updatedAt = now
            )
            linkRepository.updateLink(updated)
            tagRepository.removeAllTagsFromLink(editingId)
            tagNames.forEach { tagRepository.addTagToLink(editingId, it) }
            if (!hasMetadata) {
                linkRepository.triggerImmediateAndWorkerFetch(editingId, normalized)
            }
        } else {
            val existing = linkRepository.getLinkByNormalizedUrl(normalized)
            val targetId = if (existing != null) {
                existing.id
            } else {
                val entity = LinkEntity(
                    url = rawUrl.trim(),
                    originalUrl = rawUrl.trim(),
                    normalizedUrl = normalized,
                    title = title?.takeIf { it.isNotBlank() },
                    description = description?.takeIf { it.isNotBlank() },
                    domain = domain,
                    previewImageUrl = previewImageUrl?.takeIf { it.isNotBlank() },
                    faviconUrl = faviconUrl?.takeIf { it.isNotBlank() },
                    folderId = folderId,
                    personalNote = personalNote?.takeIf { it.isNotBlank() },
                    metadataStatus = if (hasMetadata) MetadataStatus.LOADED.name else MetadataStatus.PENDING.name,
                    createdAt = now,
                    updatedAt = now
                )
                linkRepository.insertLink(entity)
            }
            tagNames.forEach { tagRepository.addTagToLink(targetId, it) }
            if (!hasMetadata) {
                linkRepository.triggerImmediateAndWorkerFetch(targetId, normalized)
            }
        }
    }

    fun refreshAllMissingMetadata() = viewModelScope.launch {
        linkRepository.refreshAllMissingMetadata()
    }

    private fun LinkEntity.toUiItem(): LinkUiItem {
        return LinkUiItem(
            id = id,
            url = url,
            originalUrl = originalUrl,
            normalizedUrl = normalizedUrl,
            title = title?.takeIf { it.isNotBlank() } ?: domain ?: url,
            description = description,
            domain = domain?.takeIf { it.isNotBlank() } ?: "web",
            previewImageUrl = previewImageUrl,
            faviconUrl = faviconUrl,
            personalNote = personalNote,
            folderId = folderId,
            isFavorite = isFavorite,
            isRead = isRead,
            metadataStatus = metadataStatus,
            formattedDate = dateFormatter.format(Date(createdAt)),
            createdAt = createdAt
        )
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
