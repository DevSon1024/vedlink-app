package com.devson.vedlink.ui.screens.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.ai.AiFeatureState
import com.devson.vedlink.data.ai.OnDeviceSummarizer
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.ReaderArticle
import com.devson.vedlink.data.network.ReaderExtractor
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ReaderUiState {
    data object Idle : ReaderUiState
    data object Loading : ReaderUiState
    data class Success(val article: ReaderArticle) : ReaderUiState
    data object Error : ReaderUiState
}

sealed interface ArticleSummaryUiState {
    data object Idle : ArticleSummaryUiState
    data object Loading : ArticleSummaryUiState
    data class Success(val summary: String) : ArticleSummaryUiState
    data class Error(val message: String) : ArticleSummaryUiState
}

data class LinkDetailsUiState(
    val links: List<LinkEntity> = emptyList(),
    val initialIndex: Int = 0,
    val activeLink: LinkEntity? = null,
    val activeLinkTags: List<TagEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val allTags: List<TagEntity> = emptyList(),
    val useCustomTabs: Boolean = true,
    val isRefreshingMetadata: Boolean = false,
    val readerState: ReaderUiState = ReaderUiState.Idle,
    val smartFeaturesEnabled: Boolean = false,
    val aiFeatureState: AiFeatureState = AiFeatureState.Unavailable,
    val summaryState: ArticleSummaryUiState = ArticleSummaryUiState.Idle
)

