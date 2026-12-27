package com.myhelper.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.myhelper.app.feature.downloads.YtDlpEngine
import kotlin.concurrent.thread

class MyHelperApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        thread(start = true, isDaemon = true, name = "ytdlp-init") {
            runCatching { YtDlpEngine.ensureInitialized(this) }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "myhelper_downloads"
    }
}
