package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.repository.NoteRepository
import javax.inject.Inject

class UpdateNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(note: Note): Result<Unit> {
        return try {
            val updated = note.copy(updatedAt = System.currentTimeMillis())
            repository.updateNote(updated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun togglePin(id: Long, isPinned: Boolean): Result<Unit> {
        return try {
            repository.togglePin(id, isPinned)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleArchive(id: Long, isArchived: Boolean): Result<Unit> {
        return try {
            repository.toggleArchive(id, isArchived)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