@HiltViewModel
class LinkDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val linkRepository: LinkRepository,
    private val folderRepository: FolderRepository,
    private val tagRepository: TagRepository,
    private val metadataFetcher: LinkMetadataFetcher,
    private val readerExtractor: ReaderExtractor,
    private val urlSanitizer: UrlSanitizer,
    private val onDeviceSummarizer: OnDeviceSummarizer,
    appPreferences: AppPreferences
) : ViewModel() {

    private val initialLinkId: Long = savedStateHandle.get<Long>("linkId") ?: -1L
    private val activeLinkId = MutableStateFlow(initialLinkId)
    private val isRefreshingMetadata = MutableStateFlow(false)
    private val readerState = MutableStateFlow<ReaderUiState>(ReaderUiState.Idle)
    private val aiFeatureState = MutableStateFlow<AiFeatureState>(AiFeatureState.Unavailable)
    private val summaryCache = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val summaryLoadingLinkId = MutableStateFlow<Long?>(null)
    private val summaryError = MutableStateFlow<Pair<Long, String>?>(null)

    init {
        viewModelScope.launch {
            appPreferences.smartFeaturesEnabled.collect { enabled ->
                aiFeatureState.value = if (enabled) {
                    onDeviceSummarizer.checkStatus()
                } else {
                    AiFeatureState.Unavailable
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeLinkTagsFlow = activeLinkId.flatMapLatest { id ->
        if (id > 0L) tagRepository.getTagsForLink(id) else flowOf(emptyList())
    }

    private val summaryStateFlow = combine(
        activeLinkId,
        summaryCache,
        summaryLoadingLinkId,
        summaryError
    ) { currentId, cache, loadingId, err ->
        val cached = cache[currentId]
        when {
            loadingId == currentId -> ArticleSummaryUiState.Loading
            cached != null -> ArticleSummaryUiState.Success(cached)
            err != null && err.first == currentId -> ArticleSummaryUiState.Error(err.second)
            else -> ArticleSummaryUiState.Idle
        }
    }

    private val aiUiFlow = combine(
        appPreferences.smartFeaturesEnabled,
        aiFeatureState,
        summaryStateFlow
    ) { enabled, aiState, summary ->
        Triple(enabled, aiState, summary)
    }

    val uiState: StateFlow<LinkDetailsUiState> = combine(
        linkRepository.getAllLinks(),
        activeLinkId,
        activeLinkTagsFlow,
        folderRepository.getAllFolders(),
        tagRepository.getAllTags(),
        appPreferences.useCustomTabs,
        isRefreshingMetadata,
        readerState,
        aiUiFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val links = values[0] as List<LinkEntity>
        val currentId = values[1] as Long
        @Suppress("UNCHECKED_CAST")
        val linkTags = values[2] as List<TagEntity>
        @Suppress("UNCHECKED_CAST")
        val folders = values[3] as List<FolderEntity>
        @Suppress("UNCHECKED_CAST")
        val allTags = values[4] as List<TagEntity>
        val useCustomTabs = values[5] as Boolean
        val refreshing = values[6] as Boolean
        val reader = values[7] as ReaderUiState
        @Suppress("UNCHECKED_CAST")
        val aiTriple = values[8] as Triple<Boolean, AiFeatureState, ArticleSummaryUiState>
        val (smartEnabled, aiState, summaryState) = aiTriple

        val initialIdx = links.indexOfFirst { it.id == initialLinkId }.coerceAtLeast(0)
        val active = links.firstOrNull { it.id == currentId } ?: links.getOrNull(initialIdx)

        LinkDetailsUiState(
            links = links,
            initialIndex = initialIdx,
            activeLink = active,
            activeLinkTags = linkTags,
            folders = folders,
            allTags = allTags,
            useCustomTabs = useCustomTabs,
            isRefreshingMetadata = refreshing,
            readerState = reader,
            smartFeaturesEnabled = smartEnabled,
            aiFeatureState = aiState,
            summaryState = summaryState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LinkDetailsUiState()
    )

    fun setActivePage(index: Int) {
        val link = uiState.value.links.getOrNull(index) ?: return
        if (activeLinkId.value != link.id) {
            activeLinkId.value = link.id
        }
    }

    fun toggleFavorite(link: LinkEntity) = viewModelScope.launch {
        linkRepository.setFavorite(link.id, !link.isFavorite)
    }

    fun toggleRead(link: LinkEntity) = viewModelScope.launch {
        linkRepository.setRead(link.id, !link.isRead)
    }

    fun updatePersonalNote(link: LinkEntity, note: String) = viewModelScope.launch {
        linkRepository.updateLink(
            link.copy(personalNote = note.trim().takeIf { it.isNotBlank() })
        )
    }

    fun assignFolder(link: LinkEntity, folderId: Long?) = viewModelScope.launch {
        linkRepository.moveToFolder(listOf(link.id), folderId)
    }

    fun toggleTag(linkId: Long, tagName: String, currentlyAttached: Boolean) = viewModelScope.launch {
        if (currentlyAttached) {
            val tag = tagRepository.getTagByName(tagName) ?: return@launch
            tagRepository.removeTagFromLink(linkId, tag.id)
        } else {
            tagRepository.addTagToLink(linkId, tagName)
        }
    }

    fun updateUrl(link: LinkEntity, newUrl: String) = viewModelScope.launch {
        val clean = urlSanitizer.normalize(newUrl)
        val domain = urlSanitizer.extractDomain(clean)
        linkRepository.updateLink(
            link.copy(
                url = newUrl.trim(),
                normalizedUrl = clean,
                domain = domain ?: link.domain
            )
        )
    }

    fun restoreOriginalUrl(link: LinkEntity) = viewModelScope.launch {
        val clean = urlSanitizer.normalize(link.originalUrl)
        val domain = urlSanitizer.extractDomain(clean)
        linkRepository.updateLink(
            link.copy(
                url = link.originalUrl,
                normalizedUrl = clean,
                domain = domain ?: link.domain
            )
        )
    }

    fun refreshMetadata(link: LinkEntity) = viewModelScope.launch {
        isRefreshingMetadata.value = true
        try {
            linkRepository.refreshLinkMetadata(link.id, forceRefresh = true)
        } finally {
            isRefreshingMetadata.value = false
        }
    }

    fun saveEditedLink(
        link: LinkEntity,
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
        linkRepository.updateLink(
            link.copy(
                url = rawUrl.trim(),
                normalizedUrl = normalized,
                title = title?.takeIf { it.isNotBlank() },
                description = description?.takeIf { it.isNotBlank() },
                domain = domain ?: link.domain,
                previewImageUrl = previewImageUrl?.takeIf { it.isNotBlank() },
                faviconUrl = faviconUrl?.takeIf { it.isNotBlank() } ?: link.faviconUrl,
                folderId = folderId,
                personalNote = personalNote?.takeIf { it.isNotBlank() }
            )
        )
        tagRepository.removeAllTagsFromLink(link.id)
        tagNames.forEach { tagRepository.addTagToLink(link.id, it) }
    }

    suspend fun fetchPreview(rawUrl: String): LinkMetadata? {
        val clean = urlSanitizer.sanitize(rawUrl) ?: return null
        return runCatching { metadataFetcher.fetch(clean) }.getOrNull()
    }

    fun sanitizeUrl(raw: String?): String? = urlSanitizer.extractFirstUrl(raw)

    fun deleteLink(linkId: Long, onDeleted: () -> Unit) = viewModelScope.launch {
        linkRepository.deleteLinkById(linkId)
        onDeleted()
    }

    fun loadReaderArticle(url: String) = viewModelScope.launch {
        readerState.value = ReaderUiState.Loading
        val article = readerExtractor.extract(url)
        readerState.value = if (article != null) {
            ReaderUiState.Success(article)
        } else {
            ReaderUiState.Error
        }
    }

    fun resetReader() {
        readerState.value = ReaderUiState.Idle
    }

    fun summarizeArticle(linkId: Long, articleText: String) = viewModelScope.launch {
        if (summaryCache.value.containsKey(linkId)) return@launch
        summaryError.value = null
        summaryLoadingLinkId.value = linkId
        val result = onDeviceSummarizer.summarizeArticle(articleText)
        summaryLoadingLinkId.value = null
        result.fold(
            onSuccess = { summary ->
                summaryCache.update { it + (linkId to summary) }
            },
            onFailure = { err ->
                summaryError.value = linkId to (err.message ?: "Unable to summarize this article")
            }
        )
    }

    fun appendSummaryToNote(link: LinkEntity, summary: String) = viewModelScope.launch {
        val existing = link.personalNote?.trim().orEmpty()
        val updatedNote = if (existing.isBlank()) {
            summary.trim()
        } else {
            "$existing\n\n${summary.trim()}"
        }
        linkRepository.updateLink(link.copy(personalNote = updatedNote))
    }
}
