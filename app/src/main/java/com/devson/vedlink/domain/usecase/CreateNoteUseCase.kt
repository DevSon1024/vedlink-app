package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.repository.NoteRepository
import javax.inject.Inject

class CreateNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(
        title: String,
        content: String,
        colorHex: Int? = null,
        folderId: Int? = null,
        isPinned: Boolean = false,
        checklistItems: List<String> = emptyList()
    ): Result<Note> {
        return try {
            val now = System.currentTimeMillis()
            val note = Note(
                title = title.trim(),
                content = content.trim(),
                colorHex = colorHex,
                folderId = folderId,
                isPinned = isPinned,
                isArchived = false,
                createdAt = now,
                updatedAt = now
            )
            val id = repository.insertNote(note)
            val createdNote = note.copy(id = id)

            if (checklistItems.isNotEmpty()) {
                val items = checklistItems.mapIndexed { index, text ->
                    ChecklistItem(
                        noteId = id,
                        text = text.trim(),
                        isCompleted = false,
                        position = index,
                        createdAt = now,
                        updatedAt = now
                    )
                }
                repository.insertChecklistItems(items)
            }

            Result.success(createdNote)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
