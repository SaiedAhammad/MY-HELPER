package com.myhelper.app

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import com.myhelper.app.feature.downloads.YtDlpEngine
import com.myhelper.app.feature.settings.UpdateCheckReceiver
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class MyHelperApplication : Application() {
    private val startedCount = AtomicInteger(0)

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                if (startedCount.incrementAndGet() > 0) {
                    isInForeground = true
                }
            }
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                if (startedCount.decrementAndGet() <= 0) {
                    startedCount.set(0)
                    isInForeground = false
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
        createNotificationChannels()
        UpdateCheckReceiver.schedule(this)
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

        @Volatile
        var isInForeground: Boolean = false
            private set
    }
}
