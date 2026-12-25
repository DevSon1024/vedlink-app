package com.devson.vedlink.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.repository.LinkRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@HiltWorker
class MetadataFetchWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val linkRepository: LinkRepository,
    private val metadataFetcher: LinkMetadataFetcher,
    private val urlSanitizer: UrlSanitizer
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val linkId = inputData.getLong(KEY_LINK_ID, -1L)
        val rawUrl = inputData.getString(KEY_URL)
        val forceRefresh = inputData.getBoolean(KEY_FORCE_REFRESH, false)

        if (linkId <= 0L || rawUrl.isNullOrBlank()) {
            return@withContext Result.failure()
        }

        val existing = linkRepository.getLinkByIdSync(linkId) ?: return@withContext Result.failure()

        try {
            val metadata = metadataFetcher.fetch(rawUrl, forceRefresh = forceRefresh)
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
            linkRepository.updateLink(updated)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            linkRepository.updateMetadataStatus(linkId, MetadataStatus.FAILED)
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val WORK_NAME = "vedlink_metadata_fetch"
        const val KEY_LINK_ID = "link_id"
        const val KEY_URL = "url"
        const val KEY_FORCE_REFRESH = "force_refresh"
    }
}
