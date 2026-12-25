package com.devson.vedlink.data.receiver

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.devson.vedlink.MainActivity
import com.devson.vedlink.R
import com.devson.vedlink.VedLinkApplication

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TRIGGER_REMINDER -> handleTriggerReminder(context, intent)
            ACTION_MARK_DONE -> handleMarkDone(context, intent)
        }
    }

    private fun handleTriggerReminder(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
        val itemType = intent.getStringExtra(EXTRA_ITEM_TYPE) ?: "item"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "VedLink Reminder"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "You have a scheduled reminder."

        val notificationId = ((itemId % 100000).toInt() * 10) + (if (itemType == "note") 1 else 2)

        // Open Intent
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TYPE, itemType)
            putExtra(EXTRA_OPEN_ID, itemId)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Mark Done Intent
        val markDoneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MARK_DONE
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_ITEM_TYPE, itemType)
        }
        val markDonePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 500000,
            markDoneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, VedLinkApplication.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_menu_view,
                "Open",
                openPendingIntent
            )
            .addAction(
                android.R.drawable.checkbox_on_background,
                "Mark Done",
                markDonePendingIntent
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (ignored: SecurityException) {
            // Safe degradation if permission was revoked in background
        }
    }

    private fun handleMarkDone(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.devson.vedlink.ACTION_TRIGGER_REMINDER"
        const val ACTION_MARK_DONE = "com.devson.vedlink.ACTION_MARK_DONE"

        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_ITEM_TYPE = "extra_item_type"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        const val EXTRA_OPEN_TYPE = "extra_open_type"
        const val EXTRA_OPEN_ID = "extra_open_id"
    }
}
