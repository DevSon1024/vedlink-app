package com.devson.vedlink.domain.usecase.capture

import com.devson.vedlink.domain.model.capture.CaptureType
import com.devson.vedlink.domain.model.capture.RecognizedCapture
import com.devson.vedlink.domain.util.LinkExtractor
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecognizeCaptureUseCase @Inject constructor(
    private val linkExtractor: LinkExtractor
) {
    operator fun invoke(
        rawText: String,
        sharedTitle: String? = null,
        mediaUris: List<String> = emptyList()
    ): RecognizedCapture {
        val trimmed = rawText.trim()

        if (mediaUris.isNotEmpty() && trimmed.isBlank()) {
            return RecognizedCapture(
                rawInput = rawText,
                type = CaptureType.MEDIA_URI,
                mediaUris = mediaUris,
                sharedTitle = sharedTitle
            )
        }

        if (trimmed.isBlank() && mediaUris.isEmpty()) {
            return RecognizedCapture(
                rawInput = "",
                type = CaptureType.EMPTY,
                sharedTitle = sharedTitle
            )
        }

        val extractedUrls = linkExtractor.extractUrls(trimmed)

        return when {
            extractedUrls.isEmpty() -> {
                // No URLs detected: plain text note
                val lines = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
                val firstLine = lines.firstOrNull() ?: ""
                val suggestedTitle = when {
                    !sharedTitle.isNullOrBlank() -> sharedTitle.trim()
                    firstLine.length <= 60 && lines.size > 1 -> firstLine
                    firstLine.length <= 60 -> firstLine
                    else -> firstLine.take(50).trimEnd() + "..."
                }

                RecognizedCapture(
                    rawInput = rawText,
                    type = CaptureType.PLAIN_TEXT,
                    contextText = trimmed,
                    sharedTitle = suggestedTitle,
                    mediaUris = mediaUris
                )
            }
            extractedUrls.size == 1 -> {
                val singleUrl = extractedUrls[0]
                val urlWithoutScheme = singleUrl.removePrefix("https://").removePrefix("http://")

                val remaining = trimmed
                    .replace(singleUrl, "", ignoreCase = true)
                    .replace(urlWithoutScheme, "", ignoreCase = true)
                    .trim()

                val type = if (remaining.isBlank()) CaptureType.SINGLE_URL else CaptureType.TEXT_AND_URL

                RecognizedCapture(
                    rawInput = rawText,
                    type = type,
                    urls = listOf(singleUrl),
                    primaryUrl = singleUrl,
                    contextText = remaining,
                    sharedTitle = sharedTitle?.takeIf { !it.startsWith("http") },
                    mediaUris = mediaUris
                )
            }
            else -> {
                // Multiple URLs detected
                var remaining = trimmed
                extractedUrls.forEach { u ->
                    val noScheme = u.removePrefix("https://").removePrefix("http://")
                    remaining = remaining.replace(u, "", ignoreCase = true).replace(noScheme, "", ignoreCase = true)
                }

                RecognizedCapture(
                    rawInput = rawText,
                    type = CaptureType.MULTIPLE_URLS,
                    urls = extractedUrls,
                    primaryUrl = extractedUrls.firstOrNull(),
                    contextText = remaining.trim(),
                    sharedTitle = sharedTitle?.takeIf { !it.startsWith("http") },
                    mediaUris = mediaUris
                )
            }
        }
    }
}
