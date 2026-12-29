package com.myhelper.app.feature.downloads

import android.content.Context
import android.net.Uri
import com.myhelper.app.core.util.FormatUtils
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File

data class VideoQualityOption(
    val key: String,       // e.g. "2160p", "1080p", "720p", "480p", "360p", "audio", "thumbnail"
    val label: String,     // e.g. "1080p", "720p", "Audio (MP3)", "Thumbnail"
    val sizeHint: String = "",
    val height: Int = 0
)

data class VideoMetadata(
    val url: String,
    val title: String,
    val sourcePlatform: String,
    val thumbnailUrl: String?,
    val durationSec: Long,
    val qualities: List<VideoQualityOption>
)

object YtDlpEngine {
    @Volatile
    private var initialized = false
    private val initLock = Any()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(initLock) {
            if (initialized) return
            val appCtx = context.applicationContext
            YoutubeDL.getInstance().init(appCtx)
            runCatching { FFmpeg.getInstance().init(appCtx) }
            initialized = true
        }
    }

    fun update(context: Context): String {
        ensureInitialized(context)
        val status = YoutubeDL.getInstance().updateYoutubeDL(
            context.applicationContext,
            YoutubeDL.UpdateChannel.STABLE
        )
        return status?.name ?: "DONE"
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }

    fun sanitizeFileTitle(raw: String, fallback: String = "video"): String {
        val cleaned = raw
            .replace(Regex("[<>:\"/\\\\|?*\\x00-\\x1F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('.', ' ')
        return cleaned.take(100).ifBlank { fallback }
    }

    fun detectSourcePlatform(rawUrl: String, extractorKey: String? = null): String {
        val key = extractorKey?.lowercase().orEmpty()
        val host = runCatching { Uri.parse(rawUrl).host?.lowercase()?.removePrefix("www.").orEmpty() }.getOrDefault("")
        return when {
            key.contains("youtube") || host.contains("youtube.") || host == "youtu.be" -> "YouTube"
            key.contains("facebook") || host.contains("facebook.") || host.contains("fb.watch") || host == "fb.com" -> "Facebook"
            key.contains("instagram") || host.contains("instagram.") -> "Instagram"
            key.contains("tiktok") || host.contains("tiktok.") -> "TikTok"
            key.contains("twitter") || host == "twitter.com" || host == "x.com" -> "X / Twitter"
            key.contains("vimeo") || host.contains("vimeo.") -> "Vimeo"
            key.contains("dailymotion") || host.contains("dailymotion.") -> "Dailymotion"
            key.contains("reddit") || host.contains("reddit.") -> "Reddit"
            key.contains("threads") || host.contains("threads.net") -> "Threads"
            extractorKey?.isNotBlank() == true -> extractorKey
            host.isNotBlank() -> host
            else -> "Web"
        }
    }

    fun fetchVideoInfo(context: Context, url: String): VideoMetadata {
        ensureInitialized(context)
        val request = YoutubeDLRequest(url)
        request.addOption("--no-playlist")
        request.addOption("--dump-single-json")
        request.addOption("--no-warnings")
        request.addOption("--skip-download")

        val response = YoutubeDL.getInstance().execute(request, "probe_${url.hashCode()}")
        val out = response.out?.trim().orEmpty()
        val jsonStart = out.indexOf('{')
        if (jsonStart < 0) {
            throw IllegalStateException("Could not read video details from this link.")
        }
        val json = JSONObject(out.substring(jsonStart))
        val title = json.optString("title", "").trim().ifBlank { "Video" }
        val extractor = json.optString("extractor_key", "")
        val platform = detectSourcePlatform(url, extractor)
        val thumbnail = json.optString("thumbnail", "").takeIf { it.startsWith("http") }
        val duration = json.optLong("duration", 0L)

        // Inspect real available video heights (never show fake 8K/4K if unsupported!)
        val heightBestSize = LinkedHashMap<Int, Long>()
        val formats = json.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val vcodec = f.optString("vcodec", "none")
                if (vcodec == "none" || vcodec.isBlank()) continue
                val h = f.optInt("height", 0)
                if (h <= 0) continue
                val bucket = when {
                    h >= 4000 -> 4320
                    h >= 2000 -> 2160
                    h >= 1350 -> 1440
                    h >= 1000 -> 1080
                    h >= 680 -> 720
                    h >= 440 -> 480
                    h >= 320 -> 360
                    else -> 240
                }
                val size = f.optLong("filesize", f.optLong("filesize_approx", 0L))
                val prev = heightBestSize[bucket] ?: 0L
                if (size > prev) heightBestSize[bucket] = size
            }
        }

        val options = mutableListOf<VideoQualityOption>()
        val sortedHeights = heightBestSize.keys.sortedDescending()
        for (h in sortedHeights) {
            val label = when (h) {
                4320 -> "8K"
                2160 -> "4K"
                1440 -> "2K"
                else -> "${h}p"
            }
            val sizeBytes = heightBestSize[h] ?: 0L
            options.add(
                VideoQualityOption(
                    key = "${h}p",
                    label = label,
                    sizeHint = if (sizeBytes > 0L) FormatUtils.formatBytes(sizeBytes) else "",
                    height = h
                )
            )
        }
        if (options.isEmpty()) {
            options.add(VideoQualityOption(key = "best", label = "Best MP4", height = 0))
        }
        options.add(VideoQualityOption(key = "audio", label = "Audio (MP3)", height = 0))
        if (!thumbnail.isNullOrBlank()) {
            options.add(VideoQualityOption(key = "thumbnail", label = "Thumbnail", height = 0))
        }

        return VideoMetadata(
            url = url,
            title = sanitizeFileTitle(title, "video"),
            sourcePlatform = platform,
            thumbnailUrl = thumbnail,
            durationSec = duration,
            qualities = options
        )
    }

    fun buildRequest(
        url: String,
        outputDir: File,
        quality: String,
        customTitle: String? = null
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-playlist")
        request.addOption("--no-mtime")
        request.addOption("--no-warnings")

        val safeTitle = customTitle?.takeIf { it.isNotBlank() }?.let { sanitizeFileTitle(it) }
        val lowerQ = quality.lowercase()

        if (lowerQ == "thumbnail") {
            val baseName = safeTitle?.let { "$it - thumbnail" } ?: "%(title).80s - thumbnail"
            request.addOption("--skip-download")
            request.addOption("--write-thumbnail")
            request.addOption("--convert-thumbnails", "jpg")
            request.addOption("-o", "${outputDir.absolutePath}/$baseName.%(ext)s")
            return request
        }

        val namePattern = safeTitle ?: "%(title).80s"
        request.addOption("-o", "${outputDir.absolutePath}/$namePattern.%(ext)s")

        if (lowerQ == "audio") {
            request.addOption("-f", "bestaudio/best")
            request.addOption("-x")
            request.addOption("--audio-format", "mp3")
            request.addOption("--audio-quality", "0")
            return request
        }

        // Parse exact requested resolution height (e.g. "1080p", "720p", "2160p", "4k", "8k")
        val maxHeight = when (lowerQ) {
            "8k" -> 4320
            "4k" -> 2160
            "2k" -> 1440
            "best", "original" -> null
            else -> lowerQ.removeSuffix("p").toIntOrNull()
        }

        // Prefer H.264 (avc1) + AAC (m4a) inside MP4 container so Android Gallery ALWAYS plays it!
        val selector = if (maxHeight != null) {
            "bestvideo[height<=$maxHeight][vcodec^=avc1]+bestaudio[ext=m4a]/" +
                "bestvideo[height<=$maxHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                "best[height<=$maxHeight][ext=mp4]/" +
                "bestvideo[height<=$maxHeight]+bestaudio/" +
                "best[height<=$maxHeight]/best"
        } else {
            "bestvideo[vcodec^=avc1]+bestaudio[ext=m4a]/" +
                "bestvideo[ext=mp4]+bestaudio[ext=m4a]/" +
                "best[ext=mp4]/" +
                "bestvideo+bestaudio/best"
        }

        request.addOption("-f", selector)
        request.addOption("--merge-output-format", "mp4")
        request.addOption("--remux-video", "mp4")
        return request
    }

    fun execute(
        context: Context,
        processId: String,
        url: String,
        outputDir: File,
        quality: String,
        customTitle: String? = null,
        onProgress: (percent: Int, statusLine: String) -> Unit
    ): File {
        ensureInitialized(context)
        outputDir.mkdirs()
        outputDir.listFiles()?.forEach { it.delete() }

        val request = buildRequest(url, outputDir, quality, customTitle)
        YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
            if (progress >= 0f) {
                onProgress(progress.toInt().coerceIn(0, 100), line.orEmpty())
            }
        }

        val mediaFile = outputDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    !file.name.endsWith(".part") &&
                    !file.name.endsWith(".ytdl") &&
                    !file.name.endsWith(".temp")
            }
            ?.maxByOrNull { it.lastModified() }

        return mediaFile ?: throw IllegalStateException("No downloadable media found on this link.")
    }
}
