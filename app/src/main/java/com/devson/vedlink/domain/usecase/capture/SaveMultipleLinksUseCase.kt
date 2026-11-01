package com.devson.vedlink.domain.usecase.capture

import com.devson.vedlink.domain.model.SaveResult
import com.devson.vedlink.domain.model.SaveStatus
import com.devson.vedlink.domain.usecase.SaveLinkUseCase
import javax.inject.Inject
import javax.inject.Singleton

data class BatchSaveResult(
    val totalCount: Int,
    val savedCount: Int,
    val alreadyExistingCount: Int,
    val errorCount: Int,
    val results: Map<String, Result<SaveResult>>
)

@Singleton
class SaveMultipleLinksUseCase @Inject constructor(
    private val saveLinkUseCase: SaveLinkUseCase
) {
    suspend operator fun invoke(
        urls: List<String>,
        folderId: Int? = null,
        tags: List<String> = emptyList(),
        noteContext: String? = null,
        isPinned: Boolean = false,
        allowDuplicates: Boolean = false
    ): BatchSaveResult {
        val resultsMap = mutableMapOf<String, Result<SaveResult>>()
        var newlySaved = 0
        var alreadyExisting = 0
        var errors = 0

        urls.forEach { url ->
            val res = saveLinkUseCase(
                url = url,
                folderId = folderId,
                tags = tags,
                noteBodyMarkdown = noteContext,
                isPinned = isPinned,
                allowDuplicate = allowDuplicates
            )
            resultsMap[url] = res
            res.onSuccess { saveResult ->
                when (saveResult.status) {
                    SaveStatus.NEWLY_SAVED, SaveStatus.UPDATED_EXISTING -> newlySaved++
                    SaveStatus.ALREADY_EXISTS -> alreadyExisting++
                }
            }.onFailure {
                errors++
            }
        }

        return BatchSaveResult(
            totalCount = urls.size,
            savedCount = newlySaved,
            alreadyExistingCount = alreadyExisting,
            errorCount = errors,
            results = resultsMap
        )
    }
}
