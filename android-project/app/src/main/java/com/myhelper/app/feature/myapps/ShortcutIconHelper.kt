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
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun primaryFaviconUrl(siteUrl: String): String {
        val host = runCatching {
            Uri.parse(siteUrl).host?.removePrefix("www.").orEmpty()
        }.getOrDefault("")
        if (host.isBlank()) return ""
        return "https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=192"
    }

    suspend fun pinAppWithRealIcon(context: Context, app: WebAppEntity) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.shortcut_unsupported, Toast.LENGTH_SHORT).show()
            }
            return
        }
        val bitmap = withContext(Dispatchers.IO) {
            fetchWebsiteIconBitmap(app.name, app.url, app.colorHex)
        }
        withContext(Dispatchers.Main) {
            val shortcutIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("open_web_app_url", app.url)
                putExtra("open_web_app_name", app.name)
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "webapp_${app.id}")
                .setShortLabel(app.name.take(24))
                .setLongLabel(app.name)
                .setIcon(IconCompat.createWithBitmap(bitmap))
                .setIntent(shortcutIntent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            Toast.makeText(context, context.getString(R.string.shortcut_pinned_toast, app.name), Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchWebsiteIconBitmap(name: String, siteUrl: String, colorHex: Long): Bitmap {
        val candidates = buildCandidateIconUrls(siteUrl)
        for (iconUrl in candidates) {
            val decoded = downloadBitmap(iconUrl)
            if (decoded != null && decoded.width >= 24 && decoded.height >= 24) {
                return renderCenteredLauncherBitmap(decoded)
            }
        }
        return renderMonogramBitmap(name, colorHex)
    }

    private fun buildCandidateIconUrls(siteUrl: String): List<String> {
        val out = LinkedHashSet<String>()
        val parsed = runCatching { Uri.parse(siteUrl) }.getOrNull()
        val host = parsed?.host?.removePrefix("www.").orEmpty()
        val origin = if (parsed?.scheme != null && parsed.host != null) {
            "${parsed.scheme}://${parsed.host}"
        } else ""

        // 1. Check HTML page for apple-touch-icon / high-res icon
        if (siteUrl.startsWith("http")) {
            runCatching {
                val req = Request.Builder()
                    .url(siteUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val html = res.body?.string()?.take(24_000).orEmpty()
                        extractLinkIcons(html, siteUrl).forEach { out.add(it) }
                    }
                }
            }
        }

        // 2. High-res favicon aggregators & standard paths
        if (host.isNotBlank()) {
            out.add("https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=192")
            out.add("https://icons.duckduckgo.com/ip3/$host.ico")
        }
        if (origin.isNotBlank()) {
            out.add("$origin/apple-touch-icon.png")
            out.add("$origin/favicon.ico")
        }
        return out.toList()
    }

    private fun extractLinkIcons(html: String, baseUrl: String): List<String> {
        val found = ArrayList<String>()
        val tagRegex = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
        val relRegex = Regex("rel\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        val hrefRegex = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

        val prioritized = ArrayList<Pair<Int, String>>()
        for (match in tagRegex.findAll(html)) {
            val tag = match.value
            val rel = relRegex.find(tag)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
            if (!rel.contains("icon")) continue
            val href = hrefRegex.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (href.isBlank() || href.startsWith("data:")) continue
            val resolved = runCatching { URL(URL(baseUrl), href).toString() }.getOrNull() ?: continue
            val priority = when {
                rel.contains("apple-touch-icon") -> 0
                resolved.endsWith(".png", ignoreCase = true) -> 1
                else -> 2
            }
            prioritized.add(priority to resolved)
        }
        prioritized.sortedBy { it.first }.forEach { found.add(it.second) }
        return found
    }

    private fun downloadBitmap(url: String): Bitmap? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val bytes = res.body?.bytes() ?: return@use null
                if (bytes.size < 100) return@use null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }

    private fun renderCenteredLauncherBitmap(src: Bitmap): Bitmap {
        val size = 192
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
        }
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawRoundRect(rect, 38f, 38f, bgPaint)

        val padding = 20f
        val avail = size - padding * 2f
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

    private fun renderMonogramBitmap(name: String, colorHex: Long): Bitmap {
        val size = 192
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorHex.toInt()
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 38f, 38f, bgPaint)

        val letter = name.trim().take(1).uppercase().ifEmpty { "A" }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 92f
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
