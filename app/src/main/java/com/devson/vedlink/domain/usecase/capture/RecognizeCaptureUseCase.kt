package com.devson.vedlink.domain.usecase.capture

import com.devson.vedlink.domain.model.capture.CaptureType
import com.devson.vedlink.domain.model.capture.RecognizedCapture
import com.devson.vedlink.domain.util.LinkExtractor
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecognizeCaptureUseCase @Inject constructor(
    private val classifyInputUseCase: ClassifyInputUseCase
) {
    // Secondary constructor for backward compatibility with test fakes
    constructor(linkExtractor: LinkExtractor) : this(ClassifyInputUseCase(linkExtractor))

    operator fun invoke(
        rawText: String,
        sharedTitle: String? = null,
        mediaUris: List<String> = emptyList()
    ): RecognizedCapture {
        val trimmed = rawText.trim()

        if (trimmed.isBlank() && mediaUris.isNotEmpty()) {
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

        val classification = classifyInputUseCase(
            rawText = rawText,
            subject = sharedTitle,
            mediaUris = mediaUris
        )

        return when (classification) {
            is InputClassification.PureUrl -> RecognizedCapture(
                rawInput = rawText,
                type = CaptureType.SINGLE_URL,
                urls = listOf(classification.url),
                primaryUrl = classification.url,
                contextText = "",
                sharedTitle = classification.automatedTitle,
                mediaUris = mediaUris
            )
            is InputClassification.UrlWithText -> RecognizedCapture(
                rawInput = rawText,
                type = CaptureType.TEXT_AND_URL,
                urls = listOf(classification.url),
                primaryUrl = classification.url,
                contextText = classification.userNotes,
                sharedTitle = classification.suggestedTitle,
                mediaUris = mediaUris
            )
            is InputClassification.PlainText -> RecognizedCapture(
                rawInput = rawText,
                type = CaptureType.PLAIN_TEXT,
                contextText = classification.content,
                sharedTitle = classification.suggestedTitle,
                mediaUris = mediaUris
            )
            is InputClassification.MultipleUrls -> RecognizedCapture(
                rawInput = rawText,
                type = CaptureType.MULTIPLE_URLS,
                urls = classification.urls,
                primaryUrl = classification.urls.firstOrNull(),
                contextText = classification.remainingText,
                sharedTitle = classification.suggestedTitle,
                mediaUris = mediaUris
            )
            is InputClassification.Empty -> {
                if (mediaUris.isNotEmpty()) {
                    RecognizedCapture(
                        rawInput = rawText,
                        type = CaptureType.MEDIA_URI,
                        mediaUris = mediaUris,
                        sharedTitle = sharedTitle
                    )
                } else {
                    RecognizedCapture(
                        rawInput = "",
                        type = CaptureType.EMPTY,
                        sharedTitle = sharedTitle
                    )
                }
            }
        }
    }
}
