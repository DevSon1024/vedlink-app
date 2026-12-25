package com.devson.vedlink.domain.usecase

import android.util.Patterns
import com.devson.vedlink.data.network.normalizer.UrlNormalizer
import com.devson.vedlink.data.worker.WorkManagerHelper
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.MetadataState
import com.devson.vedlink.domain.model.SaveResult
import com.devson.vedlink.domain.model.SaveStatus
import com.devson.vedlink.domain.model.WebsiteProvider
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.util.LinkExtractor
import java.net.URI
import javax.inject.Inject

class SaveLinkUseCase @Inject constructor(
    private val repository: LinkRepository,
    private val urlNormalizer: UrlNormalizer,
    private val workManagerHelper: WorkManagerHelper,
    private val linkExtractor: LinkExtractor
) {
    suspend operator fun invoke(
        url: String,
        checkDuplicate: Boolean = false,
        title: String? = null,
        description: String? = null,
        imageUrl: String? = null,
        folderId: Int? = null,
        tags: List<String> = emptyList(),
        noteTitle: String? = null,
        noteBodyMarkdown: String? = null,
        isPinned: Boolean = false,
        accentColorHex: Int? = null,
        readingTimeMinutes: Int? = null,
        allowDuplicate: Boolean = false,
        updateExistingIfDuplicate: Boolean = false
    ): Result<SaveResult> {
        return try {
            val rawInput = url.trim()

            // Smart URL extraction using LinkExtractor to support rich notes containing both thoughts and links
            val extractedUrls = linkExtractor.extractUrls(rawInput)
            val extractedUrl = extractedUrls.firstOrNull() ?: rawInput

            // Preserve remaining text (or full text) in noteBodyMarkdown if not explicitly provided
            var finalNoteBody = noteBodyMarkdown
            if (finalNoteBody.isNullOrBlank() && extractedUrls.isNotEmpty()) {
                val urlWithoutScheme = extractedUrl.removePrefix("https://").removePrefix("http://")
                val isJustUrl = rawInput.equals(extractedUrl, ignoreCase = true) ||
                        rawInput.equals(urlWithoutScheme, ignoreCase = true)
                if (!isJustUrl) {
                    val remaining = rawInput
                        .replace(extractedUrl, "", ignoreCase = true)
                        .replace(urlWithoutScheme, "", ignoreCase = true)
                        .trim()
                    finalNoteBody = remaining.ifBlank { rawInput }
                }
            }

            val trimmedUrl = extractedUrl.trim()
            if (!isValidUrl(trimmedUrl)) {
                return Result.failure(IllegalArgumentException("Invalid URL format"))
            }

            // Normalize URL to get canonical representation
            val canonicalUrl = urlNormalizer.normalize(trimmedUrl)
            val canonicalWithoutSlash = canonicalUrl.removeSuffix("/")
            val trimmedWithoutSlash = trimmedUrl.removeSuffix("/")

            // Duplicate detection check at both original and canonical levels
            val existingLink = repository.getLinkByCanonicalUrl(canonicalUrl)
                ?: repository.getLinkByCanonicalUrl(canonicalWithoutSlash)
                ?: repository.getLinkByUrl(trimmedUrl)
                ?: repository.getLinkByUrl(trimmedWithoutSlash)

            if (existingLink != null) {
                if (updateExistingIfDuplicate) {
                    val updatedNoteBody = when {
                        !finalNoteBody.isNullOrBlank() && !existingLink.noteBodyMarkdown.isNullOrBlank() ->
                            "${existingLink.noteBodyMarkdown}\n\n$finalNoteBody"
                        !finalNoteBody.isNullOrBlank() -> finalNoteBody
                        else -> existingLink.noteBodyMarkdown
                    }
                    val updatedTags = (existingLink.tags + tags).distinct()
                    val updated = existingLink.copy(
                        title = title ?: existingLink.title,
                        description = description ?: existingLink.description,
                        imageUrl = imageUrl ?: existingLink.imageUrl,
                        folderId = folderId ?: existingLink.folderId,
                        tags = updatedTags,
                        noteTitle = noteTitle ?: existingLink.noteTitle,
                        noteBodyMarkdown = updatedNoteBody,
                        isPinned = isPinned || existingLink.isPinned,
                        updatedAt = System.currentTimeMillis()
                    )
                    repository.updateLink(updated)
                    if (updated.metadataState != MetadataState.COMPLETED) {
                        workManagerHelper.enqueueMetadataFetch(trimmedUrl, existingLink.id)
                    }
                    return Result.success(
                        SaveResult(
                            linkId = existingLink.id.toLong(),
                            status = SaveStatus.UPDATED_EXISTING,
                            existingLink = updated
                        )
                    )
                } else if (!allowDuplicate) {
                    return Result.success(
                        SaveResult(
                            linkId = existingLink.id.toLong(),
                            status = SaveStatus.ALREADY_EXISTS,
                            existingLink = existingLink
                        )
                    )
                }
            }

            val domain = extractDomain(canonicalUrl)
            
            // Build link with rich note fields and QUEUED metadata state
            val link = Link(
                url = trimmedUrl,
                canonicalUrl = canonicalUrl,
                title = title ?: domain,
                description = description,
                imageUrl = imageUrl,
                faviconUrl = null,
                domain = domain,
                provider = WebsiteProvider.GENERIC, // Background worker will classify
                folderId = folderId,
                isFavorite = false,
                isPinned = isPinned,
                isArchived = false,
                isUnread = true,
                notes = finalNoteBody,
                noteTitle = noteTitle,
                noteBodyMarkdown = finalNoteBody,
                accentColorHex = accentColorHex,
                readingTimeMinutes = readingTimeMinutes,
                metadataState = MetadataState.QUEUED,
                tags = tags
            )

            val id = repository.insertLink(link)

            if (id > 0) {
                // Enqueue WorkManager background task for metadata, favicon, and image extraction
                workManagerHelper.enqueueMetadataFetch(trimmedUrl, id.toInt())
            }

            Result.success(
                SaveResult(
                    linkId = id,
                    status = SaveStatus.NEWLY_SAVED
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDomain(url: String): String {
        return try {
            val uri = URI(url)
            uri.host?.removePrefix("www.") ?: url
        } catch (e: Exception) {
            url
        }
    }

    private fun isValidUrl(url: String): Boolean {
        return try {
            val patternMatches = try {
                Patterns.WEB_URL.matcher(url).matches()
            } catch (e: Exception) {
                url.matches(Regex("""https?://[a-zA-Z0-9.\-]+(?::\d+)?(?:[/?#][^\s]*)?"""))
            }
            patternMatches && (url.startsWith("http://") || url.startsWith("https://"))
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Checks if a URL or text input contains a duplicate that already exists in repository.
     */
    suspend fun checkExistingLink(url: String): Link? {
        return try {
            val rawInput = url.trim()
            val extractedUrls = linkExtractor.extractUrls(rawInput)
            val extractedUrl = extractedUrls.firstOrNull() ?: rawInput
            val trimmedUrl = extractedUrl.trim()
            if (!isValidUrl(trimmedUrl)) return null

            val canonicalUrl = urlNormalizer.normalize(trimmedUrl)
            val canonicalWithoutSlash = canonicalUrl.removeSuffix("/")
            val trimmedWithoutSlash = trimmedUrl.removeSuffix("/")

            repository.getLinkByCanonicalUrl(canonicalUrl)
                ?: repository.getLinkByCanonicalUrl(canonicalWithoutSlash)
                ?: repository.getLinkByUrl(trimmedUrl)
                ?: repository.getLinkByUrl(trimmedWithoutSlash)
        } catch (e: Exception) {
            null
        }
    }
}