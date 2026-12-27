package com.devson.vedlink.data.ai

import android.content.Context
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.Summarizer
import com.google.mlkit.genai.summarization.SummarizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AiFeatureState {
    data object Checking : AiFeatureState
    data object Available : AiFeatureState
    data object Downloadable : AiFeatureState
    data class Downloading(val bytesDownloaded: Long) : AiFeatureState
    data object Unavailable : AiFeatureState
}

@Singleton
class OnDeviceSummarizer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var summarizerInstance: Summarizer? = null

    private fun getOrCreateSummarizer(): Summarizer {
        return summarizerInstance ?: synchronized(this) {
            summarizerInstance ?: Summarization.getClient(
                SummarizerOptions.builder(context)
                    .setInputType(SummarizerOptions.InputType.ARTICLE)
                    .setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
                    .setLanguage(SummarizerOptions.Language.ENGLISH)
                    .setLongInputAutoTruncationEnabled(true)
                    .build()
            ).also { summarizerInstance = it }
        }
    }

    suspend fun checkStatus(): AiFeatureState = withContext(Dispatchers.IO) {
        try {
            when (getOrCreateSummarizer().checkFeatureStatus().await()) {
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

    fun downloadModel(): Flow<AiFeatureState> = callbackFlow {
        val summarizer = runCatching { getOrCreateSummarizer() }.getOrNull()
        if (summarizer == null) {
            trySend(AiFeatureState.Unavailable)
            close()
            return@callbackFlow
        }

        trySend(AiFeatureState.Downloading(0L))
        summarizer.downloadFeature(
            object : DownloadCallback {
                override fun onDownloadStarted(bytesToDownload: Long) {
                    trySend(AiFeatureState.Downloading(0L))
                }

                override fun onDownloadProgress(totalBytesDownloaded: Long) {
                    trySend(AiFeatureState.Downloading(totalBytesDownloaded))
                }

                override fun onDownloadCompleted() {
                    trySend(AiFeatureState.Available)
                    close()
                }

                override fun onDownloadFailed(e: GenAiException) {
                    trySend(AiFeatureState.Downloadable)
                    close()
                }
            }
        )
        awaitClose()
    }.flowOn(Dispatchers.IO)

    suspend fun summarizeArticle(articleText: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanText = articleText.trim()
        if (cleanText.length < MIN_ARTICLE_LENGTH) {
            return@withContext Result.failure(
                IllegalArgumentException("Article is already short enough to read directly")
            )
        }
        try {
            val request = SummarizationRequest.builder(cleanText).build()
            val summary = getOrCreateSummarizer().runInference(request).await().summary.trim()
            if (summary.isBlank()) {
                Result.failure(IllegalStateException("Could not generate a summary for this article"))
            } else {
                Result.success(summary)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun close() {
        synchronized(this) {
            runCatching { summarizerInstance?.close() }
            summarizerInstance = null
        }
    }

    private companion object {
        const val MIN_ARTICLE_LENGTH = 400
    }
}
