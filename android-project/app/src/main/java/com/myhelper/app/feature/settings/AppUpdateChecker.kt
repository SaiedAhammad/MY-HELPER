package com.myhelper.app.feature.settings

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.myhelper.app.BuildConfig
import com.myhelper.app.MainActivity
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val repo: String,
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val releaseHtmlUrl: String,
    val isUpdateAvailable: Boolean,
    val isPrivateRepoError: Boolean = false
)

object AppUpdateChecker {
    const val DEFAULT_GITHUB_REPO = "SaiedAhammad/MY-HELPER"
    const val CHANNEL_UPDATES = "myhelper_updates"
    const val EXTRA_SHOW_UPDATE_DIALOG = "extra_show_update_dialog"
    private const val NOTIFICATION_ID_UPDATE = 4201

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun resolveRepo(rawOverride: String? = null): String {
        val candidate = rawOverride?.trim().orEmpty()
            .ifBlank { BuildConfig.GITHUB_REPO.trim() }
            .ifBlank { DEFAULT_GITHUB_REPO }
        return parseRepoSlug(candidate) ?: DEFAULT_GITHUB_REPO
    }

    fun parseRepoSlug(input: String): String? {
        val cleaned = input.trim()
            .replace(Regex("^https?://(www\\.)?github\\.com/", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\.git$", RegexOption.IGNORE_CASE), "")
            .trim('/')
        val parts = cleaned.split('/')
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        val valid = Regex("^[A-Za-z0-9_.-]+$")
        if (!valid.matches(owner) || !valid.matches(repo)) return null
        return "$owner/$repo"
    }

    fun isNewerVersion(remoteRaw: String, currentRaw: String = BuildConfig.VERSION_NAME): Boolean {
        val remoteClean = remoteRaw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        val currentClean = currentRaw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (remoteClean.isBlank()) return false
        if (remoteClean == currentClean) return false

        val remoteParts = remoteClean.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val currentParts = currentClean.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        if (remoteParts.isEmpty() || currentParts.isEmpty()) {
            return remoteClean != currentClean
        }
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    suspend fun check(
        repoOverride: String? = null,
        tokenOverride: String? = null
    ): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = resolveRepo(repoOverride)
            val token = tokenOverride?.trim().orEmpty()
            val cacheBust = System.currentTimeMillis()
            val latestJson = fetchReleaseJson("https://api.github.com/repos/$repo/releases/latest?t=$cacheBust", token)
                ?: fetchFirstFromList("https://api.github.com/repos/$repo/releases?per_page=10&t=$cacheBust", token)

            if (latestJson == null) {
                // Fallback: zero rate-limit 302 redirect on github.com/<repo>/releases/latest
                val redirectedTag = fetchLatestTagViaRedirect(repo)
                if (!redirectedTag.isNullOrBlank()) {
                    val v = redirectedTag.removePrefix("v").removePrefix("V")
                    return@runCatching ReleaseUpdateInfo(
                        repo = repo,
                        tagName = redirectedTag,
                        versionName = v,
                        releaseName = "My Helper $redirectedTag",
                        releaseNotes = "Tap Download to install the latest APK release from GitHub.",
                        apkUrl = "https://github.com/$repo/releases/latest/download/MyHelper-latest.apk",
                        releaseHtmlUrl = "https://github.com/$repo/releases/tag/$redirectedTag",
                        isUpdateAvailable = isNewerVersion(v, BuildConfig.VERSION_NAME),
                        isPrivateRepoError = false
                    )
                }
                return@runCatching ReleaseUpdateInfo(
                    repo = repo,
                    tagName = "v${BuildConfig.VERSION_NAME}",
                    versionName = BuildConfig.VERSION_NAME,
                    releaseName = "My Helper",
                    releaseNotes = "Repository appears to be Private or has no published Release yet.",
                    apkUrl = "https://github.com/$repo/releases",
                    releaseHtmlUrl = "https://github.com/$repo/releases",
                    isUpdateAvailable = false,
                    isPrivateRepoError = true
                )
            }

            val tagName = latestJson.optString("tag_name", "").trim()
            val versionName = tagName.removePrefix("v").removePrefix("V").ifBlank {
                latestJson.optString("name", "").trim().removePrefix("v").removePrefix("V")
            }
            val releaseName = latestJson.optString("name", "").trim().ifBlank {
                if (versionName.isNotBlank()) "v$versionName" else tagName
            }
            val releaseNotes = latestJson.optString("body", "").trim()
            val htmlUrl = latestJson.optString("html_url", "https://github.com/$repo/releases").trim()

            var apkUrl = "https://github.com/$repo/releases/latest/download/MyHelper-latest.apk"
            val assets = latestJson.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                        apkUrl = url
                        if (name == "MyHelper-latest.apk") break
                    }
                }
            }

