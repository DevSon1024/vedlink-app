package com.devson.vedlink.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val workManager: WorkManager by lazy {
        WorkManager.getInstance(context)
    }

    fun enqueueMetadataFetch(linkId: Long, url: String, forceRefresh: Boolean = false) {
        val inputData = Data.Builder()
            .putLong(MetadataFetchWorker.KEY_LINK_ID, linkId)
            .putString(MetadataFetchWorker.KEY_URL, url)
            .putBoolean(MetadataFetchWorker.KEY_FORCE_REFRESH, forceRefresh)
            .build()

        val request = OneTimeWorkRequestBuilder<MetadataFetchWorker>()
            .setInputData(inputData)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            "${MetadataFetchWorker.WORK_NAME}_$linkId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelMetadataFetch(linkId: Long) {
        workManager.cancelUniqueWork("${MetadataFetchWorker.WORK_NAME}_$linkId")
    }

    fun enqueueSemanticIndex(rebuild: Boolean = false) {
        val inputData = Data.Builder()
            .putBoolean(SemanticIndexWorker.KEY_REBUILD, rebuild)
            .build()

        val request = OneTimeWorkRequestBuilder<SemanticIndexWorker>()
            .setInputData(inputData)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            SemanticIndexWorker.WORK_NAME,
            if (rebuild) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }
}
