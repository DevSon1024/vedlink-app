package com.devson.vedlink.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.devson.vedlink.MainActivity
import com.devson.vedlink.R

class QuickCaptureWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val ACTION_QUICK_SAVE_LINK = "com.devson.vedlink.ACTION_QUICK_SAVE_LINK"
        const val ACTION_QUICK_CREATE_NOTE = "com.devson.vedlink.ACTION_QUICK_CREATE_NOTE"
        const val ACTION_QUICK_CLIPBOARD_CAPTURE = "com.devson.vedlink.ACTION_QUICK_CLIPBOARD_CAPTURE"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_capture)

            // 1. Save Link PendingIntent
            val saveLinkIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_QUICK_SAVE_LINK
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val saveLinkPendingIntent = PendingIntent.getActivity(
                context,
                101,
                saveLinkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_quick_save_link, saveLinkPendingIntent)

            // 2. Create Note PendingIntent
            val createNoteIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_QUICK_CREATE_NOTE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val createNotePendingIntent = PendingIntent.getActivity(
                context,
                102,
                createNoteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_quick_create_note, createNotePendingIntent)

            // 3. Clipboard Capture PendingIntent
            val clipboardIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_QUICK_CLIPBOARD_CAPTURE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val clipboardPendingIntent = PendingIntent.getActivity(
                context,
                103,
                clipboardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_quick_clipboard, clipboardPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