            ReleaseUpdateInfo(
                repo = repo,
                tagName = tagName.ifBlank { "v$versionName" },
                versionName = versionName.ifBlank { BuildConfig.VERSION_NAME },
                releaseName = releaseName,
                releaseNotes = releaseNotes,
                apkUrl = apkUrl,
                releaseHtmlUrl = htmlUrl,
                isUpdateAvailable = isNewerVersion(versionName, BuildConfig.VERSION_NAME),
                isPrivateRepoError = false
            )
        }
    }

    private fun fetchReleaseJson(url: String, token: String): JSONObject? {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "MyHelper-Android/${BuildConfig.VERSION_NAME}")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { res ->
                if (res.code == 404 || res.code == 403 || res.code == 401) return@use null
                if (!res.isSuccessful) return@use null
                val body = res.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }.getOrNull()
    }

    private fun fetchFirstFromList(url: String, token: String): JSONObject? {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "MyHelper-Android/${BuildConfig.VERSION_NAME}")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val body = res.body?.string().orEmpty()
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (!item.optBoolean("draft", false)) return@use item
                }
                if (arr.length() > 0) arr.optJSONObject(0) else null
            }
        }.getOrNull()
    }

    private fun fetchLatestTagViaRedirect(repo: String): String? {
        return runCatching {
            val noFollow = httpClient.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
            val req = Request.Builder()
                .url("https://github.com/$repo/releases/latest")
                .header("User-Agent", "MyHelper-Android/${BuildConfig.VERSION_NAME}")
                .build()
            noFollow.newCall(req).execute().use { res ->
                val loc = res.header("Location").orEmpty()
                val idx = loc.indexOf("/releases/tag/")
                if (idx >= 0) loc.substring(idx + "/releases/tag/".length).substringBefore('?').substringBefore('#').trim()
                else null
            }
        }.getOrNull()
    }

    fun postUpdateNotification(context: Context, info: ReleaseUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_UPDATES,
            context.getString(R.string.github_updates_title),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.github_updates_hint)
        }
        manager.createNotificationChannel(channel)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_SHOW_UPDATE_DIALOG, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.update_notification_title, info.versionName)
        val notesPreview = info.releaseNotes
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(4)
            .joinToString("\n")
        val shortText = context.getString(
            R.string.update_current_vs_new,
            BuildConfig.VERSION_NAME,
            info.versionName
        )
        val bigText = if (notesPreview.isNotBlank()) "$shortText\n\n$notesPreview" else shortText

        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        manager.notify(NOTIFICATION_ID_UPDATE, notification)
    }

    fun clearUpdateNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_ID_UPDATE)
    }

    fun clearUpdateNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_ID_UPDATE)
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dlClient = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
            val req = Request.Builder().url(apkUrl).build()
            val apkFile = File(context.cacheDir, "updates/MyHelper-update.apk").apply {
                parentFile?.mkdirs()
            }
            dlClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty APK response")
                val contentType = body.contentType()?.toString().orEmpty()
                if (contentType.contains("text/html")) {
                    error("Sign in to GitHub in browser to download from a private repo.")
                }
                val total = body.contentLength()
                var received = 0L
                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                            received += read
                            if (total > 0L) {
                                onProgress(((received * 100L) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            apkFile
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            Toast.makeText(context, R.string.update_allow_install_perm, Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(installIntent) }
            .onFailure {
                Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_LONG).show()
            }
    }
}
