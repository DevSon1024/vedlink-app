package com.devson.vedlink.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.devson.vedlink.MainActivity
import com.devson.vedlink.R

class RecentItemsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_RECENT_WIDGET) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, RecentItemsWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_recent_list)
        }
    }

    companion object {
        const val ACTION_REFRESH_RECENT_WIDGET = "com.devson.vedlink.ACTION_REFRESH_RECENT_WIDGET"
        const val ACTION_OPEN_RECENT_ITEM = "com.devson.vedlink.ACTION_OPEN_RECENT_ITEM"
        const val EXTRA_ITEM_ID = "com.devson.vedlink.EXTRA_ITEM_ID"
        const val EXTRA_ITEM_TYPE = "com.devson.vedlink.EXTRA_ITEM_TYPE"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_recent_items)

            // 1. Service intent for ListView adapter
            val serviceIntent = Intent(context, RecentItemsWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_recent_list, serviceIntent)
            views.setEmptyView(R.id.widget_recent_list, R.id.widget_empty_view)

            // 2. Click template for list items
            val itemClickIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_RECENT_ITEM
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val itemClickPendingIntent = PendingIntent.getActivity(
                context,
                301,
                itemClickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_recent_list, itemClickPendingIntent)

            // 3. Refresh button PendingIntent
            val refreshIntent = Intent(context, RecentItemsWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_RECENT_WIDGET
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                302,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_refresh, refreshPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
