package com.devson.vedlink.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent

fun openUrlWithPreference(
    context: Context,
    url: String,
    useCustomTabs: Boolean
) {
    val parsedUri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    if (useCustomTabs) {
        val customTabsSuccess = runCatching {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, parsedUri)
        }.isSuccess
        if (customTabsSuccess) return
    }

    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, parsedUri))
    }.onFailure {
        Toast.makeText(context, "Unable to open URL", Toast.LENGTH_SHORT).show()
    }
}
