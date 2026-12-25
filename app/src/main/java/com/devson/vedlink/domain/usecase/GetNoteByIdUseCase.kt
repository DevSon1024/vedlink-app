package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

data class NoteDetails(
    val note: Note,
    val checklistItems: List<ChecklistItem>,
    val tags: List<Tag>
)

class GetNoteByIdUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(id: Long): Result<NoteDetails> {
        return try {
            val note = repository.getNoteById(id)
                ?: return Result.failure(NoSuchElementException("Note not found with id $id"))
            val checklist = repository.getChecklistItemsSync(id)
            val tags = try {
                repository.getTagsForNote(id).first()
            } catch (e: Exception) {
                emptyList()
            }
            Result.success(NoteDetails(note, checklist, tags))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
