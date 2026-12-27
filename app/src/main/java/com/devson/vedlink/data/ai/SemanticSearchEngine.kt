package com.devson.vedlink.data.ai

import android.content.Context
import androidx.appsearch.annotation.Document
import androidx.appsearch.app.AppSearchSchema
import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.EmbeddingVector as AppSearchEmbeddingVector
import androidx.appsearch.app.GetByDocumentIdRequest
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.RemoveByDocumentIdRequest
import androidx.appsearch.app.SearchSpec
import androidx.appsearch.app.SetSchemaRequest
import androidx.appsearch.localstorage.LocalStorage
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.preferences.AppPreferences
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.embedding.Content
import com.google.mlkit.genai.embedding.EmbeddingGeneration
import com.google.mlkit.genai.embedding.EmbeddingModel
import com.google.mlkit.genai.embedding.EmbeddingRequest
import com.google.mlkit.genai.embedding.TaskConfig
import com.google.mlkit.genai.embedding.TextPart
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Document
data class IndexedLinkDocument(
    @Document.Namespace val namespace: String = NAMESPACE,
    @Document.Id val id: String,
    @Document.StringProperty val title: String,
    @Document.StringProperty val domain: String,
    @Document.EmbeddingProperty(
        indexingType = AppSearchSchema.EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY
    )
    val embedding: AppSearchEmbeddingVector
) {
    companion object {
        const val NAMESPACE = "vedlink_links"
    }
}

