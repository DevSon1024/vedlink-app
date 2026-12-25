package com.devson.vedlink.data.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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
    private val linkRepository: LinkRepository
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val linkId = inputData.getLong(KEY_LINK_ID, -1L)
        val forceRefresh = inputData.getBoolean(KEY_FORCE_REFRESH, false)

        if (linkId <= 0L) {
            return@withContext Result.failure()
        }

        try {
            Log.d("VedLinkMeta", "MetadataFetchWorker running for linkId=$linkId")
            val success = linkRepository.refreshLinkMetadata(linkId, forceRefresh = forceRefresh)
            if (success || runAttemptCount >= 2) Result.success() else Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VedLinkMeta", "MetadataFetchWorker error for linkId=$linkId: ${e.message}")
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
