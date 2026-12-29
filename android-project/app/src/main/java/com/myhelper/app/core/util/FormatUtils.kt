package com.myhelper.app.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object FormatUtils {
    private val UNSUPPORTED_VIDEO_HOSTS = setOf(
        "youtube.com",
        "youtu.be",
        "facebook.com",
        "fb.watch",
        "fb.com",
        "instagram.com",
        "tiktok.com",
        "twitter.com",
        "x.com",
        "vimeo.com",
        "dailymotion.com",
        "threads.net",
        "reddit.com"
    )

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "webm", "mkv", "mov", "avi", "mp3", "m4a", "wav", "ogg", "flac",
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "avif",
        "pdf", "zip", "rar", "7z", "apk", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv"
    )

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceAtMost(units.lastIndex)
        val value = bytes / 1024.0.pow(exp.toDouble())
        return if (exp == 0 || value >= 100) {
            "%.0f %s".format(value, units[exp])
        } else {
            "%.1f %s".format(value, units[exp])
        }
    }

    fun formatSpeed(bps: Long): String = "${formatBytes(bps)}/s"

    fun formatDuration(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        val hours = sec / 3600L
        val minutes = (sec % 3600L) / 60L
        val seconds = sec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun classifyFileType(mimeType: String, fileName: String): String {
        val m = mimeType.lowercase()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            m.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> "image"
            m.startsWith("video/") || m.startsWith("audio/") || ext in listOf("mp4", "mkv", "webm", "mp3", "m4a", "wav") -> "media"
            m.contains("pdf") || m.startsWith("text/") || ext in listOf("pdf", "doc", "docx", "txt", "csv", "xls", "xlsx") -> "document"
            else -> "other"
        }
    }

    fun isUnsupportedVideoPageUrl(rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        val pathExt = uri.lastPathSegment
            ?.substringAfterLast('.', "")
            ?.lowercase()
            .orEmpty()
        if (pathExt in DIRECT_MEDIA_EXTENSIONS) return false
        return UNSUPPORTED_VIDEO_HOSTS.any { blocked ->
            host == blocked || host.endsWith(".$blocked")
        }
    }

    fun isHtmlContentType(contentType: String?): Boolean {
        val mime = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return mime == "text/html" || mime == "application/xhtml+xml"
    }

    fun looksLikeHtmlPrefix(bytes: ByteArray, length: Int): Boolean {
        if (length <= 0) return false
        val sample = String(bytes, 0, length.coerceAtMost(512), Charsets.UTF_8)
            .trimStart()
            .lowercase()
        return sample.startsWith("<!doctype html") ||
            sample.startsWith("<html") ||
            sample.startsWith("<head") ||
            sample.startsWith("<!--") && sample.contains("<html")
    }

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
