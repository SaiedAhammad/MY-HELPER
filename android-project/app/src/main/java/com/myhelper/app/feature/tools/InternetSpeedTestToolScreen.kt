package com.myhelper.app.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private data class SpeedRecord(val time: String, val pingMs: Int, val downMbps: Double, val upMbps: Double)

@Composable
fun InternetSpeedTestToolContent() {
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()
    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    var testing by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("") }
    var pingMs by remember { mutableStateOf<Int?>(null) }
    var downMbps by remember { mutableDoubleStateOf(0.0) }
    var upMbps by remember { mutableDoubleStateOf(0.0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<SpeedRecord>>(emptyList()) }

    fun runTest() {
        testing = true
        errorMsg = null
        downMbps = 0.0
        upMbps = 0.0
        pingMs = null

        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    stage = if (isBn) "পিং মাপা হচ্ছে..." else "Measuring ping..."
                    val t0 = System.nanoTime()
                    val pingReq = Request.Builder()
                        .url("https://speed.cloudflare.com/__down?bytes=1")
                        .build()
                    client.newCall(pingReq).execute().use { it.body?.bytes() }
                    val measuredPing = ((System.nanoTime() - t0) / 1_000_000L).toInt()
                    pingMs = measuredPing

                    stage = if (isBn) "ডাউনলোড স্পিড পরীক্ষা..." else "Testing download speed..."
                    val downBytes = 5_000_000
                    val d0 = System.nanoTime()
                    val dlReq = Request.Builder()
                        .url("https://speed.cloudflare.com/__down?bytes=$downBytes")
                        .build()
                    val actualDown = client.newCall(dlReq).execute().use { r ->
                        r.body?.byteStream()?.use { stream ->
                            val buf = ByteArray(32 * 1024)
                            var total = 0L
                            while (true) {
                                val read = stream.read(buf)
                                if (read <= 0) break
                                total += read
                            }
                            total
                        } ?: 0L
                    }
                    val dSec = ((System.nanoTime() - d0) / 1_000_000_000.0).coerceAtLeast(0.05)
                    val dlMbps = (actualDown * 8.0) / dSec / 1_000_000.0
                    downMbps = dlMbps

                    stage = if (isBn) "আপলোড স্পিড পরীক্ষা..." else "Testing upload speed..."
                    val upPayload = ByteArray(1_500_000)
                    val u0 = System.nanoTime()
                    val ulReq = Request.Builder()
                        .url("https://speed.cloudflare.com/__up")
                        .post(upPayload.toRequestBody("application/octet-stream".toMediaType()))
                        .build()
                    client.newCall(ulReq).execute().use { it.body?.close() }
                    val uSec = ((System.nanoTime() - u0) / 1_000_000_000.0).coerceAtLeast(0.05)
                    val ulMbps = (upPayload.size * 8.0) / uSec / 1_000_000.0
                    upMbps = ulMbps

                    SpeedRecord(
                        time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date()),
                        pingMs = measuredPing,
                        downMbps = dlMbps,
                        upMbps = ulMbps
                    )
                }
            }
            testing = false
            stage = ""
            res.onSuccess { rec ->
                history = listOf(rec) + history.take(4)
            }.onFailure { err ->
                errorMsg = err.message ?: (if (isBn) "স্পিড টেস্ট ব্যর্থ হয়েছে" else "Speed test failed")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBn) "Cloudflare সার্ভারে আসল ডাউনলোড, আপলোড স্পিড ও পিং পরীক্ষা করুন।"
            else "Check real-time ping latency, download Mbps, and upload Mbps via Cloudflare.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpeedStatCard(Modifier.weight(1f), if (isBn) "পিং" else "Ping", pingMs?.let { "$it ms" } ?: "—")
            SpeedStatCard(Modifier.weight(1f), if (isBn) "ডাউনলোড" else "Download", if (downMbps > 0) "${"%.1f".format(downMbps)} Mbps" else "—")
            SpeedStatCard(Modifier.weight(1f), if (isBn) "আপলোড" else "Upload", if (upMbps > 0) "${"%.1f".format(upMbps)} Mbps" else "—")
        }

        Button(
            enabled = !testing,
            onClick = { runTest() },
            modifier = Modifier.fillMaxWidth()
        ) {
            if (testing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (testing) stage.ifBlank { if (isBn) "পরীক্ষা চলছে..." else "Testing..." }
                else if (isBn) "স্পিড টেস্ট শুরু করুন" else "Start Speed Test"
            )
        }

        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

        if (history.isNotEmpty()) {
            Text(if (isBn) "সাম্প্রতিক রেজাল্ট" else "Recent Results", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            history.forEach { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(rec.time, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${rec.pingMs} ms", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("↓ ${"%.1f".format(rec.downMbps)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("↑ ${"%.1f".format(rec.upMbps)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SpeedStatCard(modifier: Modifier, label: String, value: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
}
