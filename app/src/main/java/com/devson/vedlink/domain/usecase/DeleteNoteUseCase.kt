package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.repository.NoteRepository
import javax.inject.Inject

class DeleteNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(id: Long, softDelete: Boolean = true): Result<Unit> {
        return try {
            if (softDelete) {
                repository.softDeleteNote(id)
            } else {
                repository.deleteNoteById(id)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
