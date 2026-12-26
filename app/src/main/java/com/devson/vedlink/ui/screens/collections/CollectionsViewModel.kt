package com.devson.vedlink.ui.screens.collections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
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
import com.devson.vedlink.data.repository.TagRepository
import com.devson.vedlink.ui.components.LinkCardDisplayOptions
import com.devson.vedlink.ui.components.LinkUiItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class CollectionTab {
    CUSTOM_FOLDERS,
    BY_DOMAIN
}

@Immutable
data class FolderUiItem(
    val id: Long,
    val name: String,
    val colorHex: Int?,
    val linkCount: Int
)

@Immutable
data class DomainFolderUiItem(
    val domain: String,
    val faviconUrl: String,
    val linkCount: Int
)

data class CollectionsUiState(
    val customFolders: List<FolderUiItem> = emptyList(),
    val domainFolders: List<DomainFolderUiItem> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val layoutMode: LayoutMode = LayoutMode.GRID,
    val gridColumns: Int = 2
)

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val folderRepository: FolderRepository,
    private val linkRepository: LinkRepository,
    private val tagRepository: TagRepository,
    private val appPreferences: AppPreferences,
    private val smartProviderResolver: SmartProviderResolver,
    private val metadataFetcher: LinkMetadataFetcher,
    private val urlSanitizer: UrlSanitizer
) : ViewModel() {

    private val dateFormatter = SimpleDateFormat("MMM d", Locale.getDefault())

    val uiState: StateFlow<CollectionsUiState> = combine(
        folderRepository.getAllFolders(),
        linkRepository.getAllLinks(),
        tagRepository.getAllTags(),
        appPreferences.folderLayoutMode,
        appPreferences.folderGridColumns
    ) { folders, links, tags, layoutMode, gridColumns ->
        val folderCounts = links.mapNotNull { it.folderId }.groupingBy { it }.eachCount()
        val customFolders = folders.map { folder ->
            FolderUiItem(
                id = folder.id,
                name = folder.name,
                colorHex = folder.colorHex,
                linkCount = folderCounts[folder.id] ?: 0
            )
        }

        val domainGroups = links
            .filter { !it.domain.isNullOrBlank() }
            .groupBy { it.domain.orEmpty() }
            .entries
            .sortedByDescending { it.value.size }
            .map { (domain, domainLinks) ->
                val favicon = smartProviderResolver.getFaviconOverride(domain)
                    ?: domainLinks.firstNotNullOfOrNull { it.faviconUrl }
                    ?: "https://www.google.com/s2/favicons?domain=$domain&sz=128"
                DomainFolderUiItem(
                    domain = domain,
                    faviconUrl = favicon,
                    linkCount = domainLinks.size
                )
            }

        CollectionsUiState(
            customFolders = customFolders,
            domainFolders = domainGroups,
            folders = folders,
            tags = tags,
            layoutMode = layoutMode,
            gridColumns = gridColumns
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionsUiState()
    )

    val displayOptions: StateFlow<LinkCardDisplayOptions> = combine(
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
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LinkCardDisplayOptions()
    )

    val linkLayoutMode: StateFlow<LayoutMode> = appPreferences.linkLayoutMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LayoutMode.GRID)

    val linkGridColumns: StateFlow<Int> = appPreferences.linkGridColumns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 2)

    val linkSortOrder: StateFlow<SortOrder> = appPreferences.linkSortOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SortOrder.NEWEST)

    fun linksForFolder(folderId: Long): Flow<List<LinkUiItem>> =
        linkRepository.getLinksByFolder(folderId).map { list -> list.map { it.toUiItem() } }

    fun linksForDomain(domain: String): Flow<List<LinkUiItem>> =
        linkRepository.getLinksByDomain(domain).map { list -> list.map { it.toUiItem() } }

    fun folderName(folderId: Long): Flow<String> =
        folderRepository.getFolderById(folderId).map { it?.name ?: "Folder" }

    fun setFolderLayoutMode(mode: LayoutMode) = viewModelScope.launch {
        appPreferences.setFolderLayoutMode(mode)
    }

    fun setFolderGridColumns(cols: Int) = viewModelScope.launch {
        appPreferences.setFolderGridColumns(cols)
    }

    fun setLinkLayoutMode(mode: LayoutMode) = viewModelScope.launch { appPreferences.setLinkLayoutMode(mode) }
    fun setLinkGridColumns(cols: Int) = viewModelScope.launch { appPreferences.setLinkGridColumns(cols) }
    fun setLinkSortOrder(order: SortOrder) = viewModelScope.launch { appPreferences.setLinkSortOrder(order) }
    fun setShowFavicon(show: Boolean) = viewModelScope.launch { appPreferences.setShowFavicon(show) }
    fun setShowUrl(show: Boolean) = viewModelScope.launch { appPreferences.setShowUrl(show) }
    fun setShowDate(show: Boolean) = viewModelScope.launch { appPreferences.setShowDate(show) }
    fun setShowTags(show: Boolean) = viewModelScope.launch { appPreferences.setShowTags(show) }

    fun createFolder(name: String, colorHex: Int? = null) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            folderRepository.insertFolder(FolderEntity(name = clean, colorHex = colorHex))
        }
    }

    fun updateFolder(folderId: Long, newName: String, colorHex: Int?) = viewModelScope.launch {
        val clean = newName.trim()
        if (clean.isBlank()) return@launch
        val existing = folderRepository.getFolderByIdSync(folderId) ?: return@launch
        folderRepository.updateFolder(existing.copy(name = clean, colorHex = colorHex))
    }

    fun deleteFolder(folderId: Long) = viewModelScope.launch {
        folderRepository.deleteFolderById(folderId)
    }

    fun toggleFavorite(id: Long, current: Boolean) = viewModelScope.launch {
        linkRepository.setFavorite(id, !current)
    }

    fun refreshMetadata(id: Long) = viewModelScope.launch {
        linkRepository.refreshLinkMetadata(id, forceRefresh = true)
    }

    fun deleteLink(id: Long) = viewModelScope.launch {
        linkRepository.deleteLinkById(id)
    }

    suspend fun fetchPreview(rawUrl: String): LinkMetadata? {
        val clean = urlSanitizer.sanitize(rawUrl) ?: return null
        return runCatching { metadataFetcher.fetch(clean) }.getOrNull()
    }

    fun sanitizeUrl(raw: String?): String? = urlSanitizer.extractFirstUrl(raw)

    fun saveLink(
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
        val existing = linkRepository.getLinkByNormalizedUrl(normalized)
        val targetId = if (existing != null) {
            linkRepository.moveToFolder(listOf(existing.id), folderId)
            existing.id
        } else {
            linkRepository.insertLink(
                LinkEntity(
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
            )
        }
        tagNames.forEach { tagRepository.addTagToLink(targetId, it) }
        if (!hasMetadata) {
            linkRepository.triggerImmediateAndWorkerFetch(targetId, normalized)
        }
    }

    private fun LinkEntity.toUiItem(): LinkUiItem = LinkUiItem(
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
