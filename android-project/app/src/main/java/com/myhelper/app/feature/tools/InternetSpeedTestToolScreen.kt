package com.myhelper.app.feature.tools

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.abs

private data class SpeedRecord(
    val time: String,
    val pingMs: Int,
    val jitterMs: Int,
    val downMbps: Double,
    val upMbps: Double
)

private data class NetworkTelemetry(
    val transport: String,
    val detail: String,
    val signalText: String,
    val linkSpeedText: String
)

private fun readNetworkTelemetry(context: Context, isBn: Boolean): NetworkTelemetry {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val active = cm?.activeNetwork
    val caps = cm?.getNetworkCapabilities(active)
    if (caps == null) {
        return NetworkTelemetry(
            transport = if (isBn) "সংযুক্ত নয়" else "Offline",
            detail = if (isBn) "কোনো ইন্টারনেট নেই" else "No active network",
            signalText = "—",
            linkSpeedText = "—"
        )
    }

    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val info = wm?.connectionInfo
        @Suppress("DEPRECATION")
        val rawSsid = info?.ssid.orEmpty().trim('"')
        val ssid = if (rawSsid.isBlank() || rawSsid == "<unknown ssid>") {
            if (isBn) "Wi-Fi সংযুক্ত" else "Wi-Fi Connected"
        } else rawSsid
        val freq = info?.frequency ?: 0
        val band = when {
            freq >= 5900 -> "6 GHz"
            freq >= 4900 -> "5 GHz"
            freq >= 2400 -> "2.4 GHz"
            else -> ""
        }
        val linkMbps = info?.linkSpeed?.takeIf { it > 0 }
        val rssi = info?.rssi ?: -127
        val signalLabel = when {
            rssi >= -55 -> if (isBn) "চমৎকার ($rssi dBm)" else "Excellent ($rssi dBm)"
            rssi >= -70 -> if (isBn) "ভালো ($rssi dBm)" else "Good ($rssi dBm)"
            rssi > -120 -> if (isBn) "দুর্বল ($rssi dBm)" else "Weak ($rssi dBm)"
            else -> "—"
        }
        return NetworkTelemetry(
            transport = "Wi-Fi${if (band.isNotBlank()) " · $band" else ""}",
            detail = ssid,
            signalText = signalLabel,
            linkSpeedText = linkMbps?.let { "$it Mbps" } ?: "—"
        )
    }

    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
        val downKbps = caps.linkDownstreamBandwidthKbps
        return NetworkTelemetry(
            transport = if (isBn) "মোবাইল ডেটা" else "Mobile Data",
            detail = if (isBn) "সেলুলার নেটওয়ার্ক" else "Cellular / Hotspot Source",
            signalText = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) (if (isBn) "সক্রিয়" else "Online") else "—",
            linkSpeedText = if (downKbps > 0) "${downKbps / 1000} Mbps cap" else "—"
        )
    }

    return NetworkTelemetry(
        transport = if (isBn) "নেটওয়ার্ক" else "Network",
        detail = if (isBn) "সংযুক্ত" else "Connected",
        signalText = "—",
        linkSpeedText = "—"
    )
}

@Composable
fun InternetSpeedTestToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()
    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    var telemetry by remember { mutableStateOf(readNetworkTelemetry(context, isBn)) }
    var testing by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("") }
    var pingMs by remember { mutableStateOf<Int?>(null) }
    var jitterMs by remember { mutableStateOf<Int?>(null) }
    var downMbps by remember { mutableDoubleStateOf(0.0) }
    var upMbps by remember { mutableDoubleStateOf(0.0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<SpeedRecord>>(emptyList()) }

    fun runTest() {
        telemetry = readNetworkTelemetry(context, isBn)
        testing = true
        errorMsg = null
        downMbps = 0.0
        upMbps = 0.0
        pingMs = null
        jitterMs = null

        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    stage = if (isBn) "পিং ও জিটার মাপা হচ্ছে..." else "Measuring ping & jitter..."
                    val samples = mutableListOf<Int>()
                    repeat(3) {
                        val t0 = System.nanoTime()
                        val pingReq = Request.Builder()
                            .url("https://speed.cloudflare.com/__down?bytes=1")
                            .build()
                        client.newCall(pingReq).execute().use { it.body?.bytes() }
                        samples.add(((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1))
                    }
                    val avgPing = samples.average().toInt()
                    val calcJitter = if (samples.size > 1) {
                        samples.zipWithNext { a, b -> abs(a - b) }.average().toInt()
                    } else 0
                    pingMs = avgPing
                    jitterMs = calcJitter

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
                        pingMs = avgPing,
                        jitterMs = calcJitter,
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
        // Live WiFi / Hotspot Diagnostics Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Wifi, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${telemetry.transport} · ${telemetry.detail}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isBn) "সিগন্যাল: ${telemetry.signalText} · লিংক: ${telemetry.linkSpeedText}"
                        else "Signal: ${telemetry.signalText} · Link: ${telemetry.linkSpeedText}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = { telemetry = readNetworkTelemetry(context, isBn) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpeedStatCard(Modifier.weight(1f), if (isBn) "পিং / জিটার" else "Ping / Jitter", pingMs?.let { "${it}ms · ±${jitterMs ?: 0}" } ?: "—")
            SpeedStatCard(Modifier.weight(1f), if (isBn) "ডাউনলোড" else "Download", if (downMbps > 0) "${"%.1f".format(downMbps)} Mbps" else "—")
            SpeedStatCard(Modifier.weight(1f), if (isBn) "আপলোড" else "Upload", if (upMbps > 0) "${"%.1f".format(upMbps)} Mbps" else "—")
        }

        Button(
            enabled = !testing,
            onClick = { runTest() },
            modifier = Modifier.fillMaxWidth()
        ) {
            if (testing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            else Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (testing) stage.ifBlank { if (isBn) "পরীক্ষা চলছে..." else "Testing..." }
                else if (isBn) "WiFi / Hotspot স্পিড ও পিং টেস্ট শুরু করুন" else "Run WiFi & Ping Test"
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
                    Text("${rec.pingMs}ms (±${rec.jitterMs})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}
