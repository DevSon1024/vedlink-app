package com.devson.vedlink.domain.usecase

import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetNotesUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    operator fun invoke(folderId: Int? = null): Flow<List<Note>> {
        return repository.getNotesByFolder(folderId)
    }

    fun getAllNotes(): Flow<List<Note>> = repository.getAllNotes()

    fun getArchivedNotes(): Flow<List<Note>> = repository.getArchivedNotes()

    fun searchNotes(query: String): Flow<List<Note>> = repository.searchNotes(query)
}
