package com.myhelper.app.feature.tools

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.myhelper.app.MainActivity
import com.myhelper.app.R

class AppLockMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var runningLoop = false
    private var lastPromptLaunchMs = 0L
    private var lastObservedPkg = ""

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                AppLockPrefs.clearTemporarilyUnlocked()
                lastObservedPkg = ""
            }
        }
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!runningLoop) return
            checkForegroundApp()
            handler.postDelayed(this, 420L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenOffReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenOffReceiver, filter)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notif = buildNotification()
        val startedFg = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            true
        }.getOrDefault(false)
        if (!startedFg) {
            AppLockPrefs.setServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }
        AppLockPrefs.setServiceRunning(true)
        if (!runningLoop) {
            runningLoop = true
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    private fun checkForegroundApp() {
        if (!AppLockPrefs.isEnabled(this)) {
            stopSelf()
            return
        }
        val locked = AppLockPrefs.getLockedPackages(this)
        if (locked.isEmpty()) return

        val fgPkg = AppLockPrefs.queryForegroundPackage(this) ?: return
        if (fgPkg == packageName) {
            // Do not treat our own lock prompt / helper app as leaving unless user navigated elsewhere
            return
        }

        if (fgPkg != lastObservedPkg) {
            AppLockPrefs.onForegroundAppChanged(fgPkg, packageName)
            lastObservedPkg = fgPkg
        }

        if (fgPkg in locked && !AppLockPrefs.isTemporarilyUnlocked(fgPkg)) {
            val now = System.currentTimeMillis()
            if (now - lastPromptLaunchMs > 850L) {
                lastPromptLaunchMs = now
                val lockIntent = Intent(this, AppLockChallengeActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                    putExtra(AppLockChallengeActivity.EXTRA_TARGET_PACKAGE, fgPkg)
                }
                runCatching { startActivity(lockIntent) }
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.tool_app_lock),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    setShowBadge(false)
                }
            )
        }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_vpn_tile)
        .setContentTitle(getString(R.string.tool_app_lock))
        .setContentText(
            if (resources.configuration.locales[0]?.language == "bn") "লক করা অ্যাপগুলো সুরক্ষিত আছে"
            else "Monitoring & protecting locked apps"
        )
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                91,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    override fun onDestroy() {
        runningLoop = false
        handler.removeCallbacks(pollRunnable)
        AppLockPrefs.setServiceRunning(false)
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "myhelper_applock_guard"
        private const val NOTIF_ID = 4299
        const val ACTION_START = "com.myhelper.app.applock.START"
        const val ACTION_STOP = "com.myhelper.app.applock.STOP"

        fun start(context: Context) {
            val i = Intent(context, AppLockMonitorService::class.java).apply { action = ACTION_START }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(i)
                } else {
                    context.startService(i)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, AppLockMonitorService::class.java).apply { action = ACTION_STOP })
            }
        }
    }
}
