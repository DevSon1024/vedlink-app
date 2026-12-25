package com.devson.vedlink.domain.usecase.capture

import com.devson.vedlink.domain.util.LinkExtractor
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result of centralized input classification.
 */
sealed class InputClassification {
    /**
     * Case A: Pure URL.
     * Exactly one valid URL in input, with optional whitespace or wrapping delimiters.
     * No user-authored text.
     */
    data class PureUrl(
        val url: String,
        val originalInput: String,
        val automatedTitle: String? = null
    ) : InputClassification()

    /**
     * Case B: URL with additional meaningful user-authored text.
     * Preserves all user content.
     */
    data class UrlWithText(
        val url: String,
        val fullContent: String,
        val userNotes: String,
        val suggestedTitle: String? = null
    ) : InputClassification()

    /**
     * Case C: Plain text. No valid URL detected.
     */
    data class PlainText(
        val content: String,
        val suggestedTitle: String? = null
    ) : InputClassification()

    /**
     * Multiple URLs detected in input.
     */
    data class MultipleUrls(
        val urls: List<String>,
        val fullContent: String,
        val remainingText: String,
        val suggestedTitle: String? = null
    ) : InputClassification()

    /**
     * Empty or blank input.
     */
    object Empty : InputClassification()
}

/**
 * Centralized intelligent input classification component for VedLink.
 *
 * Rules:
 * - Trims unnecessary leading and trailing whitespace.
 * - Accurately detects valid URLs using [LinkExtractor].
 * - Distinguishes actual user-authored text from URL wrapping/formatting delimiters (<>, (), [], {}, "", '', ``, etc.).
 * - Inspects Android EXTRA_TEXT and EXTRA_SUBJECT: browser/app automated source metadata
 *   (such as page title in EXTRA_SUBJECT) does not convert a pure URL share into a note.
 * - Preserves all user-authored text without discarding context.
 */
@Singleton
class ClassifyInputUseCase @Inject constructor(
    private val linkExtractor: LinkExtractor
) {
    operator fun invoke(
        rawText: String?,
        subject: String? = null,
        mediaUris: List<String> = emptyList()
    ): InputClassification {
        val trimmed = (rawText ?: "").trim()
        val trimmedSubject = subject?.trim()?.takeIf { it.isNotBlank() }

        // If rawText is blank, fallback to checking if subject has content
        val effectiveText = if (trimmed.isBlank() && !trimmedSubject.isNullOrBlank()) {
            trimmedSubject
        } else {
            trimmed
        }

        if (effectiveText.isBlank() && mediaUris.isEmpty()) {
            return InputClassification.Empty
        }

        val extractedUrls = linkExtractor.extractUrls(effectiveText)

        return when {
            extractedUrls.isEmpty() -> {
                // No URLs detected: Case C: Plain text
                val lines = effectiveText.lines().map { it.trim() }.filter { it.isNotBlank() }
                val firstLine = lines.firstOrNull() ?: ""
                val suggestedTitle = when {
                    trimmedSubject != null && !trimmedSubject.startsWith("http", ignoreCase = true) -> trimmedSubject
                    firstLine.length <= 60 -> firstLine
                    else -> firstLine.take(50).trimEnd() + "..."
                }

                InputClassification.PlainText(
                    content = effectiveText,
                    suggestedTitle = suggestedTitle
                )
            }
            extractedUrls.size == 1 -> {
                val singleUrl = extractedUrls[0]
                val (hasMeaningfulText, remainingNotes) = checkMeaningfulExtraText(effectiveText, singleUrl)

                if (!hasMeaningfulText) {
                    // Case A: Pure URL
                    // Automated subject (e.g. Chrome/YouTube title in EXTRA_SUBJECT) is passed as metadata,
                    // but does NOT trigger note creation.
                    val automatedTitle = if (trimmedSubject != null && !trimmedSubject.startsWith("http", ignoreCase = true)) {
                        trimmedSubject
                    } else null

                    InputClassification.PureUrl(
                        url = singleUrl,
                        originalInput = rawText ?: singleUrl,
                        automatedTitle = automatedTitle
                    )
                } else {
                    // Case B: URL with additional meaningful text
                    val lines = remainingNotes.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val firstLine = lines.firstOrNull() ?: ""
                    val suggestedTitle = when {
                        trimmedSubject != null && !trimmedSubject.startsWith("http", ignoreCase = true) -> trimmedSubject
                        firstLine.length <= 60 && firstLine.isNotBlank() -> firstLine
                        firstLine.isNotBlank() -> firstLine.take(50).trimEnd() + "..."
                        else -> null
                    }

                    InputClassification.UrlWithText(
                        url = singleUrl,
                        fullContent = rawText?.trim() ?: effectiveText,
                        userNotes = remainingNotes,
                        suggestedTitle = suggestedTitle
                    )
                }
            }
            else -> {
                // Multiple URLs detected
                var remaining = effectiveText
                extractedUrls.forEach { u ->
                    remaining = removeUrlOccurrences(remaining, u)
                }

                val lines = remaining.lines().map { it.trim() }.filter { it.isNotBlank() }
                val firstLine = lines.firstOrNull() ?: ""
                val suggestedTitle = when {
                    trimmedSubject != null && !trimmedSubject.startsWith("http", ignoreCase = true) -> trimmedSubject
                    firstLine.length <= 60 && firstLine.isNotBlank() -> firstLine
                    firstLine.isNotBlank() -> firstLine.take(50).trimEnd() + "..."
                    else -> null
                }

                InputClassification.MultipleUrls(
                    urls = extractedUrls,
                    fullContent = rawText?.trim() ?: effectiveText,
                    remainingText = remaining.trim(),
                    suggestedTitle = suggestedTitle
                )
            }
        }
    }

    private fun checkMeaningfulExtraText(text: String, url: String): Pair<Boolean, String> {
        val remaining = removeUrlOccurrences(text, url).trim()

        // Filter out whitespace and common URL formatting delimiters/punctuation:
        // <>, (), [], {}, "", '', ``, punctuation like ., ,, ;, :, -, _, /, \, |, *, ~
        val meaningfulChars = remaining.filter { ch ->
            !ch.isWhitespace() && ch !in "<>()[]{}\"'`“”‘’.,;:!?-_/\\|*~"
        }

        // True if there is actual meaningful content (e.g. letters, digits)
        val isMeaningful = meaningfulChars.isNotBlank()
        return Pair(isMeaningful, remaining)
    }

    private fun removeUrlOccurrences(text: String, url: String): String {
        val withoutScheme = url.removePrefix("https://").removePrefix("http://")
        val withWww = if (!withoutScheme.startsWith("www.")) "www.$withoutScheme" else withoutScheme
        val noWww = withoutScheme.removePrefix("www.")

        var result = text
        val variants = listOf(
            url,
            url.removeSuffix("/"),
            withoutScheme,
            withoutScheme.removeSuffix("/"),
            withWww,
            withWww.removeSuffix("/"),
            noWww,
            noWww.removeSuffix("/")
        ).distinct()

        for (variant in variants) {
            if (variant.isNotBlank()) {
                result = result.replace(variant, "", ignoreCase = true)
            }
        }
        return result
    }
}
