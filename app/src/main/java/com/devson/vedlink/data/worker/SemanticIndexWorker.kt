package com.devson.vedlink.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.devson.vedlink.data.ai.SemanticSearchEngine
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.TagRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@HiltWorker
class SemanticIndexWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val appPreferences: AppPreferences,
    private val linkRepository: LinkRepository,
    private val tagRepository: TagRepository,
    private val semanticSearchEngine: SemanticSearchEngine
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val enabled = appPreferences.semanticSearchEnabled.first()
            if (!enabled) return@withContext Result.success()

            val ready = semanticSearchEngine.ensureModelReady()
            if (!ready) return@withContext Result.success()

            val rebuild = inputData.getBoolean(KEY_REBUILD, false) ||
                semanticSearchEngine.hasConfigChanged()
            if (rebuild) {
                semanticSearchEngine.clearIndex()
            }

            val allLinks = linkRepository.getAllLinks().first()
            val allTags = tagRepository.getAllTags().first().associate { it.id to it.name }
            val crossRefs = tagRepository.getAllLinkTagCrossRefs().first()
            val tagsByLinkId = crossRefs.groupBy(
                keySelector = { it.linkId },
                valueTransform = { allTags[it.tagId] }
            ).mapValues { (_, list) -> list.filterNotNull() }

            var indexedCount = 0
            allLinks.chunked(BATCH_SIZE).forEach { batch ->
                batch.forEach { link ->
                    val alreadyIndexed = !rebuild && semanticSearchEngine.isLinkIndexed(link.id)
                    if (alreadyIndexed) {
                        indexedCount++
                    } else if (semanticSearchEngine.indexLink(link, tagsByLinkId[link.id].orEmpty())) {
                        indexedCount++
                    }
                }
                appPreferences.setSemanticIndexedCount(indexedCount)
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Result.success()
        }
    }

    companion object {
        const val WORK_NAME = "vedlink_semantic_index"
        const val KEY_REBUILD = "rebuild"
        private const val BATCH_SIZE = 10
    }
}
