package com.devson.vedlink.data.backup

import androidx.room.withTransaction
import com.devson.vedlink.data.local.database.VedLinkDatabase
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.local.entity.NoteEntity
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.NoteRepository
import com.devson.vedlink.data.repository.TagRepository
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class BackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val folders: List<FolderBackup> = emptyList(),
    val links: List<LinkBackup> = emptyList(),
    val notes: List<NoteBackup> = emptyList()
)

data class FolderBackup(
    val name: String,
    val colorHex: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class LinkBackup(
    val url: String,
    val originalUrl: String? = null,
    val title: String? = null,
    val description: String? = null,
    val domain: String? = null,
    val previewImageUrl: String? = null,
    val faviconUrl: String? = null,
    val personalNote: String? = null,
    val folderName: String? = null,
    val isFavorite: Boolean = false,
    val isRead: Boolean = false,
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class NoteBackup(
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Singleton
class BackupManager @Inject constructor(
    private val database: VedLinkDatabase,
    private val linkRepository: LinkRepository,
    private val folderRepository: FolderRepository,
    private val tagRepository: TagRepository,
    private val noteRepository: NoteRepository,
    private val bookmarkHtmlParser: BookmarkHtmlParser,
    private val urlSanitizer: UrlSanitizer
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun exportJson(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val folders = folderRepository.getAllFolders().first()
            val folderNamesById = folders.associate { it.id to it.name }
            val links = linkRepository.getAllLinks().first()
            val notes = noteRepository.getAllNotes().first()

            val linkBackups = links.map { link ->
                val tags = tagRepository.getTagsForLink(link.id).first().map { it.name }
                LinkBackup(
                    url = link.url,
                    originalUrl = link.originalUrl,
                    title = link.title,
                    description = link.description,
                    domain = link.domain,
                    previewImageUrl = link.previewImageUrl,
                    faviconUrl = link.faviconUrl,
                    personalNote = link.personalNote,
                    folderName = link.folderId?.let { folderNamesById[it] },
                    isFavorite = link.isFavorite,
                    isRead = link.isRead,
                    tags = tags,
                    createdAt = link.createdAt
                )
            }

            val payload = BackupPayload(
                folders = folders.map { FolderBackup(it.name, it.colorHex, it.createdAt) },
                links = linkBackups,
                notes = notes.map { NoteBackup(it.title, it.content, it.isPinned, it.createdAt, it.updatedAt) }
            )

            outputStream.bufferedWriter().use { writer ->
                writer.write(gson.toJson(payload))
            }
            links.size + notes.size
        }
    }

    suspend fun importJson(inputStream: InputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = inputStream.bufferedReader().use { it.readText() }
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("Invalid backup file")

            var importedCount = 0
            database.withTransaction {
                val existingFolders = folderRepository.getAllFolders().first()
                    .associateBy { it.name.lowercase() }.toMutableMap()

                payload.folders.forEach { fb ->
                    if (fb.name.isNotBlank() && !existingFolders.containsKey(fb.name.lowercase())) {
                        val id = folderRepository.insertFolder(
                            FolderEntity(name = fb.name.trim(), colorHex = fb.colorHex, createdAt = fb.createdAt)
                        )
                        existingFolders[fb.name.lowercase()] = FolderEntity(id, fb.name.trim(), fb.colorHex, fb.createdAt)
                    }
                }

                payload.links.forEach { lb ->
                    val normalized = urlSanitizer.normalize(lb.url)
                    if (linkRepository.getLinkByNormalizedUrl(normalized) == null) {
                        val folderId = lb.folderName?.let { name ->
                            val key = name.lowercase()
                            existingFolders[key]?.id ?: folderRepository.insertFolder(
                                FolderEntity(name = name.trim())
                            ).also { newId ->
                                existingFolders[key] = FolderEntity(newId, name.trim())
                            }
                        }
                        val linkId = linkRepository.insertLink(
                            LinkEntity(
                                url = lb.url,
                                originalUrl = lb.originalUrl ?: lb.url,
                                normalizedUrl = normalized,
                                title = lb.title,
                                description = lb.description,
                                domain = lb.domain ?: urlSanitizer.extractDomain(normalized),
                                previewImageUrl = lb.previewImageUrl,
                                faviconUrl = lb.faviconUrl,
                                personalNote = lb.personalNote,
                                folderId = folderId,
                                isFavorite = lb.isFavorite,
                                isRead = lb.isRead,
                                metadataStatus = if (!lb.title.isNullOrBlank()) MetadataStatus.LOADED.name else MetadataStatus.PENDING.name,
                                createdAt = lb.createdAt,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        lb.tags.forEach { tagRepository.addTagToLink(linkId, it) }
                        importedCount++
                    }
                }

                payload.notes.forEach { nb ->
                    if (nb.title.isNotBlank() || nb.content.isNotBlank()) {
                        noteRepository.insertNote(
                            NoteEntity(
                                title = nb.title,
                                content = nb.content,
                                isPinned = nb.isPinned,
                                createdAt = nb.createdAt,
                                updatedAt = nb.updatedAt
                            )
                        )
                        importedCount++
                    }
                }
            }
            importedCount
        }
    }

    suspend fun exportHtmlBookmarks(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val folders = folderRepository.getAllFolders().first().associateBy { it.id }
            val links = linkRepository.getAllLinks().first()
            val grouped = links.groupBy { it.folderId }

            val html = buildString {
                appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
                appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
                appendLine("<TITLE>VedLink Bookmarks</TITLE>")
                appendLine("<H1>VedLink Bookmarks</H1>")
                appendLine("<DL><p>")
                grouped.forEach { (folderId, items) ->
                    val folderName = folderId?.let { folders[it]?.name }
                    if (folderName != null) {
                        appendLine("    <DT><H3>${escapeHtml(folderName)}</H3>")
                        appendLine("    <DL><p>")
                    }
                    items.forEach { link ->
                        val title = escapeHtml(link.title ?: link.url)
                        val url = escapeHtml(link.url)
                        val dateSec = link.createdAt / 1000L
                        appendLine("        <DT><A HREF=\"$url\" ADD_DATE=\"$dateSec\">$title</A>")
                    }
                    if (folderName != null) {
                        appendLine("    </DL><p>")
                    }
                }
                appendLine("</DL><p>")
            }

            outputStream.bufferedWriter().use { it.write(html) }
            links.size
        }
    }

    suspend fun importHtmlBookmarks(inputStream: InputStream): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val bookmarks = bookmarkHtmlParser.parse(inputStream)
            var count = 0
            database.withTransaction {
                val folders = folderRepository.getAllFolders().first()
                    .associateBy { it.name.lowercase() }.toMutableMap()

                bookmarks.forEach { bm ->
                    val normalized = urlSanitizer.normalize(bm.url)
                    if (linkRepository.getLinkByNormalizedUrl(normalized) == null) {
                        val folderName = bm.folderPath.lastOrNull()
                        val folderId = folderName?.let { name ->
                            val key = name.lowercase()
                            folders[key]?.id ?: folderRepository.insertFolder(
                                FolderEntity(name = name)
                            ).also { newId ->
                                folders[key] = FolderEntity(newId, name)
                            }
                        }
                        val linkId = linkRepository.insertLink(
                            LinkEntity(
                                url = bm.url,
                                originalUrl = bm.url,
                                normalizedUrl = normalized,
                                title = bm.title,
                                domain = urlSanitizer.extractDomain(normalized),
                                folderId = folderId,
                                metadataStatus = MetadataStatus.LOADED.name,
                                createdAt = bm.addDate ?: System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        bm.tags.forEach { tagRepository.addTagToLink(linkId, it) }
                        count++
                    }
                }
            }
            count
        }
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
