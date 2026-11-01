package com.devson.vedlink.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.devson.vedlink.data.local.dao.*
import com.devson.vedlink.data.local.entity.*
import java.util.UUID

@Database(
    entities = [
        LinkEntity::class,
        FolderEntity::class,
        SearchTopicEntity::class,
        NoteEntity::class,
        ChecklistItemEntity::class,
        TagEntity::class,
        LinkTagCrossRef::class,
        NoteTagCrossRef::class,
        AttachmentEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class VedLinkDatabase : RoomDatabase() {
    abstract fun linkDao(): LinkDao
    abstract fun folderDao(): FolderDao
    abstract fun searchTopicDao(): SearchTopicDao
    abstract fun noteDao(): NoteDao
    abstract fun tagDao(): TagDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        const val DATABASE_NAME = "vedlink_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v1 to v2: Identical schema structure
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `parentId` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_folders_parentId` ON `folders` (`parentId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `search_topics` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `query` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Dynamically inspect existing columns in 'links' table to ensure safe, idempotent migration
                val existingColumns = mutableSetOf<String>()
                db.query("PRAGMA table_info(links)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex != -1) {
                            existingColumns.add(cursor.getString(nameIndex))
                        }
                    }
                }

                if (!existingColumns.contains("isPinned")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                }
                if (!existingColumns.contains("updatedAt")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                }
                if (!existingColumns.contains("noteTitle")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN noteTitle TEXT DEFAULT NULL")
                }
                if (!existingColumns.contains("noteBodyMarkdown")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN noteBodyMarkdown TEXT DEFAULT NULL")
                }
                if (!existingColumns.contains("accentColorHex")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN accentColorHex INTEGER DEFAULT NULL")
                }
                if (!existingColumns.contains("readingTimeMinutes")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN readingTimeMinutes INTEGER DEFAULT NULL")
                }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Create notes table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `syncId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `colorHex` INTEGER,
                        `folderId` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isPinned` ON `notes` (`isPinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isArchived` ON `notes` (`isArchived`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_folderId` ON `notes` (`folderId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_notes_syncId` ON `notes` (`syncId`)")

                // 2. Create checklist_items table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `checklist_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `syncId` TEXT NOT NULL,
                        `noteId` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_checklist_items_noteId` ON `checklist_items` (`noteId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_checklist_items_syncId` ON `checklist_items` (`syncId`)")

                // 3. Create tags table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tags` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `syncId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_syncId` ON `tags` (`syncId`)")

                // 4. Create link_tag_cross_ref table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `link_tag_cross_ref` (
                        `linkId` INTEGER NOT NULL,
                        `tagId` INTEGER NOT NULL,
                        PRIMARY KEY(`linkId`, `tagId`),
                        FOREIGN KEY(`linkId`) REFERENCES `links`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_tag_cross_ref_tagId` ON `link_tag_cross_ref` (`tagId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_tag_cross_ref_linkId` ON `link_tag_cross_ref` (`linkId`)")

                // 5. Create note_tag_cross_ref table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `note_tag_cross_ref` (
                        `noteId` INTEGER NOT NULL,
                        `tagId` INTEGER NOT NULL,
                        PRIMARY KEY(`noteId`, `tagId`),
                        FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tag_cross_ref_tagId` ON `note_tag_cross_ref` (`tagId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tag_cross_ref_noteId` ON `note_tag_cross_ref` (`noteId`)")

                // 6. Migrate existing comma-separated tags from links to normalized tables
                try {
                    val linksWithTags = mutableListOf<Pair<Int, String>>()
                    db.query("SELECT id, tags FROM links WHERE tags IS NOT NULL AND tags != ''").use { cursor ->
                        val idIndex = cursor.getColumnIndex("id")
                        val tagsIndex = cursor.getColumnIndex("tags")
                        if (idIndex != -1 && tagsIndex != -1) {
                            while (cursor.moveToNext()) {
                                val linkId = cursor.getInt(idIndex)
                                val rawTags = cursor.getString(tagsIndex) ?: continue
                                linksWithTags.add(Pair(linkId, rawTags))
                            }
                        }
                    }

                    val now = System.currentTimeMillis()
                    val tagIdCache = mutableMapOf<String, Long>()

                    for ((linkId, rawTags) in linksWithTags) {
                        val tagList = rawTags.split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()

                        for (tagName in tagList) {
                            var tagId = tagIdCache[tagName]
                            if (tagId == null) {
                                val syncId = UUID.randomUUID().toString()
                                val escapedTag = tagName.replace("'", "''")
                                db.execSQL("INSERT OR IGNORE INTO tags (syncId, name, colorHex, createdAt) VALUES ('$syncId', '$escapedTag', NULL, $now)")
                                db.query("SELECT id FROM tags WHERE name = '$escapedTag' LIMIT 1").use { tagCursor ->
                                    if (tagCursor.moveToFirst()) {
                                        tagId = tagCursor.getLong(0)
                                        tagIdCache[tagName] = tagId!!
                                    }
                                }
                            }
                            if (tagId != null) {
                                db.execSQL("INSERT OR IGNORE INTO link_tag_cross_ref (linkId, tagId) VALUES ($linkId, $tagId)")
                            }
                        }
                    }
                } catch (ignored: Exception) {
                    // Safe degradation
                }
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Create attachments table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attachments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `noteId` INTEGER NOT NULL,
                        `uri` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `fileSize` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_noteId` ON `attachments` (`noteId`)")

                // 2. Add health and reader cache columns to links table safely
                val existingColumns = mutableSetOf<String>()
                db.query("PRAGMA table_info(links)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex != -1) {
                            existingColumns.add(cursor.getString(nameIndex))
                        }
                    }
                }

                if (!existingColumns.contains("lastHealthCheckAt")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN lastHealthCheckAt INTEGER DEFAULT NULL")
                }
                if (!existingColumns.contains("healthStatus")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN healthStatus TEXT NOT NULL DEFAULT 'UNCHECKED'")
                }
                if (!existingColumns.contains("healthStatusCode")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN healthStatusCode INTEGER DEFAULT NULL")
                }
                if (!existingColumns.contains("cachedArticleContent")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN cachedArticleContent TEXT DEFAULT NULL")
                }
                if (!existingColumns.contains("cachedArticleAuthor")) {
                    db.execSQL("ALTER TABLE links ADD COLUMN cachedArticleAuthor TEXT DEFAULT NULL")
                }
            }
        }
    }
}