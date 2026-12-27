package com.myhelper.app.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlin.math.ln
import kotlin.math.pow

object FormatUtils {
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

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
