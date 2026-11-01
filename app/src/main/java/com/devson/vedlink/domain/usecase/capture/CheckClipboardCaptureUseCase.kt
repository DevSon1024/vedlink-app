package com.devson.vedlink.domain.usecase.capture

import com.devson.vedlink.domain.model.capture.CaptureType
import com.devson.vedlink.domain.model.capture.RecognizedCapture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction for tracking dismissed clipboard hashes without coupling to Android framework classes.
 */
interface ClipboardPreferenceStore {
    val lastDismissedClipboardHash: Flow<String>
    suspend fun setLastDismissedClipboardHash(hash: String)
}

@Singleton
class CheckClipboardCaptureUseCase @Inject constructor(
    private val recognizeCaptureUseCase: RecognizeCaptureUseCase,
    private val clipboardPrefs: ClipboardPreferenceStore
) {
    /**
     * Inspects clipboard content only when invoked during user interaction / lifecycle event.
     * Returns a RecognizedCapture if content is new and valid, or null if dismissed or empty.
     */
    suspend fun checkClipboard(clipboardText: String?): RecognizedCapture? {
        val raw = clipboardText?.trim() ?: return null
        if (raw.isBlank() || raw.length < 3) return null

        val hash = hashText(raw)
        val lastDismissed = clipboardPrefs.lastDismissedClipboardHash.first()

        if (hash == lastDismissed) {
            return null
        }

        val recognized = recognizeCaptureUseCase(raw)
        if (recognized.type == CaptureType.EMPTY) {
            return null
        }

        return recognized
    }

    /**
     * Dismisses a clipboard prompt so user is not repeatedly badgered.
     */
    suspend fun dismiss(clipboardText: String) {
        val hash = hashText(clipboardText.trim())
        clipboardPrefs.setLastDismissedClipboardHash(hash)
    }

    private fun hashText(text: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }
}
