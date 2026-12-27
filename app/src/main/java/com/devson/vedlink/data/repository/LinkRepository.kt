package com.devson.vedlink.data.repository

import android.util.Log
import com.devson.vedlink.data.ai.SemanticSearchEngine
import com.devson.vedlink.data.local.dao.LinkDao
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.worker.WorkManagerHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LinkRepository @Inject constructor(
    private val linkDao: LinkDao,
    private val metadataFetcher: LinkMetadataFetcher,
    private val urlSanitizer: UrlSanitizer,
    private val workManagerHelper: WorkManagerHelper,
    private val semanticSearchEngine: SemanticSearchEngine,
    private val appPreferences: AppPreferences
) {
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun getAllLinks(): Flow<List<LinkEntity>> = linkDao.getAllLinks()

    fun getFavoriteLinks(): Flow<List<LinkEntity>> = linkDao.getFavoriteLinks()

    fun getLinksByFolder(folderId: Long?): Flow<List<LinkEntity>> =
        if (folderId == null) linkDao.getUncategorizedLinks() else linkDao.getLinksByFolder(folderId)

    fun getLinksByDomain(domain: String): Flow<List<LinkEntity>> = linkDao.getLinksByDomain(domain)

    fun getLinksByTag(tagId: Long): Flow<List<LinkEntity>> = linkDao.getLinksByTag(tagId)

    fun searchLinks(query: String): Flow<List<LinkEntity>> = linkDao.searchLinks(query)

    fun getLinkById(id: Long): Flow<LinkEntity?> = linkDao.getLinkById(id)

    suspend fun getLinkByIdSync(id: Long): LinkEntity? = linkDao.getLinkByIdSync(id)

    suspend fun getLinkByNormalizedUrl(normalizedUrl: String): LinkEntity? =
        linkDao.getLinkByNormalizedUrl(normalizedUrl)

    fun getLinksCount(): Flow<Int> = linkDao.getLinksCount()

    fun getFavoritesCount(): Flow<Int> = linkDao.getFavoritesCount()

    fun getMissingMetadataCount(): Flow<Int> = linkDao.getMissingMetadataCount()

    fun getAllDomains(): Flow<List<String>> = linkDao.getAllDomains()

    suspend fun insertLink(link: LinkEntity): Long = linkDao.insertLink(link).also {
        scheduleSemanticIndexIfEnabled()
    }

    suspend fun updateLink(link: LinkEntity) {
        linkDao.updateLink(link.copy(updatedAt = System.currentTimeMillis()))
        scheduleSemanticIndexIfEnabled()
    }

    suspend fun deleteLinkById(id: Long) {
        linkDao.deleteLinkById(id)
        bgScope.launch { semanticSearchEngine.removeLink(id) }
    }

    suspend fun deleteLinksByIds(ids: List<Long>) {
        linkDao.deleteLinksByIds(ids)
        bgScope.launch { semanticSearchEngine.removeLinks(ids) }
    }

    private fun scheduleSemanticIndexIfEnabled() {
        bgScope.launch {
            if (runCatching { appPreferences.semanticSearchEnabled.first() }.getOrDefault(false)) {
                workManagerHelper.enqueueSemanticIndex(rebuild = false)
            }
        }
    }

    suspend fun setFavorite(id: Long, isFavorite: Boolean) = linkDao.setFavorite(id, isFavorite)

    suspend fun setFavoriteMultiple(ids: List<Long>, isFavorite: Boolean) =
        linkDao.setFavoriteMultiple(ids, isFavorite)

    suspend fun setRead(id: Long, isRead: Boolean) = linkDao.setRead(id, isRead)

    suspend fun moveToFolder(ids: List<Long>, folderId: Long?) = linkDao.moveToFolder(ids, folderId)

    suspend fun updateMetadataStatus(id: Long, status: MetadataStatus) =
        linkDao.updateMetadataStatus(id, status.name)

    /**
     * Launches an immediate background coroutine fetch for instant UI updates
     * AND enqueues WorkManager for guaranteed offline/background completion.
     */
    fun triggerImmediateAndWorkerFetch(linkId: Long, url: String, forceRefresh: Boolean = false) {
        workManagerHelper.enqueueMetadataFetch(linkId, url, forceRefresh)
        bgScope.launch {
            refreshLinkMetadata(linkId, forceRefresh)
        }
    }

    suspend fun refreshLinkMetadata(linkId: Long, forceRefresh: Boolean = false): Boolean {
        val existing = linkDao.getLinkByIdSync(linkId) ?: return false
        return try {
            val metadata = metadataFetcher.fetch(existing.url, forceRefresh = forceRefresh)
            val resolvedDomain = metadata.domain ?: urlSanitizer.extractDomain(existing.url)

            val updated = existing.copy(
                title = if (forceRefresh || existing.title.isNullOrBlank()) {
                    metadata.title ?: existing.title
                } else {
                    existing.title
                },
                description = if (forceRefresh || existing.description.isNullOrBlank()) {
                    metadata.description ?: existing.description
                } else {
                    existing.description
                },
                domain = resolvedDomain ?: existing.domain,
                previewImageUrl = if (forceRefresh || existing.previewImageUrl.isNullOrBlank()) {
                    metadata.previewImageUrl ?: existing.previewImageUrl
                } else {
                    existing.previewImageUrl
                },
                faviconUrl = if (forceRefresh || existing.faviconUrl.isNullOrBlank()) {
                    metadata.faviconUrl ?: existing.faviconUrl
                } else {
                    existing.faviconUrl
                },
                metadataStatus = if (metadata.isSuccess) {
                    MetadataStatus.LOADED.name
                } else {
                    MetadataStatus.FAILED.name
                },
                updatedAt = System.currentTimeMillis()
            )
            linkDao.updateLink(updated)
            Log.d("VedLinkMeta", "Saved metadata for linkId=$linkId status=${updated.metadataStatus}")
            metadata.isSuccess
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VedLinkMeta", "refreshLinkMetadata failed for linkId=$linkId: ${e.message}")
            linkDao.updateMetadataStatus(linkId, MetadataStatus.FAILED.name)
            false
        }
    }

    suspend fun refreshAllMissingMetadata(): Int {
        val missing = linkDao.getLinksMissingMetadata()
        var refreshed = 0
        for (link in missing) {
            if (refreshLinkMetadata(link.id, forceRefresh = false)) {
                refreshed++
            }
        }
        return refreshed
    }
}
