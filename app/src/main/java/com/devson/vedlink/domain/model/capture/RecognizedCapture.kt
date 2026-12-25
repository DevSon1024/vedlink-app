package com.devson.vedlink.domain.model.capture

import androidx.compose.runtime.Immutable

/**
 * High-level classification of captured content.
 */
enum class CaptureType {
    SINGLE_URL,
    TEXT_AND_URL,
    MULTIPLE_URLS,
    PLAIN_TEXT,
    MEDIA_URI,
    EMPTY
}

/**
 * Domain model representing parsed and recognized capture data from
 * URLs, text, clipboard, or Android share intents.
 */
@Immutable
data class RecognizedCapture(
    val rawInput: String,
    val type: CaptureType,
    val urls: List<String> = emptyList(),
    val primaryUrl: String? = null,
    val contextText: String = "",
    val sharedTitle: String? = null,
    val mediaUris: List<String> = emptyList()
) {
    val hasUrls: Boolean
        get() = urls.isNotEmpty()

    val isMultipleUrls: Boolean
        get() = urls.size > 1

    val isNoteOnly: Boolean
        get() = type == CaptureType.PLAIN_TEXT && urls.isEmpty()

    val isPureUrl: Boolean
        get() = type == CaptureType.SINGLE_URL && contextText.isBlank()

    val isUrlWithText: Boolean
        get() = type == CaptureType.TEXT_AND_URL
}
