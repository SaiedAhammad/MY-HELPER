package com.myhelper.app.feature.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object SpeedTestHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun runTest(): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pingStart = System.nanoTime()
            val pingReq = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=0")
                .build()
            client.newCall(pingReq).execute().use { it.body?.close() }
            val pingMs = ((System.nanoTime() - pingStart) / 1_000_000L).toInt().coerceAtLeast(1)

            val dlBytes = 5_000_000L
            val dlStart = System.nanoTime()
            val dlReq = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=$dlBytes")
                .build()
            var received = 0L
            client.newCall(dlReq).execute().use { res ->
                val stream = res.body?.byteStream() ?: error("No stream")
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    received += read
                }
            }
            val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.05)
            val mbps = (received * 8.0) / (elapsedSec * 1_000_000.0)
            SpeedTestResult(
                pingMs = pingMs,
                downloadMbps = mbps,
                testedAt = System.currentTimeMillis()
            )
        }
    }
}
