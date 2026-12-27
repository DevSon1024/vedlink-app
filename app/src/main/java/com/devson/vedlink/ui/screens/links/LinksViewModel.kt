package com.devson.vedlink.ui.screens.links

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.ai.SemanticSearchEngine
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.local.entity.NoteEntity
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.SmartProviderResolver
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.preferences.SortOrder
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.NoteRepository
import com.devson.vedlink.data.repository.TagRepository
import com.devson.vedlink.ui.components.LinkCardDisplayOptions
import com.devson.vedlink.ui.components.LinkUiItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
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
    data object Uncategorized : LinkFilter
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
    private val noteRepository: NoteRepository,
    private val appPreferences: AppPreferences,
    private val metadataFetcher: LinkMetadataFetcher,
    private val smartProviderResolver: SmartProviderResolver,
    private val urlSanitizer: UrlSanitizer,
    private val semanticSearchEngine: SemanticSearchEngine
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow<LinkFilter>(LinkFilter.All)
    private val semanticMatchedIds = MutableStateFlow<List<Long>>(emptyList())
    private val dateFormatter = SimpleDateFormat("MMM d", Locale.getDefault())

    init {
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            combine(
                searchQuery.debounce(300),
                appPreferences.semanticSearchEnabled
            ) { query, enabled -> query.trim() to enabled }
                .distinctUntilChanged()
                .collect { (trimmed, enabled) ->
                    semanticMatchedIds.value = if (enabled && trimmed.length >= 3) {
                        runCatching { semanticSearchEngine.searchByMeaning(trimmed) }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
        }
    }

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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val baseLinksFlow = activeFilter.flatMapLatest { filter ->
        when (filter) {
            is LinkFilter.Favorites -> linkRepository.getFavoriteLinks()
            is LinkFilter.ByTag -> linkRepository.getLinksByTag(filter.tagId)
            is LinkFilter.Uncategorized -> linkRepository.getLinksByFolder(null)
            else -> linkRepository.getAllLinks()
        }
    }

    private val tagsMappingFlow = combine(
        tagRepository.getAllTags(),
        tagRepository.getAllLinkTagCrossRefs()
    ) { tags, crossRefs ->
        val tagNameById = tags.associate { it.id to it.name }
        val tagsByLinkId = crossRefs.groupBy(
            keySelector = { it.linkId },
            valueTransform = { tagNameById[it.tagId] }
        ).mapValues { (_, list) -> list.filterNotNull() }
        tags to tagsByLinkId
    }

    private val searchFilterFlow = combine(
        searchQuery,
        activeFilter,
        semanticMatchedIds,
        appPreferences.semanticSearchEnabled
    ) { q, f, semanticIds, semanticEnabled ->
        SearchSlice(q, f, semanticIds, semanticEnabled)
    }

    val uiState: StateFlow<LinksUiState> = combine(
        baseLinksFlow,
        folderRepository.getAllFolders(),
        tagsMappingFlow,
        viewPrefsFlow,
        searchFilterFlow
    ) { entities, folders, (tags, tagsByLinkId), prefs, searchSlice ->
        val (layoutMode, gridColumns, sortOrder, displayOptions) = prefs
        val (query, filter, semanticIds, semanticEnabled) = searchSlice
        val trimmedQuery = query.trim()

        val filteredByType = when (filter) {
            is LinkFilter.Unread -> entities.filter { !it.isRead }
            else -> entities
        }

        val mapped = filteredByType.map { entity ->
            entity.toUiItem(tagsByLinkId[entity.id].orEmpty())
        }

        val searched = if (trimmedQuery.isBlank()) {
            mapped
        } else {
            val keywordMatches = mapped.filter { item ->
                item.title.contains(trimmedQuery, ignoreCase = true) ||
                    item.url.contains(trimmedQuery, ignoreCase = true) ||
                    item.domain.contains(trimmedQuery, ignoreCase = true) ||
                    item.description.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                    item.personalNote.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                    item.tags.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
            if (semanticEnabled && trimmedQuery.length >= 3 && semanticIds.isNotEmpty()) {
                val keywordIds = keywordMatches.map { it.id }.toSet()
                val byId = mapped.associateBy { it.id }
                val semanticExtras = semanticIds.mapNotNull { id ->
                    if (id !in keywordIds) byId[id] else null
                }
                keywordMatches + semanticExtras
            } else {
                keywordMatches
            }
        }

        val sorted = if (trimmedQuery.isNotBlank() && semanticEnabled && semanticIds.isNotEmpty()) {
            searched
        } else {
            when (sortOrder) {
                SortOrder.NEWEST -> searched.sortedByDescending { it.createdAt }
                SortOrder.OLDEST -> searched.sortedBy { it.createdAt }
                SortOrder.TITLE_AZ -> searched.sortedBy { it.title.lowercase() }
                SortOrder.DOMAIN -> searched.sortedBy { it.domain.lowercase() }
            }
        }

        LinksUiState(
            links = sorted,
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

    fun clearFilters() {
        searchQuery.value = ""
        activeFilter.value = LinkFilter.All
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
        val clean = tagName.trim()
        if (clean.isBlank()) return@launch
        ids.forEach { linkId -> tagRepository.addTagToLink(linkId, clean) }
    }

    fun deleteLinks(ids: List<Long>) = viewModelScope.launch {
        linkRepository.deleteLinksByIds(ids)
    }

    fun refreshMetadata(id: Long) = viewModelScope.launch {
        linkRepository.refreshLinkMetadata(id, forceRefresh = true)
    }

    fun refreshMetadataMultiple(ids: List<Long>) = viewModelScope.launch {
        ids.forEach { id -> linkRepository.refreshLinkMetadata(id, forceRefresh = true) }
    }

    suspend fun createFolderInline(name: String): Long? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        return folderRepository.insertFolder(FolderEntity(name = clean))
    }

    suspend fun fetchPreview(rawUrl: String): LinkMetadata? {
        val clean = urlSanitizer.sanitize(rawUrl) ?: return null
        return runCatching { metadataFetcher.fetch(clean) }.getOrNull()
    }

    fun sanitizeUrl(raw: String?): String? = urlSanitizer.extractFirstUrl(raw)

    fun saveTextAsNote(content: String) = viewModelScope.launch {
        val clean = content.trim()
        if (clean.isBlank()) return@launch
        val firstLine = clean.lineSequence().firstOrNull()?.take(60).orEmpty()
        noteRepository.insertNote(
            NoteEntity(
                title = firstLine.ifBlank { "Scanned Note" },
                content = clean
            )
        )
    }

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

    private fun LinkEntity.toUiItem(tagNames: List<String>): LinkUiItem {
        val cleanDomain = domain?.takeIf { it.isNotBlank() } ?: "web"
        val resolvedFavicon = smartProviderResolver.getFaviconOverride(cleanDomain)
            ?: faviconUrl?.takeIf { it.isNotBlank() && !it.contains("static.cdninstagram.com") }
            ?: cleanDomain.takeIf { it != "web" }?.let { "https://www.google.com/s2/favicons?domain=$it&sz=128" }
        return LinkUiItem(
            id = id,
            url = url,
            originalUrl = originalUrl,
            normalizedUrl = normalizedUrl,
            title = title?.takeIf { it.isNotBlank() } ?: domain ?: url,
            description = description,
            domain = cleanDomain,
            previewImageUrl = previewImageUrl,
            faviconUrl = resolvedFavicon,
            personalNote = personalNote,
            folderId = folderId,
            isFavorite = isFavorite,
            isRead = isRead,
            metadataStatus = metadataStatus,
            formattedDate = dateFormatter.format(Date(createdAt)),
            createdAt = createdAt,
            tags = tagNames
        )
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private data class SearchSlice(
        val query: String,
        val filter: LinkFilter,
        val semanticIds: List<Long>,
        val semanticEnabled: Boolean
    )
}
