package com.myhelper.app.feature.downloads

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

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

    fun buildRequest(url: String, outputDir: File, quality: String): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-playlist")
        request.addOption("--no-mtime")
        request.addOption("--restrict-filenames")
        request.addOption("--no-warnings")
        request.addOption("-o", "${outputDir.absolutePath}/%(title).80B.%(ext)s")

        when (quality.lowercase()) {
            "audio" -> {
                request.addOption("-f", "bestaudio/best")
                request.addOption("-x")
                request.addOption("--audio-format", "mp3")
                request.addOption("--audio-quality", "0")
            }
            "8k" -> {
                request.addOption("-f", "bestvideo[height<=4320]+bestaudio/best[height<=4320]/best")
                request.addOption("--merge-output-format", "mp4")
            }
            "4k" -> {
                request.addOption("-f", "bestvideo[height<=2160]+bestaudio/best[height<=2160]/best")
                request.addOption("--merge-output-format", "mp4")
            }
            "1080p" -> {
                request.addOption("-f", "bestvideo[height<=1080]+bestaudio/best[height<=1080]/best")
                request.addOption("--merge-output-format", "mp4")
            }
            "720p" -> {
                request.addOption("-f", "bestvideo[height<=720]+bestaudio/best[height<=720]/best")
                request.addOption("--merge-output-format", "mp4")
            }
            "480p" -> {
                request.addOption("-f", "bestvideo[height<=480]+bestaudio/best[height<=480]/best")
                request.addOption("--merge-output-format", "mp4")
            }
            else -> {
                request.addOption("-f", "bestvideo+bestaudio/best")
                request.addOption("--merge-output-format", "mp4")
            }
        }
        return request
    }

    fun execute(
        context: Context,
        processId: String,
        url: String,
        outputDir: File,
        quality: String,
        onProgress: (percent: Int) -> Unit
    ): File {
        ensureInitialized(context)
        outputDir.mkdirs()
        outputDir.listFiles()?.forEach { it.delete() }

        val request = buildRequest(url, outputDir, quality)
        YoutubeDL.getInstance().execute(request, processId) { progress, _, _ ->
            if (progress >= 0f) {
                onProgress(progress.toInt().coerceIn(0, 100))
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

        return mediaFile ?: throw IllegalStateException("No downloadable video or image found on this link.")
    }
}
