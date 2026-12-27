package com.myhelper.app.feature.myapps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

object CustomTabsHelper {
    fun open(context: Context, url: String, toolbarColorArgb: Int = 0xFF0C1230.toInt()) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        runCatching {
            val colors = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(toolbarColorArgb)
                .build()
            val customTabs = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colors)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .build()
            customTabs.launchUrl(context, uri)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }.onFailure {
                Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
