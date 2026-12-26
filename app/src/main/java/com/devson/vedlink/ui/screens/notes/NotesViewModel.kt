package com.devson.vedlink.ui.screens.notes

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.vedlink.data.local.entity.NoteEntity
import com.devson.vedlink.data.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@Immutable
data class NoteUiItem(
    val id: Long,
    val title: String,
    val content: String,
    val isPinned: Boolean,
    val formattedDate: String,
    val updatedAt: Long
)

data class NotesUiState(
    val pinnedNotes: List<NoteUiItem> = emptyList(),
    val otherNotes: List<NoteUiItem> = emptyList(),
    val searchQuery: String = "",
    val isGrid: Boolean = true
)

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val isGrid = MutableStateFlow(true)
    private val dateFormatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val notesFlow = searchQuery.flatMapLatest { query ->
        val trimmed = query.trim()
        if (trimmed.isBlank()) noteRepository.getAllNotes()
        else noteRepository.searchNotes(trimmed)
    }

    val uiState: StateFlow<NotesUiState> = combine(
        notesFlow,
        searchQuery,
        isGrid
    ) { entities, query, grid ->
        val mapped = entities.map { it.toUiItem() }
        NotesUiState(
            pinnedNotes = mapped.filter { it.isPinned },
            otherNotes = mapped.filter { !it.isPinned },
            searchQuery = query,
            isGrid = grid
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotesUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleLayout() {
        isGrid.value = !isGrid.value
    }

    fun togglePin(id: Long, current: Boolean) = viewModelScope.launch {
        noteRepository.setPinned(id, !current)
    }

    fun deleteNote(id: Long) = viewModelScope.launch {
        noteRepository.deleteNoteById(id)
    }

    suspend fun getNoteSync(id: Long): NoteEntity? =
        if (id > 0L) noteRepository.getNoteByIdSync(id) else null

    suspend fun saveNote(
        noteId: Long?,
        title: String,
        content: String,
        isPinned: Boolean
    ): Long {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (cleanTitle.isBlank() && cleanContent.isBlank()) {
            if (noteId != null && noteId > 0L) {
                noteRepository.deleteNoteById(noteId)
            }
            return -1L
        }

        val now = System.currentTimeMillis()
        return if (noteId != null && noteId > 0L) {
            val existing = noteRepository.getNoteByIdSync(noteId)
            if (existing != null) {
                noteRepository.updateNote(
                    existing.copy(
                        title = cleanTitle,
                        content = cleanContent,
                        isPinned = isPinned,
                        updatedAt = now
                    )
                )
                existing.id
            } else {
                noteRepository.insertNote(
                    NoteEntity(
                        title = cleanTitle,
                        content = cleanContent,
                        isPinned = isPinned,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        } else {
            noteRepository.insertNote(
                NoteEntity(
                    title = cleanTitle,
                    content = cleanContent,
                    isPinned = isPinned,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    private fun NoteEntity.toUiItem(): NoteUiItem = NoteUiItem(
        id = id,
        title = title.ifBlank { "Untitled" },
        content = content,
        isPinned = isPinned,
        formattedDate = dateFormatter.format(Date(updatedAt)),
        updatedAt = updatedAt
    )
}
