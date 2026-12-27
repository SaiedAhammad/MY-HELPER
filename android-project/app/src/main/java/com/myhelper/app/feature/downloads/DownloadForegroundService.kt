package com.myhelper.app.feature.downloads

import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.myhelper.app.MainActivity
import com.myhelper.app.MyHelperApplication
import com.myhelper.app.R
import com.myhelper.app.core.data.AppDatabase
import com.myhelper.app.core.data.DownloadEntity
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private lateinit var db: AppDatabase
    private lateinit var settingsStore: SettingsDataStore

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getInstance(this)
        settingsStore = SettingsDataStore(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        val id = intent.getStringExtra(EXTRA_ID)

        when (action) {
            ACTION_START, ACTION_RESUME, ACTION_RETRY -> {
                val url = intent.getStringExtra(EXTRA_URL)
                if (id != null) {
                    startForeground(NOTIFICATION_ID_BASE, buildProgressNotification("My Helper", 0, ""))
                    serviceScope.launch {
                        if (action == ACTION_RETRY) {
                            getPartFile(id).delete()
                        }
                        if (url != null && db.downloadDao().findById(id) == null) {
                            val settings = settingsStore.settingsFlow.first()
                            val guessedName = Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() }
                                ?: "download_${System.currentTimeMillis()}"
                            db.downloadDao().upsert(
                                DownloadEntity(
                                    id = id,
                                    url = url,
                                    fileName = guessedName,
                                    mimeType = "application/octet-stream",
                                    fileType = FormatUtils.classifyFileType("", guessedName),
                                    status = "queued",
                                    receivedBytes = 0L,
                                    totalBytes = -1L,
                                    speedBps = 0L,
                                    localUri = null,
                                    folder = settings.downloadFolder,
                                    errorMessage = null,
                                    createdAt = System.currentTimeMillis(),
                                    completedAt = null
                                )
                            )
                        }
                        scheduleNext()
                    }
                }
            }
            ACTION_PAUSE -> {
                if (id != null) {
                    activeJobs.remove(id)?.cancel()
                    serviceScope.launch {
                        val existing = db.downloadDao().findById(id) ?: return@launch
                        db.downloadDao().upsert(existing.copy(status = "paused", speedBps = 0L))
                        scheduleNext()
                    }
                }
            }
            ACTION_CANCEL -> {
                if (id != null) {
                    activeJobs.remove(id)?.cancel()
                    getPartFile(id).delete()
                    serviceScope.launch {
                        val existing = db.downloadDao().findById(id) ?: return@launch
                        db.downloadDao().upsert(existing.copy(status = "cancelled", speedBps = 0L))
                        scheduleNext()
                    }
                }
            }
        }
        return START_STICKY
    }

    private suspend fun scheduleNext() {
        val settings = settingsStore.settingsFlow.first()
        val all = db.downloadDao().observeAll().first()
        val queued = all.filter { it.status == "queued" }
        val available = (settings.maxSimultaneous - activeJobs.size).coerceAtLeast(0)

        for (item in queued.take(available)) {
            if (settings.wifiOnly && !FormatUtils.isOnWifi(this)) {
                db.downloadDao().upsert(
                    item.copy(status = "paused", errorMessage = getString(R.string.wifi_only_blocked))
                )
                continue
            }
            launchDownload(item, settings.notificationsEnabled)
        }

        if (activeJobs.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun launchDownload(item: DownloadEntity, showNotifications: Boolean) {
        if (activeJobs.containsKey(item.id)) return
        val job = serviceScope.launch {
            val partFile = getPartFile(item.id)
            var downloaded = if (partFile.exists()) partFile.length() else 0L

            try {
                db.downloadDao().upsert(item.copy(status = "downloading", errorMessage = null))
                val reqBuilder = Request.Builder().url(item.url)
                if (downloaded > 0L) {
                    reqBuilder.header("Range", "bytes=$downloaded-")
                }

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }

                    val append = response.code == 206 && downloaded > 0L
                    if (!append && downloaded > 0L) {
                        downloaded = 0L
                        partFile.delete()
                    }

                    val body = response.body ?: throw IllegalStateException("Empty body")
                    val contentType = body.contentType()?.toString() ?: "application/octet-stream"
                    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(contentType.substringBefore(';'))
                    val baseName = item.fileName.ifBlank { "download_${System.currentTimeMillis()}" }
                    val fileName = if (baseName.contains('.') || ext.isNullOrBlank()) baseName else "$baseName.$ext"
                    val total = if (body.contentLength() > 0) downloaded + body.contentLength() else -1L
                    val fileType = FormatUtils.classifyFileType(contentType, fileName)

                    var lastTick = System.currentTimeMillis()
                    var tickBytes = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile, append).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                tickBytes += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastTick
                                if (elapsed >= 350L) {
                                    val speed = (tickBytes * 1000L) / elapsed
                                    lastTick = now
                                    tickBytes = 0L
                                    db.downloadDao().upsert(
                                        item.copy(
                                            fileName = fileName,
                                            mimeType = contentType.substringBefore(';'),
                                            fileType = fileType,
                                            status = "downloading",
                                            receivedBytes = downloaded,
                                            totalBytes = total,
                                            speedBps = speed
                                        )
                                    )
                                    if (showNotifications) {
                                        val pct = if (total > 0) ((downloaded * 100L) / total).toInt() else -1
                                        NotificationManagerCompat.from(this@DownloadForegroundService)
                                            .notify(
                                                item.id.hashCode(),
                                                buildProgressNotification(fileName, pct, FormatUtils.formatSpeed(speed))
                                            )
                                    }
                                }
                            }
                        }
                    }

                    val savedUri = saveToDownloads(partFile, fileName, contentType.substringBefore(';'), item.folder)
                    partFile.delete()

                    db.downloadDao().upsert(
                        item.copy(
                            fileName = fileName,
                            mimeType = contentType.substringBefore(';'),
                            fileType = fileType,
                            status = "completed",
                            receivedBytes = downloaded,
                            totalBytes = downloaded,
                            speedBps = 0L,
                            localUri = savedUri?.toString(),
                            completedAt = System.currentTimeMillis()
                        )
                    )

                    if (showNotifications) {
                        NotificationManagerCompat.from(this@DownloadForegroundService)
                            .notify(item.id.hashCode(), buildCompletedNotification(fileName))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                db.downloadDao().upsert(
                    item.copy(
                        status = "failed",
                        receivedBytes = downloaded,
                        speedBps = 0L,
                        errorMessage = e.message ?: "Download failed"
                    )
                )
            } finally {
                activeJobs.remove(item.id)
                scheduleNext()
            }
        }
        activeJobs[item.id] = job
    }

    private fun saveToDownloads(source: File, fileName: String, mimeType: String, folder: String): Uri? {
        val relativePath = if (folder.startsWith("Downloads/")) {
            Environment.DIRECTORY_DOWNLOADS + "/" + folder.removePrefix("Downloads/")
        } else {
            Environment.DIRECTORY_DOWNLOADS + "/MyHelper"
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            uri
        } else {
            val targetDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "MyHelper")
            targetDir.mkdirs()
            val dest = File(targetDir, fileName)
            source.copyTo(dest, overwrite = true)
            Uri.fromFile(dest)
        }
    }

    private fun getPartFile(id: String): File = File(filesDir, "parts/$id.part").also { it.parentFile?.mkdirs() }

    private fun buildProgressNotification(title: String, percent: Int, speedText: String) =
        NotificationCompat.Builder(this, MyHelperApplication.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(speedText.ifBlank { getString(R.string.status_downloading) })
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    private fun buildCompletedNotification(title: String) =
        NotificationCompat.Builder(this, MyHelperApplication.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(getString(R.string.status_completed))
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    1,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val NOTIFICATION_ID_BASE = 2001
        const val ACTION_START = "com.myhelper.app.action.START"
        const val ACTION_PAUSE = "com.myhelper.app.action.PAUSE"
        const val ACTION_RESUME = "com.myhelper.app.action.RESUME"
        const val ACTION_RETRY = "com.myhelper.app.action.RETRY"
        const val ACTION_CANCEL = "com.myhelper.app.action.CANCEL"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_URL = "extra_url"

        fun enqueue(context: Context, id: String, url: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_URL, url)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String, id: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                this.action = action
                putExtra(EXTRA_ID, id)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
