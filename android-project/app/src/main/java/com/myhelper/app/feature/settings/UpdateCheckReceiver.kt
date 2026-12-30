package com.myhelper.app.feature.settings

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.myhelper.app.MyHelperApplication
import com.myhelper.app.core.data.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

class UpdateCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            schedule(appContext)
            return
        }
        if (action != ACTION_CHECK_UPDATES) return
        if (MyHelperApplication.isInForeground) return

        val pendingResult = goAsync()
        thread(start = true, isDaemon = true, name = "bg-update-check") {
            try {
                if (MyHelperApplication.isInForeground) return@thread
                val settings = runBlocking {
                    SettingsDataStore(appContext).settingsFlow.first()
                }
                val res = runBlocking {
                    AppUpdateChecker.check(settings.githubRepo, settings.githubToken)
                }
                res.onSuccess { info ->
                    if (info.isUpdateAvailable && !MyHelperApplication.isInForeground) {
                        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        val lastTag = prefs.getString(KEY_LAST_NOTIFIED_TAG, "").orEmpty()
                        if (lastTag != info.tagName) {
                            prefs.edit().putString(KEY_LAST_NOTIFIED_TAG, info.tagName).apply()
                            AppUpdateChecker.postUpdateNotification(appContext, info)
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK_UPDATES = "com.myhelper.app.action.CHECK_UPDATES"
        private const val PREFS_NAME = "myhelper_update_prefs"
        private const val KEY_LAST_NOTIFIED_TAG = "last_notified_tag"
        private const val REQUEST_CODE = 4208

        fun schedule(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(context, UpdateCheckReceiver::class.java).apply {
                    action = ACTION_CHECK_UPDATES
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val intervalMs = AlarmManager.INTERVAL_HALF_DAY / 2 // Every 6 hours
            val triggerAt = SystemClock.elapsedRealtime() + intervalMs
            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                triggerAt,
                intervalMs,
                pi
            )
        }
    }
}
