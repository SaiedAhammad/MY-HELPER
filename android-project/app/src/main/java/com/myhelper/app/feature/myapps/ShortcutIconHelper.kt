package com.myhelper.app.feature.myapps

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.myhelper.app.MainActivity
import com.myhelper.app.R
import com.myhelper.app.core.data.WebAppEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URL
import java.util.concurrent.TimeUnit

object ShortcutIconHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun primaryFaviconUrl(siteUrl: String): String {
        val host = runCatching {
            Uri.parse(siteUrl).host?.removePrefix("www.").orEmpty()
        }.getOrDefault("")
        if (host.isBlank()) return ""
        return "https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=256"
    }

    suspend fun pinAppWithRealIcon(context: Context, app: WebAppEntity) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.shortcut_unsupported, Toast.LENGTH_SHORT).show()
            }
            return
        }
        val (bitmap, usedRealIcon) = withContext(Dispatchers.IO) {
            fetchWebsiteIconBitmap(app.name, app.url, app.colorHex)
        }
        withContext(Dispatchers.Main) {
            val shortcutIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(app.url)
                putExtra("open_web_app_url", app.url)
                putExtra("open_web_app_name", app.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val iconCompat = IconCompat.createWithAdaptiveBitmap(bitmap)
            // Use v2 ID so previously pinned robot-icon shortcuts are cleanly replaced
            val shortcutId = "webapp_v2_${app.id}"
            val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
                .setShortLabel(app.name.take(24))
                .setLongLabel(app.name)
                .setIcon(iconCompat)
                .setIntent(shortcutIntent)
                .build()

            // Also update in case this shortcut was already pinned before
            runCatching {
                ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut))
            }
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            val toastMsg = if (usedRealIcon) {
                context.getString(R.string.shortcut_pinned_toast, app.name)
            } else {
                context.getString(R.string.shortcut_pinned_fallback_toast, app.name)
            }
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchWebsiteIconBitmap(
        name: String,
        siteUrl: String,
        colorHex: Long
    ): Pair<Bitmap, Boolean> {
        val normalizedUrl = if (siteUrl.startsWith("http://") || siteUrl.startsWith("https://")) {
            siteUrl
        } else {
            "https://$siteUrl"
        }
        val candidates = buildCandidateIconUrls(normalizedUrl)
        var bestSmall: Bitmap? = null
        for (iconUrl in candidates) {
            val decoded = downloadBitmap(iconUrl) ?: continue
            if (decoded.width >= 64 && decoded.height >= 64) {
                return renderAdaptiveSquareBitmap(decoded) to true
            }
            if (decoded.width >= 24 && decoded.height >= 24 && bestSmall == null) {
                bestSmall = decoded
            }
        }
        if (bestSmall != null) {
            return renderAdaptiveSquareBitmap(bestSmall) to true
        }
        return renderMonogramAdaptiveBitmap(name, colorHex) to false
    }

    private fun buildCandidateIconUrls(siteUrl: String): List<String> {
        val out = LinkedHashSet<String>()
        val parsed = runCatching { Uri.parse(siteUrl) }.getOrNull()
        val host = parsed?.host?.removePrefix("www.").orEmpty()
        val origin = if (parsed?.scheme != null && parsed.host != null) {
            "${parsed.scheme}://${parsed.host}"
        } else ""

        // 1. Inspect HTML <head> for apple-touch-icon, PNG icon, or og:image
        runCatching {
            val req = Request.Builder()
                .url(siteUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/128.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val html = res.body?.string()?.take(48_000).orEmpty()
                    extractLinkIcons(html, siteUrl).forEach { out.add(it) }
                }
            }
        }

        // 2. High-res PNG icon services (reliable across Android BitmapFactory without .ico bugs)
        if (host.isNotBlank()) {
            out.add("https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=256")
            out.add("https://icon.horse/icon/$host")
            out.add("https://icons.duckduckgo.com/ip3/$host.ico")
        }
        if (origin.isNotBlank()) {
            out.add("$origin/apple-touch-icon.png")
            out.add("$origin/apple-touch-icon-precomposed.png")
            out.add("$origin/favicon.png")
            out.add("$origin/favicon.ico")
        }
        return out.toList()
    }

    private fun extractLinkIcons(html: String, baseUrl: String): List<String> {
        val tagRegex = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
        val relRegex = Regex("rel\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        val hrefRegex = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        val sizesRegex = Regex("sizes\\s*=\\s*[\"'](\\d+)x\\d+[\"']", RegexOption.IGNORE_CASE)

        val prioritized = ArrayList<Pair<Int, String>>()
        for (match in tagRegex.findAll(html)) {
            val tag = match.value
            val rel = relRegex.find(tag)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
            if (!rel.contains("icon")) continue
            val href = hrefRegex.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (href.isBlank() || href.startsWith("data:") || href.endsWith(".svg", ignoreCase = true)) continue
            val resolved = runCatching { URL(URL(baseUrl), href).toString() }.getOrNull() ?: continue
            val sizeScore = sizesRegex.find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val priority = when {
                rel.contains("apple-touch-icon") && sizeScore >= 120 -> 0
                rel.contains("apple-touch-icon") -> 1
                resolved.endsWith(".png", ignoreCase = true) && sizeScore >= 64 -> 2
                resolved.endsWith(".png", ignoreCase = true) -> 3
                else -> 4
            }
            prioritized.add(priority to resolved)
        }
        return prioritized.sortedBy { it.first }.map { it.second }
    }

    private fun downloadBitmap(url: String): Bitmap? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val contentType = res.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("svg") || contentType.contains("text/html")) return@use null
                val bytes = res.body?.bytes() ?: return@use null
                if (bytes.size < 120) return@use null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }

    /**
     * Adaptive bitmap canvas is 108dp scaled to 288px.
     * Keep the main logo centered inside the inner 66% safe zone so launchers never clip it.
     */
    private fun renderAdaptiveSquareBitmap(src: Bitmap): Bitmap {
        val size = 288
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Fill edge-to-edge white background (or corner sample color if opaque square logo)
        val cornerBg = sampleEdgeBackgroundColor(src)
        canvas.drawColor(cornerBg)

        val isFullBleed = cornerBg != android.graphics.Color.WHITE
        val innerRatio = if (isFullBleed) 0.72f else 0.64f
        val avail = size * innerRatio
        val scale = minOf(avail / src.width.toFloat(), avail / src.height.toFloat())
        val drawW = src.width * scale
        val drawH = src.height * scale
        val left = (size - drawW) / 2f
        val top = (size - drawH) / 2f
        val dst = RectF(left, top, left + drawW, top + drawH)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, null, dst, bmpPaint)
        return out
    }

    private fun sampleEdgeBackgroundColor(src: Bitmap): Int {
        return runCatching {
            val px = src.getPixel(1.coerceAtMost(src.width - 1), 1.coerceAtMost(src.height - 1))
            val alpha = android.graphics.Color.alpha(px)
            if (alpha >= 240) px else android.graphics.Color.WHITE
        }.getOrDefault(android.graphics.Color.WHITE)
    }

    private fun renderMonogramAdaptiveBitmap(name: String, colorHex: Long): Bitmap {
        val size = 288
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(colorHex.toInt())

        val letter = name.trim().take(1).uppercase().ifEmpty { "A" }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 112f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bounds = Rect()
        textPaint.getTextBounds(letter, 0, letter.length, bounds)
        val y = size / 2f + bounds.height() / 2f - bounds.bottom / 2f
        canvas.drawText(letter, size / 2f, y, textPaint)
        return out
    }
}