@Singleton
class SemanticSearchEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences
) {
    private var activeModel: EmbeddingModel? = null
    private var resolvedDimension: Int? = null
    private var resolvedSignature: String? = null
    private var appSearchSession: AppSearchSession? = null

    private suspend fun getOrCreateSession(): AppSearchSession? = withContext(Dispatchers.IO) {
        appSearchSession?.let { return@withContext it }
        try {
            val session = LocalStorage.createSearchSessionAsync(
                LocalStorage.SearchContext.Builder(context, DB_NAME).build()
            ).await()
            val schemaRequest = SetSchemaRequest.Builder()
                .addDocumentClasses(IndexedLinkDocument::class.java)
                .build()
            session.setSchemaAsync(schemaRequest).await()
            appSearchSession = session
            session
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun resolveModel(): EmbeddingModel? = withContext(Dispatchers.IO) {
        activeModel?.let { return@withContext it }
        try {
            val preferred = EmbeddingGeneration.getEmbeddingModels("embedding_gemma_v2")
            val candidates = preferred.ifEmpty {
                EmbeddingGeneration.getEmbeddingModels()
            }
            val selected = candidates.firstOrNull() ?: return@withContext null
            candidates.drop(1).forEach { unused -> runCatching { unused.close() } }

            val metadata = runCatching { selected.getMetadata() }.getOrNull()
            val signature = runCatching { selected.getModelSignature() }.getOrNull()
                ?: "default_embedding"

            resolvedDimension = metadata?.dimension?.takeIf { it > 0 }
            resolvedSignature = signature
            activeModel = selected
            selected
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun checkAvailability(): AiFeatureState = withContext(Dispatchers.IO) {
        try {
            val model = resolveModel() ?: return@withContext AiFeatureState.Unavailable
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> AiFeatureState.Available
                FeatureStatus.DOWNLOADABLE -> AiFeatureState.Downloadable
                FeatureStatus.DOWNLOADING -> AiFeatureState.Downloading(0L)
                else -> AiFeatureState.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            AiFeatureState.Unavailable
        }
    }

    suspend fun ensureModelReady(): Boolean = withContext(Dispatchers.IO) {
        try {
            val model = resolveModel() ?: return@withContext false
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> {
                    runCatching { model.warmup() }
                    syncConfigIfChanged()
                    true
                }
                FeatureStatus.DOWNLOADABLE -> {
                    var completed = false
                    model.download().collect { status ->
                        when (status) {
                            is DownloadStatus.DownloadCompleted -> completed = true
                            is DownloadStatus.DownloadFailed -> completed = false
                            else -> Unit
                        }
                    }
                    if (completed) {
                        runCatching { model.warmup() }
                        syncConfigIfChanged()
                    }
                    completed
                }
                else -> false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun hasConfigChanged(): Boolean {
        resolveModel() ?: return false
        val savedSig = appPreferences.semanticModelSignature.first()
        val savedDim = appPreferences.semanticOutputDimension.first()
        return savedSig != resolvedSignature || savedDim != resolvedDimension
    }

    private suspend fun syncConfigIfChanged() {
        appPreferences.setSemanticIndexConfig(resolvedSignature, resolvedDimension)
    }

    private suspend fun generateVector(
        text: String,
        taskConfig: TaskConfig
    ): AppSearchEmbeddingVector? = withContext(Dispatchers.IO) {
        val model = resolveModel() ?: return@withContext null
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext null

        try {
            val tokenLimit = runCatching { model.getTokenLimit() }.getOrDefault(512)
            val maxChars = (tokenLimit * 4).coerceAtLeast(128)
            val boundedText = if (trimmed.length > maxChars) trimmed.take(maxChars) else trimmed

            val request = EmbeddingRequest(
                content = Content(listOf(TextPart(boundedText))),
                taskConfig = taskConfig
            )
            val result = model.generateEmbedding(request)
            val floats = result.embedding.vector
            if (floats.isEmpty()) return@withContext null
            AppSearchEmbeddingVector(floats, result.modelSignature.ifBlank { resolvedSignature ?: "embedding" })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun indexLink(link: LinkEntity, tags: List<String>): Boolean = withContext(Dispatchers.IO) {
        try {
            val session = getOrCreateSession() ?: return@withContext false
            val text = listOfNotNull(
                link.title?.takeIf { it.isNotBlank() },
                link.description?.takeIf { it.isNotBlank() },
                link.domain?.takeIf { it.isNotBlank() },
                tags.takeIf { it.isNotEmpty() }?.joinToString(", "),
                link.personalNote?.takeIf { it.isNotBlank() }
            ).joinToString(". ")

            if (text.isBlank()) return@withContext false
            val vector = generateVector(
                text = text,
                taskConfig = TaskConfig.RetrievalDocument(link.title.orEmpty())
            ) ?: return@withContext false

            val doc = IndexedLinkDocument(
                id = link.id.toString(),
                title = link.title.orEmpty(),
                domain = link.domain.orEmpty(),
                embedding = vector
            )
            val request = PutDocumentsRequest.Builder().addDocuments(doc).build()
            val result = session.putAsync(request).await()
            result.isSuccess
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun isLinkIndexed(linkId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val session = getOrCreateSession() ?: return@withContext false
            val req = GetByDocumentIdRequest.Builder(IndexedLinkDocument.NAMESPACE)
                .addIds(linkId.toString())
                .build()
            val res = session.getByDocumentIdAsync(req).await()
            res.successes.containsKey(linkId.toString())
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun removeLink(linkId: Long) = withContext(Dispatchers.IO) {
        removeLinks(listOf(linkId))
    }

    suspend fun removeLinks(linkIds: List<Long>) = withContext(Dispatchers.IO) {
        if (linkIds.isEmpty()) return@withContext
        try {
            val session = getOrCreateSession() ?: return@withContext
            val req = RemoveByDocumentIdRequest.Builder(IndexedLinkDocument.NAMESPACE)
                .addIds(linkIds.map { it.toString() })
                .build()
            session.removeAsync(req).await()
        } catch (_: Throwable) {
            // Safe fallback
        }
    }

    suspend fun clearIndex() = withContext(Dispatchers.IO) {
        try {
            val session = getOrCreateSession() ?: return@withContext
            val spec = SearchSpec.Builder()
                .addFilterNamespaces(IndexedLinkDocument.NAMESPACE)
                .build()
            session.removeAsync("", spec).await()
            appPreferences.setSemanticIndexedCount(0)
        } catch (_: Throwable) {
            // Safe fallback
        }
    }

    suspend fun searchByMeaning(query: String, limit: Int = 20): List<Long> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 3) return@withContext emptyList()
        try {
            val session = getOrCreateSession() ?: return@withContext emptyList()
            val queryVector = generateVector(
                text = trimmed,
                taskConfig = TaskConfig.RetrievalQuery()
            ) ?: return@withContext emptyList()

            val searchSpec = SearchSpec.Builder()
                .addFilterNamespaces(IndexedLinkDocument.NAMESPACE)
                .setListFilterQueryLanguageEnabled(true)
                .setDefaultEmbeddingSearchMetricType(SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_COSINE)
                .addEmbeddingParameters(queryVector)
                .setRankingStrategy("this.matchedSemanticScores(getEmbeddingParameter(0))")
                .setOrder(SearchSpec.ORDER_DESCENDING)
                .setResultCountPerPage(limit)
                .build()

            val results = session.search("semanticSearch(getEmbeddingParameter(0), $MIN_SIMILARITY_SCORE)", searchSpec)
            val page = results.nextPageAsync.await()
            val matchedIds = page.mapNotNull { it.genericDocument.id.toLongOrNull() }
            results.close()
            matchedIds
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun close() {
        runCatching { activeModel?.close() }
        activeModel = null
        runCatching { appSearchSession?.close() }
        appSearchSession = null
    }

    private companion object {
        const val DB_NAME = "vedlink_semantic_db"
        const val MIN_SIMILARITY_SCORE = 0.35
    }
}
