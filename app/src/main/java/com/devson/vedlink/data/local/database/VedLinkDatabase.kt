package com.devson.vedlink.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.devson.vedlink.data.local.dao.FolderDao
import com.devson.vedlink.data.local.dao.LinkDao
import com.devson.vedlink.data.local.dao.NoteDao
import com.devson.vedlink.data.local.dao.TagDao
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.LinkTagCrossRef
import com.devson.vedlink.data.local.entity.NoteEntity
import com.devson.vedlink.data.local.entity.TagEntity

@Database(
    entities = [
        LinkEntity::class,
        FolderEntity::class,
        TagEntity::class,
        LinkTagCrossRef::class,
        NoteEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class VedLinkDatabase : RoomDatabase() {
    abstract fun linkDao(): LinkDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun noteDao(): NoteDao

    companion object {
        const val DATABASE_NAME = "vedlink_db"

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Recreate links table with clean v2 schema
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `links_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `url` TEXT NOT NULL,
                        `originalUrl` TEXT NOT NULL,
                        `normalizedUrl` TEXT NOT NULL,
                        `title` TEXT,
                        `description` TEXT,
                        `domain` TEXT,
                        `previewImageUrl` TEXT,
                        `faviconUrl` TEXT,
                        `personalNote` TEXT,
                        `folderId` INTEGER,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `isRead` INTEGER NOT NULL DEFAULT 0,
                        `metadataStatus` TEXT NOT NULL DEFAULT 'PENDING',
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `links_new` (
                        `id`, `url`, `originalUrl`, `normalizedUrl`, `title`, `description`,
                        `domain`, `previewImageUrl`, `faviconUrl`, `personalNote`, `folderId`,
                        `isFavorite`, `isRead`, `metadataStatus`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        `url`,
                        `url`,
                        COALESCE(NULLIF(`canonicalUrl`, ''), `url`),
                        `title`,
                        `description`,
                        `domain`,
                        `imageUrl`,
                        `faviconUrl`,
                        COALESCE(`noteBodyMarkdown`, `notes`),
                        `folderId`,
                        `isFavorite`,
                        CASE WHEN `isUnread` = 1 THEN 0 ELSE 1 END,
                        CASE
                            WHEN `metadataState` IN ('COMPLETED', 'PARTIAL') THEN 'LOADED'
                            WHEN `metadataState` = 'FAILED' THEN 'FAILED'
                            ELSE 'PENDING'
                        END,
                        `createdAt`,
                        `updatedAt`
                    FROM `links`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `links`")
                db.execSQL("ALTER TABLE `links_new` RENAME TO `links`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_links_normalizedUrl` ON `links` (`normalizedUrl`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_links_folderId` ON `links` (`folderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_links_domain` ON `links` (`domain`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_links_createdAt` ON `links` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_links_isFavorite` ON `links` (`isFavorite`)")

                // 2. Recreate folders table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folders_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `folders_new` (`id`, `name`, `colorHex`, `createdAt`)
                    SELECT `id`, `name`, NULL, `createdAt` FROM `folders`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `folders`")
                db.execSQL("ALTER TABLE `folders_new` RENAME TO `folders`")

                // 3. Recreate tags table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tags_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `tags_new` (`id`, `name`)
                    SELECT `id`, `name` FROM `tags`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `tags`")
                db.execSQL("ALTER TABLE `tags_new` RENAME TO `tags`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")

                // 4. Recreate link_tag_cross_ref with CASCADE FKs
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `link_tag_cross_ref_new` (
                        `linkId` INTEGER NOT NULL,
                        `tagId` INTEGER NOT NULL,
                        PRIMARY KEY(`linkId`, `tagId`),
                        FOREIGN KEY(`linkId`) REFERENCES `links`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `link_tag_cross_ref_new` (`linkId`, `tagId`)
                    SELECT `linkId`, `tagId` FROM `link_tag_cross_ref`
                    WHERE `linkId` IN (SELECT `id` FROM `links`)
                      AND `tagId` IN (SELECT `id` FROM `tags`)
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `link_tag_cross_ref`")
                db.execSQL("ALTER TABLE `link_tag_cross_ref_new` RENAME TO `link_tag_cross_ref`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_tag_cross_ref_linkId` ON `link_tag_cross_ref` (`linkId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_link_tag_cross_ref_tagId` ON `link_tag_cross_ref` (`tagId`)")

                // 5. Recreate notes table (independent of links and tags; drop soft-deleted/archived legacy noise)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `notes_new` (`id`, `title`, `content`, `isPinned`, `createdAt`, `updatedAt`)
                    SELECT `id`, `title`, `content`, `isPinned`, `createdAt`, `updatedAt`
                    FROM `notes`
                    WHERE `deletedAt` IS NULL
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `notes`")
                db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isPinned` ON `notes` (`isPinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`)")

                // 6. Drop removed legacy tables
                db.execSQL("DROP TABLE IF EXISTS `search_topics`")
                db.execSQL("DROP TABLE IF EXISTS `checklist_items`")
                db.execSQL("DROP TABLE IF EXISTS `note_tag_cross_ref`")
                db.execSQL("DROP TABLE IF EXISTS `attachments`")
            }
        }
    }
}
