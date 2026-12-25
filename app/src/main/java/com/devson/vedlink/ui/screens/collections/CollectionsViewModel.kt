package com.devson.vedlink.ui.screens.collections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.network.SmartProviderResolver
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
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
    val layoutMode: LayoutMode = LayoutMode.GRID
)

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val folderRepository: FolderRepository,
    private val linkRepository: LinkRepository,
    private val appPreferences: AppPreferences,
    private val smartProviderResolver: SmartProviderResolver
) : ViewModel() {

    private val dateFormatter = SimpleDateFormat("MMM d", Locale.getDefault())

    val uiState: StateFlow<CollectionsUiState> = combine(
        folderRepository.getAllFolders(),
        linkRepository.getAllLinks(),
        appPreferences.folderLayoutMode
    ) { folders, links, layoutMode ->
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
            layoutMode = layoutMode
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

    fun linksForFolder(folderId: Long): Flow<List<LinkUiItem>> =
        linkRepository.getLinksByFolder(folderId).map { list -> list.map { it.toUiItem() } }

    fun linksForDomain(domain: String): Flow<List<LinkUiItem>> =
        linkRepository.getLinksByDomain(domain).map { list -> list.map { it.toUiItem() } }

    fun folderName(folderId: Long): Flow<String> =
        folderRepository.getFolderById(folderId).map { it?.name ?: "Folder" }

    fun toggleLayoutMode() = viewModelScope.launch {
        val next = if (uiState.value.layoutMode == LayoutMode.GRID) LayoutMode.LIST else LayoutMode.GRID
        appPreferences.setFolderLayoutMode(next)
    }

    fun createFolder(name: String) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            folderRepository.insertFolder(FolderEntity(name = clean))
        }
    }

    fun renameFolder(folderId: Long, newName: String) = viewModelScope.launch {
        val clean = newName.trim()
        if (clean.isBlank()) return@launch
        val existing = folderRepository.getFolderByIdSync(folderId) ?: return@launch
        folderRepository.updateFolder(existing.copy(name = clean))
    }

    fun deleteFolder(folderId: Long) = viewModelScope.launch {
        folderRepository.deleteFolderById(folderId)
    }

    fun toggleFavorite(id: Long, current: Boolean) = viewModelScope.launch {
        linkRepository.setFavorite(id, !current)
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
