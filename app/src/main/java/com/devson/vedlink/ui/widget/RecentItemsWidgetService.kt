package com.devson.vedlink.ui.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Binder
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.room.Room
import com.devson.vedlink.R
import com.devson.vedlink.data.local.database.VedLinkDatabase

data class WidgetItem(
    val id: Long,
    val type: String, // "LINK" or "NOTE"
    val title: String,
    val subtitle: String,
    val timestamp: Long
)

class RecentItemsWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return RecentItemsRemoteViewsFactory(applicationContext)
    }
}

class RecentItemsRemoteViewsFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private val items = mutableListOf<WidgetItem>()
    private var database: VedLinkDatabase? = null

    private fun getDb(): VedLinkDatabase {
        if (database == null) {
            database = Room.databaseBuilder(
                context.applicationContext,
                VedLinkDatabase::class.java,
                VedLinkDatabase.DATABASE_NAME
            ).addMigrations(
                VedLinkDatabase.MIGRATION_1_2,
                VedLinkDatabase.MIGRATION_2_3,
                VedLinkDatabase.MIGRATION_3_4,
                VedLinkDatabase.MIGRATION_4_5,
                VedLinkDatabase.MIGRATION_5_6,
                VedLinkDatabase.MIGRATION_6_7
            ).build()
        }
        return database!!
    }

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val identityToken = Binder.clearCallingIdentity()
        try {
            items.clear()
            val db = getDb()

            // 1. Fetch recent links
            val linkEntities = db.openHelper.readableDatabase.query(
                "SELECT id, title, url, domain, createdAt FROM links ORDER BY createdAt DESC LIMIT 8"
            )
            linkEntities.use { cursor ->
                val idIdx = cursor.getColumnIndex("id")
                val titleIdx = cursor.getColumnIndex("title")
                val urlIdx = cursor.getColumnIndex("url")
                val domainIdx = cursor.getColumnIndex("domain")
                val dateIdx = cursor.getColumnIndex("createdAt")
                while (cursor.moveToNext()) {
                    val id = if (idIdx != -1) cursor.getLong(idIdx) else 0L
                    val rawTitle = if (titleIdx != -1) cursor.getString(titleIdx) else null
                    val url = if (urlIdx != -1) cursor.getString(urlIdx) else ""
                    val domain = if (domainIdx != -1) cursor.getString(domainIdx) else null
                    val date = if (dateIdx != -1) cursor.getLong(dateIdx) else 0L

                    items.add(
                        WidgetItem(
                            id = id,
                            type = "LINK",
                            title = rawTitle?.takeIf { it.isNotBlank() } ?: url,
                            subtitle = domain ?: url,
                            timestamp = date
                        )
                    )
                }
            }

            // 2. Fetch recent notes
            val noteEntities = db.openHelper.readableDatabase.query(
                "SELECT id, title, content, createdAt FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC LIMIT 8"
            )
            noteEntities.use { cursor ->
                val idIdx = cursor.getColumnIndex("id")
                val titleIdx = cursor.getColumnIndex("title")
                val contentIdx = cursor.getColumnIndex("content")
                val dateIdx = cursor.getColumnIndex("createdAt")
                while (cursor.moveToNext()) {
                    val id = if (idIdx != -1) cursor.getLong(idIdx) else 0L
                    val rawTitle = if (titleIdx != -1) cursor.getString(titleIdx) else null
                    val content = if (contentIdx != -1) cursor.getString(contentIdx) else ""
                    val date = if (dateIdx != -1) cursor.getLong(dateIdx) else 0L

                    items.add(
                        WidgetItem(
                            id = id,
                            type = "NOTE",
                            title = rawTitle?.takeIf { it.isNotBlank() } ?: "Note",
                            subtitle = content.take(60).replace("\n", " "),
                            timestamp = date
                        )
                    )
                }
            }

            // Sort combined items by timestamp descending
            items.sortByDescending { it.timestamp }
        } catch (ignored: Exception) {
            // Safe degradation
        } finally {
            Binder.restoreCallingIdentity(identityToken)
        }
    }

    override fun onDestroy() {
        try {
            database?.close()
        } catch (ignored: Exception) {}
        database = null
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        if (position >= items.size) return RemoteViews(context.packageName, R.layout.widget_recent_item_row)

        val item = items[position]
        val views = RemoteViews(context.packageName, R.layout.widget_recent_item_row)

        views.setTextViewText(R.id.widget_item_title, item.title)
        views.setTextViewText(R.id.widget_item_subtitle, item.subtitle)
        views.setTextViewText(R.id.widget_item_badge, item.type)

        if (item.type == "LINK") {
            views.setTextColor(R.id.widget_item_badge, Color.parseColor("#1D4ED8"))
        } else {
            views.setTextColor(R.id.widget_item_badge, Color.parseColor("#047857"))
        }

        // Fill-in intent for item click
        val fillInIntent = Intent().apply {
            putExtra(RecentItemsWidgetProvider.EXTRA_ITEM_ID, item.id)
            putExtra(RecentItemsWidgetProvider.EXTRA_ITEM_TYPE, item.type)
        }
        views.setOnClickFillInIntent(R.id.widget_item_row_container, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = true
}
