package com.devson.vedlink.data.backup

import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MarkdownExporter @Inject constructor() {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun exportNote(
        note: Note,
        tags: List<Tag> = emptyList(),
        checklists: List<ChecklistItem> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.append("# ").append(note.title.ifBlank { "Untitled Note" }).append("\n\n")

        val dateStr = dateFormat.format(Date(note.createdAt))
        sb.append("*Created: ").append(dateStr)
        if (note.updatedAt > note.createdAt) {
            sb.append(" | Updated: ").append(dateFormat.format(Date(note.updatedAt)))
        }
        sb.append("*\n\n")

        if (tags.isNotEmpty()) {
            sb.append("Tags: ")
            sb.append(tags.joinToString(" ") { "#${it.name}" })
            sb.append("\n\n")
        }

        if (note.content.isNotBlank()) {
            sb.append(note.content.trim()).append("\n\n")
        }

        if (checklists.isNotEmpty()) {
            sb.append("### Checklists\n\n")
            checklists.sortedBy { it.position }.forEach { item ->
                val check = if (item.isCompleted) "[x]" else "[ ]"
                sb.append("- ").append(check).append(" ").append(item.text).append("\n")
            }
            sb.append("\n")
        }

        return sb.toString().trim()
    }

    fun exportNotes(
        notesWithDetails: List<Triple<Note, List<Tag>, List<ChecklistItem>>>
    ): String {
        return notesWithDetails.joinToString("\n\n---\n\n") { (note, tags, checklists) ->
            exportNote(note, tags, checklists)
        }
    }
}
