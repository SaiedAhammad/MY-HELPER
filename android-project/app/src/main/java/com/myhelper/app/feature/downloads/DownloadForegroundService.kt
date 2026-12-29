package com.myhelper.app.feature.downloads

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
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
    private val requestedQualities = ConcurrentHashMap<String, String>()
    private val requestedTitles = ConcurrentHashMap<String, String>()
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
                val quality = intent.getStringExtra(EXTRA_QUALITY)
                val customTitle = intent.getStringExtra(EXTRA_CUSTOM_TITLE)
                val sourcePlatform = intent.getStringExtra(EXTRA_SOURCE_PLATFORM)
                if (id != null) {
                    if (!quality.isNullOrBlank()) {
                        requestedQualities[id] = quality
                    }
                    if (!customTitle.isNullOrBlank()) {
                        requestedTitles[id] = customTitle
                    }
                    startForeground(
                        NOTIFICATION_ID_BASE,
                        buildProgressNotification(
                            title = if (!sourcePlatform.isNullOrBlank()) "$sourcePlatform · ${customTitle ?: "File"}" else (customTitle ?: "Downloading…"),
                            percent = -1,
                            detailText = getString(R.string.status_downloading)
                        )
                    )
                    serviceScope.launch {
                        if (action == ACTION_RETRY) {
                            getPartFile(id).delete()
                            getYtDlpDir(id).deleteRecursively()
                            val existing = db.downloadDao().findById(id)
                            if (existing != null) {
                                db.downloadDao().upsert(existing.copy(status = "queued", errorMessage = null, speedBps = 0L))
                            }
                        } else if (action == ACTION_RESUME) {
                            val existing = db.downloadDao().findById(id)
                            if (existing != null) {
                                db.downloadDao().upsert(existing.copy(status = "queued", errorMessage = null))
                            }
                        }
                        if (url != null && db.downloadDao().findById(id) == null) {
                            val settings = settingsStore.settingsFlow.first()
                            val isThumb = quality.equals("thumbnail", ignoreCase = true)
                            val fallbackName = if (!customTitle.isNullOrBlank()) {
                                if (isThumb) "$customTitle - thumbnail.jpg" else customTitle
                            } else {
                                Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() && it != "watch" }
                                    ?: "${sourcePlatform ?: YtDlpEngine.detectSourcePlatform(url)}_${System.currentTimeMillis()}"
                            }
                            db.downloadDao().upsert(
                                DownloadEntity(
                                    id = id,
                                    url = url,
                                    fileName = fallbackName,
                                    mimeType = if (isThumb) "image/jpeg" else "application/octet-stream",
                                    fileType = when {
                                        isThumb -> "image"
                                        FormatUtils.isUnsupportedVideoPageUrl(url) -> "media"
                                        else -> FormatUtils.classifyFileType("", fallbackName)
                                    },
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
                    YtDlpEngine.cancel(id)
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
                    YtDlpEngine.cancel(id)
                    activeJobs.remove(id)?.cancel()
                    getPartFile(id).delete()
                    getYtDlpDir(id).deleteRecursively()
                    requestedQualities.remove(id)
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
            val quality = requestedQualities[item.id] ?: settings.defaultQuality
            launchDownload(item, quality, settings.notificationsEnabled)
        }

        if (activeJobs.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun launchDownload(item: DownloadEntity, quality: String, showNotifications: Boolean) {
        if (activeJobs.containsKey(item.id)) return
        val job = serviceScope.launch {
            val partFile = getPartFile(item.id)
            var downloaded = if (partFile.exists()) partFile.length() else 0L

            try {
                // Known video/social links or explicit thumbnail/audio requests go straight to native yt-dlp + ffmpeg engine
                if (FormatUtils.isUnsupportedVideoPageUrl(item.url) ||
                    quality.equals("thumbnail", ignoreCase = true) ||
                    quality.equals("audio", ignoreCase = true)
                ) {
                    downloadWithYtDlp(item, quality, showNotifications)
                    return@launch
                }

                db.downloadDao().upsert(item.copy(status = "downloading", errorMessage = null))
                val reqBuilder = Request.Builder()
                    .url(item.url)
                    .header("User-Agent", "MyHelper/1.0 (Personal Downloader)")
                if (downloaded > 0L) {
                    reqBuilder.header("Range", "bytes=$downloaded-")
                }

                var shouldFallbackToYtDlp = false
                var fallbackUrl = item.url

                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        // Some video sites return 403 to raw OkHttp; try yt-dlp as fallback
                        if (response.code == 403 || response.code == 405) {
                            shouldFallbackToYtDlp = true
                            return@use
                        }
                        throw IllegalStateException("HTTP ${response.code}")
                    }

                    val finalUrl = response.request.url.toString()
                    fallbackUrl = finalUrl
                    if (FormatUtils.isUnsupportedVideoPageUrl(finalUrl)) {
                        partFile.delete()
                        shouldFallbackToYtDlp = true
                        return@use
                    }

                    val append = response.code == 206 && downloaded > 0L
                    if (!append && downloaded > 0L) {
                        downloaded = 0L
                        partFile.delete()
                    }

                    val body = response.body ?: throw IllegalStateException("Empty body")
                    val contentType = body.contentType()?.toString()
                        ?: response.header("Content-Type")
                        ?: "application/octet-stream"
                    val mime = contentType.substringBefore(';').trim().lowercase()

                    if (FormatUtils.isHtmlContentType(mime)) {
                        partFile.delete()
                        shouldFallbackToYtDlp = true
                        return@use
                    }

                    val fileName = resolveFileName(
                        contentDisposition = response.header("Content-Disposition"),
                        finalUrl = finalUrl,
                        fallback = item.fileName,
                        mime = mime
                    )
                    val total = if (body.contentLength() > 0) downloaded + body.contentLength() else -1L
                    val fileType = FormatUtils.classifyFileType(mime, fileName)

                    var lastTick = System.currentTimeMillis()
                    var tickBytes = 0L
                    var checkedPrefix = append

                    body.byteStream().use { input ->
                        FileOutputStream(partFile, append).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break

                                if (!checkedPrefix) {
                                    checkedPrefix = true
                                    val mayBeWebpage = mime.isBlank() ||
                                        mime == "application/octet-stream" ||
                                        mime == "text/plain"
                                    if (mayBeWebpage && FormatUtils.looksLikeHtmlPrefix(buffer, read)) {
                                        shouldFallbackToYtDlp = true
                                        return@use
                                    }
                                }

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
                                            mimeType = mime,
                                            fileType = fileType,
                                            status = "downloading",
                                            receivedBytes = downloaded,
                                            totalBytes = total,
                                            speedBps = speed
                                        )
                                    )
                                    if (showNotifications) {
                                        val pct = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else -1
                                        val detail = if (total > 0) {
                                            val remaining = (total - downloaded).coerceAtLeast(0L)
                                            "${FormatUtils.formatBytes(downloaded)} / ${FormatUtils.formatBytes(total)} · ${FormatUtils.formatBytes(remaining)} left · ${FormatUtils.formatSpeed(speed)}"
                                        } else {
                                            "${FormatUtils.formatBytes(downloaded)} · ${FormatUtils.formatSpeed(speed)}"
                                        }
                                        safePostNotification(
                                            item.id.hashCode(),
                                            buildProgressNotification(fileName, pct, detail)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (shouldFallbackToYtDlp) {
                        partFile.delete()
                        return@use
                    }

                    val (savedUri, savedFolder) = saveToMediaOrDownloads(partFile, fileName, mime, item.folder)
                    partFile.delete()

                    db.downloadDao().upsert(
                        item.copy(
                            fileName = fileName,
                            mimeType = mime,
                            fileType = fileType,
                            status = "completed",
                            receivedBytes = downloaded,
                            totalBytes = downloaded,
                            speedBps = 0L,
                            localUri = savedUri?.toString(),
                            folder = savedFolder,
                            completedAt = System.currentTimeMillis()
                        )
                    )

                    if (showNotifications) {
                        safePostNotification(
                            item.id.hashCode(),
                            buildCompletedNotification(fileName, downloaded)
                        )
                    }
                }

                if (shouldFallbackToYtDlp) {
                    downloadWithYtDlp(item.copy(url = fallbackUrl), quality, showNotifications)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                partFile.delete()
                getYtDlpDir(item.id).deleteRecursively()
                db.downloadDao().upsert(
                    item.copy(
                        status = "failed",
                        receivedBytes = 0L,
                        speedBps = 0L,
                        errorMessage = e.message?.take(220) ?: getString(R.string.status_failed)
                    )
                )
            } finally {
                activeJobs.remove(item.id)
                scheduleNext()
            }
        }
        activeJobs[item.id] = job
    }

    private suspend fun downloadWithYtDlp(
        item: DownloadEntity,
        quality: String,
        showNotifications: Boolean
    ) {
        val outputDir = getYtDlpDir(item.id)
        db.downloadDao().upsert(
            item.copy(
                fileType = "media",
                status = "downloading",
                receivedBytes = 0L,
                totalBytes = 100L,
                speedBps = 0L,
                errorMessage = null
            )
        )
        val platformLabel = YtDlpEngine.detectSourcePlatform(item.url)
        val notifTitle = "$platformLabel · ${item.fileName}"
        if (showNotifications) {
            safePostNotification(item.id.hashCode(), buildProgressNotification(notifTitle, 0, getString(R.string.status_downloading)))
        }

        var lastNotifyMs = 0L
        val customTitle = requestedTitles[item.id]
        val resultFile = YtDlpEngine.execute(
            context = this,
            processId = item.id,
            url = item.url,
            outputDir = outputDir,
            quality = quality,
            customTitle = customTitle
        ) { percent, rawLine ->
            val now = System.currentTimeMillis()
            if (now - lastNotifyMs >= 450L || percent >= 100) {
                lastNotifyMs = now
                val detail = formatYtDlpProgressDetail(percent, rawLine)
                serviceScope.launch {
                    db.downloadDao().upsert(
                        item.copy(
                            fileType = if (quality.equals("thumbnail", ignoreCase = true)) "image" else "media",
                            status = "downloading",
                            receivedBytes = percent.toLong(),
                            totalBytes = 100L,
                            speedBps = 0L,
                            errorMessage = null
                        )
                    )
                }
                if (showNotifications) {
                    safePostNotification(item.id.hashCode(), buildProgressNotification(notifTitle, percent, detail))
                }
            }
        }
        requestedTitles.remove(item.id)

        val ext = resultFile.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "mp4" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "application/octet-stream"
            }
        val fileName = resultFile.name
        val fileSize = resultFile.length()
        val fileType = FormatUtils.classifyFileType(mime, fileName)

        val (savedUri, savedFolder) = saveToMediaOrDownloads(resultFile, fileName, mime, item.folder)
        outputDir.deleteRecursively()
        requestedQualities.remove(item.id)

        db.downloadDao().upsert(
            item.copy(
                fileName = fileName,
                mimeType = mime,
                fileType = fileType,
                status = "completed",
                receivedBytes = fileSize,
                totalBytes = fileSize,
                speedBps = 0L,
                localUri = savedUri?.toString(),
                folder = savedFolder,
                errorMessage = null,
                completedAt = System.currentTimeMillis()
            )
        )

        if (showNotifications) {
            safePostNotification(
                item.id.hashCode(),
                buildCompletedNotification("$platformLabel · $fileName", fileSize)
            )
        }
    }

    private fun saveToMediaOrDownloads(
        source: File,
        fileName: String,
        mimeType: String,
        preferredFolder: String
    ): Pair<Uri?, String> {
        val lowerMime = mimeType.lowercase()
        val subFolder = preferredFolder
            .removePrefix("Downloads/")
            .removePrefix("Movies/")
            .removePrefix("Pictures/")
            .removePrefix("Music/")
            .trim('/')
            .ifBlank { "MyHelper" }

        val (dirType, collectionUri, folderLabel) = when {
            lowerMime.startsWith("video/") -> Triple(
                Environment.DIRECTORY_MOVIES,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else null,
                "Movies/$subFolder"
            )
            lowerMime.startsWith("image/") -> Triple(
                Environment.DIRECTORY_PICTURES,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else null,
                "Pictures/$subFolder"
            )
            lowerMime.startsWith("audio/") -> Triple(
                Environment.DIRECTORY_MUSIC,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else null,
                "Music/$subFolder"
            )
            else -> Triple(
                Environment.DIRECTORY_DOWNLOADS,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Downloads.EXTERNAL_CONTENT_URI else null,
                "Downloads/$subFolder"
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val primaryUri = insertMediaStoreFile(source, fileName, mimeType, collectionUri!!, "$dirType/$subFolder")
            if (primaryUri != null) {
                return primaryUri to folderLabel
            }
            // Fallback to Downloads if OEM MediaStore rejects a specific container format
            val fallbackUri = insertMediaStoreFile(
                source,
                fileName,
                mimeType,
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
            )
            return fallbackUri to "Downloads/$subFolder"
        }

        val targetDir = File(Environment.getExternalStoragePublicDirectory(dirType), subFolder)
        targetDir.mkdirs()
        val dest = File(targetDir, fileName)
        source.copyTo(dest, overwrite = true)
        MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
        return Uri.fromFile(dest) to folderLabel
    }

    private fun insertMediaStoreFile(
        source: File,
        fileName: String,
        mimeType: String,
        collectionUri: Uri,
        relativePath: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(collectionUri, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private fun resolveFileName(
        contentDisposition: String?,
        finalUrl: String,
        fallback: String,
        mime: String
    ): String {
        if (!contentDisposition.isNullOrBlank()) {
            val utfMatch = Regex("filename\\*\\s*=\\s*(?:UTF-8'')?([^;\\n]+)", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!utfMatch.isNullOrBlank()) {
                val cleaned = runCatching { Uri.decode(utfMatch.trim().trim('"', '\'')) }
                    .getOrDefault(utfMatch.trim().trim('"', '\''))
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[<>:\"/\\\\|?*\\x00-\\x1F]"), "_")
                    .trim()
                if (cleaned.isNotBlank()) return cleaned
            }
            val asciiMatch = Regex("filename\\s*=\\s*\"?([^\";\\n]+)\"?", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!asciiMatch.isNullOrBlank()) {
                val cleaned = asciiMatch.trim()
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[<>:\"/\\\\|?*\\x00-\\x1F]"), "_")
                    .trim()
                if (cleaned.isNotBlank()) return cleaned
            }
        }

        val urlBase = runCatching { Uri.parse(finalUrl).lastPathSegment }
            .getOrNull()
            ?.replace(Regex("[<>:\"/\\\\|?*\\x00-\\x1F]"), "_")
            ?.trim()
            .orEmpty()
        val base = urlBase.ifBlank { fallback.ifBlank { "download_${System.currentTimeMillis()}" } }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        return if (base.contains('.') || ext.isNullOrBlank()) base else "$base.$ext"
    }

    private fun getPartFile(id: String): File = File(filesDir, "parts/$id.part").also { it.parentFile?.mkdirs() }

    private fun getYtDlpDir(id: String): File = File(cacheDir, "ytdl/$id").also { it.mkdirs() }

    private fun formatYtDlpProgressDetail(percent: Int, rawLine: String): String {
        val totalMatch = Regex("of\\s+~?([0-9.]+\\s*[KMGTP]?i?B)", RegexOption.IGNORE_CASE).find(rawLine)?.groupValues?.getOrNull(1)
        val speedMatch = Regex("at\\s+([0-9.]+\\s*[KMGTP]?i?B/s)", RegexOption.IGNORE_CASE).find(rawLine)?.groupValues?.getOrNull(1)
        val parts = mutableListOf<String>()
        if (totalMatch != null) {
            val totalClean = totalMatch.replace("iB", "B", ignoreCase = true)
            val totalNum = Regex("([0-9.]+)").find(totalClean)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val unit = Regex("[KMGTP]?B", RegexOption.IGNORE_CASE).find(totalClean)?.value?.uppercase().orEmpty()
            if (totalNum != null && percent in 0..100) {
                val doneVal = totalNum * (percent / 100.0)
                val leftVal = (totalNum - doneVal).coerceAtLeast(0.0)
                parts.add(String.format(java.util.Locale.US, "%.1f / %.1f %s (%.1f %s left)", doneVal, totalNum, unit, leftVal, unit))
            } else {
                parts.add("$percent% · $totalClean")
            }
        } else {
            parts.add("$percent%")
        }
        if (speedMatch != null) {
            parts.add(speedMatch.replace("iB", "B", ignoreCase = true))
        }
        return parts.joinToString(" · ")
    }

    private fun openDownloadsPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_open_tab", "Downloads")
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun buildProgressNotification(title: String, percent: Int, detailText: String) =
        NotificationCompat.Builder(this, MyHelperApplication.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(detailText.ifBlank { getString(R.string.status_downloading) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailText.ifBlank { getString(R.string.status_downloading) }))
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openDownloadsPendingIntent(20))
            .build()

    private fun buildCompletedNotification(title: String, sizeBytes: Long) =
        NotificationCompat.Builder(this, MyHelperApplication.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.download_complete_notif_title))
            .setContentText(
                if (sizeBytes > 0L) "$title · ${FormatUtils.formatBytes(sizeBytes)}" else title
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    if (sizeBytes > 0L) "$title\n${FormatUtils.formatBytes(sizeBytes)}" else title
                )
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openDownloadsPendingIntent(21))
            .build()

    private fun safePostNotification(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching { NotificationManagerCompat.from(this).notify(id, notification) }
    }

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
        const val EXTRA_QUALITY = "extra_quality"
        const val EXTRA_CUSTOM_TITLE = "extra_custom_title"
        const val EXTRA_SOURCE_PLATFORM = "extra_source_platform"

        fun enqueue(
            context: Context,
            id: String,
            url: String,
            quality: String = "best",
            customTitle: String? = null,
            sourcePlatform: String? = null
        ) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_QUALITY, quality)
                if (!customTitle.isNullOrBlank()) putExtra(EXTRA_CUSTOM_TITLE, customTitle)
                if (!sourcePlatform.isNullOrBlank()) putExtra(EXTRA_SOURCE_PLATFORM, sourcePlatform)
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
