package com.devson.vedlink.domain.usecase

import com.devson.vedlink.data.backup.BookmarkHtmlParser
import com.devson.vedlink.data.backup.MarkdownExporter
import com.devson.vedlink.data.backup.model.*
import com.devson.vedlink.data.local.dao.*
import com.devson.vedlink.data.local.database.VedLinkDatabase
import com.devson.vedlink.data.local.entity.*
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.domain.model.ChecklistItem
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.model.Tag
import com.devson.vedlink.domain.model.toDomain
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupUseCase @Inject constructor(
    private val database: VedLinkDatabase,
    private val linkDao: LinkDao,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    private val tagDao: TagDao,
    private val themePreferences: ThemePreferences,
    private val bookmarkHtmlParser: BookmarkHtmlParser,
    private val markdownExporter: MarkdownExporter
) {

    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .create()

    suspend fun exportToJson(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val allLinks = linkDao.getAllLinksSync()
            val allNotes = noteDao.getAllNotesSync()
            val allChecklists = noteDao.getAllChecklistItemsSync()
            val allFolders = folderDao.getAllFoldersSync()
            val allTags = tagDao.getAllTagsSync()
            val allLinkTags = tagDao.getAllLinkTagCrossRefsSync()
            val allNoteTags = noteDao.getAllNoteTagCrossRefsSync()

            val folderIdToName = allFolders.associate { it.id to it.name }
            val tagIdToName = allTags.associate { it.id to it.name }
            val noteIdToSyncId = allNotes.associate { it.id to it.syncId }

            // Group checklists by noteId
            val checklistsByNoteId = allChecklists.groupBy { it.noteId }

            // Group tags by linkId and noteId
            val tagsByLinkId = allLinkTags.groupBy({ it.linkId }, { tagIdToName[it.tagId] ?: "" })
            val tagsByNoteId = allNoteTags.groupBy({ it.noteId }, { tagIdToName[it.tagId] ?: "" })

            val backupLinks = allLinks.map { link ->
                BackupLinkItem(
                    url = link.url,
                    canonicalUrl = link.canonicalUrl,
                    title = link.title,
                    description = link.description,
                    imageUrl = link.imageUrl,
                    faviconUrl = link.faviconUrl,
                    domain = link.domain,
                    provider = link.provider,
                    folderId = link.folderId,
                    folderName = link.folderId?.let { folderIdToName[it] },
                    isFavorite = link.isFavorite,
                    isPinned = link.isPinned,
                    isArchived = link.isArchived,
                    isUnread = link.isUnread,
                    notes = link.notes,
                    noteTitle = link.noteTitle,
                    noteBodyMarkdown = link.noteBodyMarkdown,
                    accentColorHex = link.accentColorHex,
                    readingTimeMinutes = link.readingTimeMinutes,
                    cachedArticleContent = link.cachedArticleContent,
                    cachedArticleAuthor = link.cachedArticleAuthor,
                    createdAt = link.createdAt,
                    updatedAt = link.updatedAt,
                    tags = tagsByLinkId[link.id]?.filter { it.isNotBlank() } ?: emptyList()
                )
            }

            val backupNotes = allNotes.map { note ->
                val noteChecklists = checklistsByNoteId[note.id]?.map { item ->
                    BackupChecklistItem(
                        syncId = item.syncId,
                        noteSyncId = note.syncId,
                        text = item.text,
                        isCompleted = item.isCompleted,
                        position = item.position,
                        createdAt = item.createdAt,
                        updatedAt = item.updatedAt
                    )
                } ?: emptyList()

                BackupNoteItem(
                    syncId = note.syncId,
                    title = note.title,
                    content = note.content,
                    isPinned = note.isPinned,
                    isArchived = note.isArchived,
                    colorHex = note.colorHex,
                    folderId = note.folderId,
                    folderName = note.folderId?.let { folderIdToName[it] },
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt,
                    deletedAt = note.deletedAt,
                    tags = tagsByNoteId[note.id]?.filter { it.isNotBlank() } ?: emptyList(),
                    checklists = noteChecklists
                )
            }

            val backupFolders = allFolders.map { folder ->
                BackupFolderItem(
                    id = folder.id,
                    name = folder.name,
                    parentId = folder.parentId,
                    parentName = folder.parentId?.let { folderIdToName[it] },
                    createdAt = folder.createdAt,
                    updatedAt = folder.updatedAt
                )
            }

            val backupTags = allTags.map { tag ->
                BackupTagItem(
                    syncId = tag.syncId,
                    name = tag.name,
                    colorHex = tag.colorHex,
                    createdAt = tag.createdAt
                )
            }

            val themeMode = themePreferences.themeMode.first()
            val colorScheme = themePreferences.colorScheme.first()
            val dynamicColor = themePreferences.dynamicColor.first()
            val navBarTransparent = themePreferences.navBarTransparent.first()

            val prefs = mapOf(
                "themeMode" to themeMode,
                "colorScheme" to colorScheme,
                "dynamicColor" to dynamicColor,
                "navBarTransparent" to navBarTransparent
            )

            val payload = BackupPayloadV2(
                version = 2,
                appName = "VedLink",
                appVersion = "2.0.0",
                exportTimestamp = System.currentTimeMillis(),
                links = backupLinks,
                notes = backupNotes,
                folders = backupFolders,
                tags = backupTags,
                preferences = prefs
            )

            val jsonString = gson.toJson(payload)
            outputStream.use { it.write(jsonString.toByteArray()) }

            Result.success(backupLinks.size + backupNotes.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun previewJsonImport(inputStream: InputStream): ImportPreview = withContext(Dispatchers.IO) {
        try {
            val json = inputStream.bufferedReader().use { it.readText() }
            if (json.isBlank()) {
                return@withContext ImportPreview(
                    isValid = false,
                    version = 0,
                    exportedAt = 0L,
                    errorMessage = "Selected backup file is empty."
                )
            }

            val payload = gson.fromJson(json, BackupPayloadV2::class.java)
            if (payload.links.isEmpty() && payload.notes.isEmpty() && payload.folders.isEmpty()) {
                // Try legacy v1 schema
                val legacyBackup = try {
                    gson.fromJson(json, com.devson.vedlink.ui.viewmodel.BackupData::class.java)
                } catch (e: Exception) {
                    null
                }
                if (legacyBackup != null && legacyBackup.links.isNotEmpty()) {
                    val existingUrls = linkDao.getAllLinksSync().map { normaliseUrl(it.url) }.toSet()
                    val total = legacyBackup.links.size
                    val duplicates = legacyBackup.links.count { existingUrls.contains(normaliseUrl(it.url)) }
                    return@withContext ImportPreview(
                        isValid = true,
                        version = 1,
                        exportedAt = legacyBackup.exportTimestamp,
                        totalLinks = total,
                        newLinks = total - duplicates,
                        duplicateLinks = duplicates,
                        totalNotes = 0,
                        newNotes = 0,
                        duplicateNotes = 0
                    )
                }

                return@withContext ImportPreview(
                    isValid = false,
                    version = payload.version,
                    exportedAt = payload.exportTimestamp,
                    errorMessage = "No valid links, notes, or folders found in backup."
                )
            }

            val existingUrls = linkDao.getAllLinksSync().map { normaliseUrl(it.url) }.toSet()
            val totalLinks = payload.links.size
            val duplicateLinks = payload.links.count { existingUrls.contains(normaliseUrl(it.url)) }

            val existingNotes = noteDao.getAllNotesSync()
            val existingSyncIds = existingNotes.map { it.syncId }.toSet()
            val existingTitles = existingNotes.map { it.title.trim().lowercase() }.toSet()
            val totalNotes = payload.notes.size
            val duplicateNotes = payload.notes.count {
                existingSyncIds.contains(it.syncId) || existingTitles.contains(it.title.trim().lowercase())
            }

            ImportPreview(
                isValid = true,
                version = payload.version,
                exportedAt = payload.exportTimestamp,
                totalLinks = totalLinks,
                newLinks = totalLinks - duplicateLinks,
                duplicateLinks = duplicateLinks,
                totalNotes = totalNotes,
                newNotes = totalNotes - duplicateNotes,
                duplicateNotes = duplicateNotes,
                totalFolders = payload.folders.size,
                totalTags = payload.tags.size
            )
        } catch (e: Exception) {
            ImportPreview(
                isValid = false,
                version = 0,
                exportedAt = 0L,
                errorMessage = "Failed to parse backup JSON: ${e.message}"
            )
        }
    }

    suspend fun executeJsonImport(
        inputStream: InputStream,
        strategy: ConflictStrategy
    ): ImportReport = withContext(Dispatchers.IO) {
        try {
            val json = inputStream.bufferedReader().use { it.readText() }
            val payload = gson.fromJson(json, BackupPayloadV2::class.java)

            var linksImported = 0
            var notesImported = 0
            var foldersImported = 0
            var tagsImported = 0
            var checklistsImported = 0
            var skippedDuplicates = 0

            database.runInTransaction {
                // 1. Tags Cache
                val existingTags = kotlinx.coroutines.runBlocking { tagDao.getAllTagsSync() }
                val tagMap = existingTags.associate { it.name.lowercase() to it.id }.toMutableMap()

                for (tagItem in payload.tags) {
                    val key = tagItem.name.lowercase()
                    if (!tagMap.containsKey(key)) {
                        val newTag = TagEntity(
                            syncId = tagItem.syncId.ifBlank { UUID.randomUUID().toString() },
                            name = tagItem.name,
                            colorHex = tagItem.colorHex,
                            createdAt = tagItem.createdAt
                        )
                        val id = kotlinx.coroutines.runBlocking { tagDao.insertTag(newTag) }
                        if (id > 0) {
                            tagMap[key] = id
                            tagsImported++
                        }
                    }
                }

                // 2. Folders Cache
                val existingFolders = kotlinx.coroutines.runBlocking { folderDao.getAllFoldersSync() }
                val folderMap = mutableMapOf<String, Int>()
                existingFolders.forEach { folderMap[it.name] = it.id }

                for (folderItem in payload.folders) {
                    if (!folderMap.containsKey(folderItem.name)) {
                        val parentId = folderItem.parentName?.let { folderMap[it] } ?: folderItem.parentId
                        val newFolder = FolderEntity(
                            name = folderItem.name,
                            parentId = parentId,
                            createdAt = folderItem.createdAt,
                            updatedAt = folderItem.updatedAt
                        )
                        val id = kotlinx.coroutines.runBlocking { folderDao.insertFolder(newFolder) }
                        if (id > 0) {
                            folderMap[folderItem.name] = id.toInt()
                            foldersImported++
                        }
                    }
                }

                // 3. Import Links
                for (linkItem in payload.links) {
                    val normUrl = normaliseUrl(linkItem.url)
                    val existing = kotlinx.coroutines.runBlocking {
                        linkDao.getLinkByUrl(normUrl) ?: linkDao.getLinkByUrl(linkItem.url)
                    }

                    val targetFolderId = linkItem.folderName?.let { folderMap[it] } ?: linkItem.folderId

                    if (existing != null) {
                        when (strategy) {
                            ConflictStrategy.SKIP_DUPLICATES -> {
                                skippedDuplicates++
                                continue
                            }
                            ConflictStrategy.OVERWRITE_EXISTING -> {
                                val updated = existing.copy(
                                    title = linkItem.title ?: existing.title,
                                    description = linkItem.description ?: existing.description,
                                    folderId = targetFolderId ?: existing.folderId,
                                    isFavorite = linkItem.isFavorite,
                                    isPinned = linkItem.isPinned,
                                    isArchived = linkItem.isArchived,
                                    notes = linkItem.notes ?: existing.notes,
                                    noteTitle = linkItem.noteTitle ?: existing.noteTitle,
                                    noteBodyMarkdown = linkItem.noteBodyMarkdown ?: existing.noteBodyMarkdown,
                                    cachedArticleContent = linkItem.cachedArticleContent ?: existing.cachedArticleContent,
                                    updatedAt = System.currentTimeMillis()
                                )
                                kotlinx.coroutines.runBlocking { linkDao.updateLink(updated) }
                                linksImported++
                            }
                            ConflictStrategy.KEEP_BOTH -> {
                                val uniqueUrl = "${linkItem.url}#imported-${System.currentTimeMillis()}-${(100..999).random()}"
                                val newLink = LinkEntity(
                                    url = uniqueUrl,
                                    canonicalUrl = uniqueUrl,
                                    title = "${linkItem.title ?: "Link"} (Imported)",
                                    description = linkItem.description,
                                    imageUrl = linkItem.imageUrl,
                                    faviconUrl = linkItem.faviconUrl,
                                    domain = linkItem.domain,
                                    provider = linkItem.provider ?: "GENERIC",
                                    folderId = targetFolderId,
                                    isFavorite = linkItem.isFavorite,
                                    isPinned = linkItem.isPinned,
                                    isArchived = linkItem.isArchived,
                                    isUnread = linkItem.isUnread,
                                    notes = linkItem.notes,
                                    isPinnedNotes = false,
                                    notesUpdatedAt = null,
                                    metadataState = "COMPLETED",
                                    createdAt = linkItem.createdAt,
                                    updatedAt = System.currentTimeMillis(),
                                    lastUpdated = System.currentTimeMillis(),
                                    eTag = null,
                                    lastModified = null,
                                    tags = linkItem.tags.joinToString(","),
                                    noteTitle = linkItem.noteTitle,
                                    noteBodyMarkdown = linkItem.noteBodyMarkdown,
                                    accentColorHex = linkItem.accentColorHex,
                                    readingTimeMinutes = linkItem.readingTimeMinutes,
                                    cachedArticleContent = linkItem.cachedArticleContent,
                                    cachedArticleAuthor = linkItem.cachedArticleAuthor
                                )
                                val newId = kotlinx.coroutines.runBlocking { linkDao.insertLink(newLink) }
                                if (newId > 0) linksImported++
                            }
                        }
                    } else {
                        val newLink = LinkEntity(
                            url = normUrl,
                            canonicalUrl = linkItem.canonicalUrl ?: normUrl,
                            title = linkItem.title ?: linkItem.domain ?: "Link",
                            description = linkItem.description,
                            imageUrl = linkItem.imageUrl,
                            faviconUrl = linkItem.faviconUrl,
                            domain = linkItem.domain,
                            provider = linkItem.provider ?: "GENERIC",
                            folderId = targetFolderId,
                            isFavorite = linkItem.isFavorite,
                            isPinned = linkItem.isPinned,
                            isArchived = linkItem.isArchived,
                            isUnread = linkItem.isUnread,
                            notes = linkItem.notes,
                            isPinnedNotes = false,
                            notesUpdatedAt = null,
                            metadataState = "COMPLETED",
                            createdAt = linkItem.createdAt,
                            updatedAt = linkItem.updatedAt,
                            lastUpdated = System.currentTimeMillis(),
                            eTag = null,
                            lastModified = null,
                            tags = linkItem.tags.joinToString(","),
                            noteTitle = linkItem.noteTitle,
                            noteBodyMarkdown = linkItem.noteBodyMarkdown,
                            accentColorHex = linkItem.accentColorHex,
                            readingTimeMinutes = linkItem.readingTimeMinutes,
                            cachedArticleContent = linkItem.cachedArticleContent,
                            cachedArticleAuthor = linkItem.cachedArticleAuthor
                        )
                        val insertedId = kotlinx.coroutines.runBlocking { linkDao.insertLink(newLink) }
                        if (insertedId > 0) {
                            linksImported++
                            // Link tags
                            for (tagName in linkItem.tags) {
                                val tagId = tagMap[tagName.lowercase()]
                                if (tagId != null) {
                                    kotlinx.coroutines.runBlocking {
                                        tagDao.insertLinkTagCrossRef(LinkTagCrossRef(insertedId.toInt(), tagId))
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Import Notes
                for (noteItem in payload.notes) {
                    val existingNote = kotlinx.coroutines.runBlocking {
                        noteDao.getNoteBySyncId(noteItem.syncId)
                    }

                    val targetFolderId = noteItem.folderName?.let { folderMap[it] } ?: noteItem.folderId

                    if (existingNote != null) {
                        when (strategy) {
                            ConflictStrategy.SKIP_DUPLICATES -> {
                                skippedDuplicates++
                                continue
                            }
                            ConflictStrategy.OVERWRITE_EXISTING -> {
                                val updated = existingNote.copy(
                                    title = noteItem.title,
                                    content = noteItem.content,
                                    isPinned = noteItem.isPinned,
                                    isArchived = noteItem.isArchived,
                                    colorHex = noteItem.colorHex,
                                    folderId = targetFolderId ?: existingNote.folderId,
                                    updatedAt = System.currentTimeMillis()
                                )
                                kotlinx.coroutines.runBlocking { noteDao.updateNote(updated) }
                                notesImported++
                            }
                            ConflictStrategy.KEEP_BOTH -> {
                                val newSyncId = UUID.randomUUID().toString()
                                val newNote = NoteEntity(
                                    syncId = newSyncId,
                                    title = "${noteItem.title} (Imported)",
                                    content = noteItem.content,
                                    isPinned = noteItem.isPinned,
                                    isArchived = noteItem.isArchived,
                                    colorHex = noteItem.colorHex,
                                    folderId = targetFolderId,
                                    createdAt = noteItem.createdAt,
                                    updatedAt = System.currentTimeMillis(),
                                    deletedAt = null
                                )
                                val noteId = kotlinx.coroutines.runBlocking { noteDao.insertNote(newNote) }
                                if (noteId > 0) {
                                    notesImported++
                                    // Checklists
                                    for (chk in noteItem.checklists) {
                                        val checkEntity = ChecklistItemEntity(
                                            syncId = UUID.randomUUID().toString(),
                                            noteId = noteId,
                                            text = chk.text,
                                            isCompleted = chk.isCompleted,
                                            position = chk.position,
                                            createdAt = chk.createdAt,
                                            updatedAt = chk.updatedAt
                                        )
                                        kotlinx.coroutines.runBlocking { noteDao.insertChecklistItem(checkEntity) }
                                        checklistsImported++
                                    }
                                }
                            }
                        }
                    } else {
                        val newNote = NoteEntity(
                            syncId = noteItem.syncId.ifBlank { UUID.randomUUID().toString() },
                            title = noteItem.title,
                            content = noteItem.content,
                            isPinned = noteItem.isPinned,
                            isArchived = noteItem.isArchived,
                            colorHex = noteItem.colorHex,
                            folderId = targetFolderId,
                            createdAt = noteItem.createdAt,
                            updatedAt = noteItem.updatedAt,
                            deletedAt = noteItem.deletedAt
                        )
                        val noteId = kotlinx.coroutines.runBlocking { noteDao.insertNote(newNote) }
                        if (noteId > 0) {
                            notesImported++
                            // Checklists
                            for (chk in noteItem.checklists) {
                                val checkEntity = ChecklistItemEntity(
                                    syncId = chk.syncId.ifBlank { UUID.randomUUID().toString() },
                                    noteId = noteId,
                                    text = chk.text,
                                    isCompleted = chk.isCompleted,
                                    position = chk.position,
                                    createdAt = chk.createdAt,
                                    updatedAt = chk.updatedAt
                                )
                                kotlinx.coroutines.runBlocking { noteDao.insertChecklistItem(checkEntity) }
                                checklistsImported++
                            }

                            // Note tags
                            for (tagName in noteItem.tags) {
                                val tagId = tagMap[tagName.lowercase()]
                                if (tagId != null) {
                                    kotlinx.coroutines.runBlocking {
                                        noteDao.insertNoteTagCrossRef(NoteTagCrossRef(noteId, tagId))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ImportReport(
                success = true,
                linksImported = linksImported,
                notesImported = notesImported,
                foldersImported = foldersImported,
                tagsImported = tagsImported,
                checklistsImported = checklistsImported,
                skippedDuplicates = skippedDuplicates
            )
        } catch (e: Exception) {
            ImportReport(
                success = false,
                errorMessage = e.message ?: "Failed executing transactional import"
            )
        }
    }

    suspend fun importNetscapeBookmarks(
        inputStream: InputStream,
        targetFolderId: Int? = null
    ): ImportReport = withContext(Dispatchers.IO) {
        try {
            val bookmarks = bookmarkHtmlParser.parse(inputStream)
            if (bookmarks.isEmpty()) {
                return@withContext ImportReport(
                    success = false,
                    errorMessage = "No valid bookmark links found in HTML file."
                )
            }

            var linksImported = 0
            var foldersImported = 0
            var skippedDuplicates = 0

            database.runInTransaction {
                val existingUrls = kotlinx.coroutines.runBlocking {
                    linkDao.getAllLinksSync().map { normaliseUrl(it.url) }.toSet()
                }

                // Cache for hierarchy folder IDs: "Parent/Child" -> id
                val folderPathCache = mutableMapOf<String, Int>()

                for (bm in bookmarks) {
                    val normUrl = normaliseUrl(bm.url)
                    if (existingUrls.contains(normUrl)) {
                        skippedDuplicates++
                        continue
                    }

                    // Resolve folder from folderPath
                    var currentParentId: Int? = targetFolderId
                    val pathBuilder = StringBuilder()

                    for (folderName in bm.folderPath) {
                        if (pathBuilder.isNotEmpty()) pathBuilder.append("/")
                        pathBuilder.append(folderName)
                        val fullPath = pathBuilder.toString()

                        val existingFolderId = folderPathCache[fullPath]
                        if (existingFolderId != null) {
                            currentParentId = existingFolderId
                        } else {
                            val existingInDb = kotlinx.coroutines.runBlocking {
                                folderDao.getFolderByName(folderName, currentParentId)
                            }
                            if (existingInDb != null) {
                                folderPathCache[fullPath] = existingInDb.id
                                currentParentId = existingInDb.id
                            } else {
                                val newFolder = FolderEntity(
                                    name = folderName,
                                    parentId = currentParentId,
                                    createdAt = bm.addDate ?: System.currentTimeMillis(),
                                    updatedAt = System.currentTimeMillis()
                                )
                                val newId = kotlinx.coroutines.runBlocking { folderDao.insertFolder(newFolder) }
                                if (newId > 0) {
                                    folderPathCache[fullPath] = newId.toInt()
                                    currentParentId = newId.toInt()
                                    foldersImported++
                                }
                            }
                        }
                    }

                    val domain = extractDomain(bm.url)
                    val newLink = LinkEntity(
                        url = normUrl,
                        canonicalUrl = normUrl,
                        title = bm.title,
                        description = null,
                        imageUrl = null,
                        faviconUrl = null,
                        domain = domain,
                        provider = "GENERIC",
                        folderId = currentParentId,
                        isFavorite = false,
                        isPinned = false,
                        isArchived = false,
                        isUnread = true,
                        notes = null,
                        isPinnedNotes = false,
                        notesUpdatedAt = null,
                        metadataState = "QUEUED",
                        createdAt = bm.addDate ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        lastUpdated = System.currentTimeMillis(),
                        eTag = null,
                        lastModified = null,
                        tags = bm.tags.joinToString(",")
                    )

                    val insertedId = kotlinx.coroutines.runBlocking { linkDao.insertLink(newLink) }
                    if (insertedId > 0) {
                        linksImported++
                    }
                }
            }

            ImportReport(
                success = true,
                linksImported = linksImported,
                foldersImported = foldersImported,
                skippedDuplicates = skippedDuplicates
            )
        } catch (e: Exception) {
            ImportReport(
                success = false,
                errorMessage = e.message ?: "Failed parsing or importing Netscape bookmarks"
            )
        }
    }

    suspend fun exportNotesToMarkdown(noteIds: List<Long>): String = withContext(Dispatchers.IO) {
        val notesToExport = if (noteIds.isEmpty()) {
            noteDao.getAllNotesSync()
        } else {
            noteDao.getAllNotesSync().filter { it.id in noteIds }
        }

        val allChecklists = noteDao.getAllChecklistItemsSync().groupBy { it.noteId }
        val allTags = tagDao.getAllTagsSync().associate { it.id to it.toDomain() }
        val noteTags = noteDao.getAllNoteTagCrossRefsSync().groupBy({ it.noteId }, { it.tagId })

        val triples = notesToExport.map { noteEntity ->
            val note = noteEntity.toDomain()
            val checklists = allChecklists[note.id]?.map { it.toDomain() } ?: emptyList()
            val tags = noteTags[note.id]?.mapNotNull { allTags[it] } ?: emptyList()
            Triple(note, tags, checklists)
        }

        markdownExporter.exportNotes(triples)
    }

    private fun normaliseUrl(url: String): String {
        return try {
            val trimmed = url.trim()
            val uri = URI(trimmed)
            val normUri = URI(
                uri.scheme?.lowercase(),
                uri.userInfo,
                uri.host?.lowercase(),
                uri.port,
                uri.path?.trimEnd('/')?.ifEmpty { "/" },
                uri.query,
                uri.fragment
            )
            normUri.toString()
        } catch (e: Exception) {
            url.trim().trimEnd('/')
        }
    }

    private fun extractDomain(url: String): String {
        return try {
            val uri = URI(url)
            val host = uri.host
            if (host != null && host.startsWith("www.")) {
                host.substring(4)
            } else {
                host ?: url
            }
        } catch (e: Exception) {
            url
        }
    }
}
