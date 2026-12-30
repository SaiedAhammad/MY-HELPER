package com.myhelper.app.feature.tools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.myhelper.app.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class PrayerCityPreset(
    val nameBn: String,
    val nameEn: String,
    val lat: Double,
    val lon: Double
)

private val PRAYER_CITIES = listOf(
    PrayerCityPreset("ঢাকা", "Dhaka", 23.8103, 90.4125),
    PrayerCityPreset("চট্টগ্রাম", "Chattogram", 22.3569, 91.7832),
    PrayerCityPreset("সিলেট", "Sylhet", 24.8949, 91.8687),
    PrayerCityPreset("রাজশাহী", "Rajshahi", 24.3745, 88.6042),
    PrayerCityPreset("খুলনা", "Khulna", 22.8456, 89.5403),
    PrayerCityPreset("বরিশাল", "Barishal", 22.7010, 90.3535),
    PrayerCityPreset("রংপুর", "Rangpur", 25.7439, 89.2752),
    PrayerCityPreset("ময়মনসিংহ", "Mymensingh", 24.7471, 90.4203),
    PrayerCityPreset("কুমিল্লা", "Cumilla", 23.4607, 91.1809),
    PrayerCityPreset("কক্সবাজার", "Cox's Bazar", 21.4272, 92.0058),
    PrayerCityPreset("মক্কা", "Makkah", 21.4225, 39.8262),
    PrayerCityPreset("মদিনা", "Madinah", 24.4672, 39.6112),
    PrayerCityPreset("দুবাই", "Dubai", 25.2048, 55.2708),
    PrayerCityPreset("লন্ডন", "London", 51.5072, -0.1276)
)

@Composable
fun PrayerQiblaToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val prefs = remember { context.getSharedPreferences("myhelper_prayer_prefs", Context.MODE_PRIVATE) }

    var cityName by remember { mutableStateOf(prefs.getString("prayer_city", if (isBn) "ঢাকা" else "Dhaka").orEmpty()) }
    var lat by remember { mutableDoubleStateOf(prefs.getFloat("prayer_lat", 23.8103f).toDouble()) }
    var lon by remember { mutableDoubleStateOf(prefs.getFloat("prayer_lon", 90.4125f).toDouble()) }
    var hanafi by remember { mutableStateOf(prefs.getBoolean("prayer_hanafi", true)) }
    var maghribReminder by remember { mutableStateOf(prefs.getBoolean("maghrib_reminder_enabled", false)) }
    var reminderMinutes by remember { mutableIntStateOf(prefs.getInt("maghrib_minutes_before", 15)) }
    var scheduledPreview by remember { mutableStateOf("") }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    fun persistAndReschedule(newCity: String = cityName, newLat: Double = lat, newLon: Double = lon, newHanafi: Boolean = hanafi, enabled: Boolean = maghribReminder, mins: Int = reminderMinutes) {
        prefs.edit()
            .putString("prayer_city", newCity)
            .putFloat("prayer_lat", newLat.toFloat())
            .putFloat("prayer_lon", newLon.toFloat())
            .putBoolean("prayer_hanafi", newHanafi)
            .putBoolean("maghrib_reminder_enabled", enabled)
            .putInt("maghrib_minutes_before", mins)
            .apply()
        if (enabled) {
            val triggerMs = PrayerReminderReceiver.scheduleNextMaghrib(context, newLat, newLon, mins, newHanafi)
            if (triggerMs != null) {
                scheduledPreview = SimpleDateFormat("hh:mm a", Locale.US).format(Date(triggerMs))
            }
        } else {
            PrayerReminderReceiver.cancelMaghrib(context)
            scheduledPreview = ""
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            maghribReminder = true
            persistAndReschedule(enabled = true)
            Toast.makeText(context, if (isBn) "মাগরিব রিমাইন্ডার চালু হয়েছে" else "Maghrib reminder active", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyGpsLocation() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) return
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        if (loc != null) {
            lat = loc.latitude
            lon = loc.longitude
            cityName = if (isBn) "GPS (${"%.2f".format(lat)}, ${"%.2f".format(lon)})" else "GPS (${"%.2f".format(lat)}, ${"%.2f".format(lon)})"
            persistAndReschedule(newCity = cityName, newLat = lat, newLon = lon)
            Toast.makeText(context, if (isBn) "GPS লোকেশন আপডেট হয়েছে" else "GPS location updated", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, if (isBn) "GPS সিগন্যাল পাওয়া যায়নি, শহর বেছে নিন" else "No cached GPS fix, pick a city preset", Toast.LENGTH_SHORT).show()
        }
    }

    val gpsPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) applyGpsLocation()
        else Toast.makeText(context, if (isBn) "লোকেশন পারমিশন প্রয়োজন" else "Location permission needed", Toast.LENGTH_SHORT).show()
    }

    // Compass Sensor Listener
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        var gravity = FloatArray(3)
        var geomag = FloatArray(3)
        var hasGrav = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                var rawAzimuth: Float? = null
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    val rotMatrix = FloatArray(9)
                    val orient = FloatArray(3)
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orient)
                    rawAzimuth = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    gravity = event.values.clone()
                    hasGrav = true
                } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    geomag = event.values.clone()
                    hasMag = true
                }
                if (rawAzimuth == null && hasGrav && hasMag) {
                    val rMat = FloatArray(9)
                    val iMat = FloatArray(9)
                    if (SensorManager.getRotationMatrix(rMat, iMat, gravity, geomag)) {
                        val orient = FloatArray(3)
                        SensorManager.getOrientation(rMat, orient)
                        rawAzimuth = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                    }
                }
                if (rawAzimuth != null) {
                    hasSensor = true
                    // Circular low-pass filter to keep needle silky smooth
                    var diff = rawAzimuth - azimuthDeg
                    while (diff > 180f) diff -= 360f
                    while (diff < -180f) diff += 360f
                    azimuthDeg = ((azimuthDeg + 0.18f * diff) + 360f) % 360f
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        } else if (accSensor != null && magSensor != null) {
            sm.registerListener(listener, accSensor, SensorManager.SENSOR_DELAY_UI)
            sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sm.unregisterListener(listener)
        }
    }

    val cal = remember(nowMs / 60_000L) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val tzHours = cal.timeZone.getOffset(nowMs) / 3_600_000.0
    val times = remember(cal.get(Calendar.DAY_OF_YEAR), lat, lon, hanafi) {
        PrayerTimeCalculator.calculate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            lat = lat,
            lon = lon,
            tzHours = tzHours,
            hanafi = hanafi
        )
    }

    val currentDecimalHour = cal.get(Calendar.HOUR_OF_DAY) +
        cal.get(Calendar.MINUTE) / 60.0 +
        cal.get(Calendar.SECOND) / 3600.0

    val prayerEntries = listOf(
        Triple("ফজর", "Fajr", times.fajrHour),
        Triple("সূর্যোদয়", "Sunrise", times.sunriseHour),
        Triple("যোহর", "Dhuhr", times.dhuhrHour),
        Triple("আসর", "Asr", times.asrHour),
        Triple("মাগরিব", "Maghrib", times.maghribHour),
        Triple("এশা", "Isha", times.ishaHour)
    )

    val nextPrayer = prayerEntries.firstOrNull { it.third > currentDecimalHour }
        ?: Triple("ফজর", "Fajr", times.fajrHour + 24.0)
    val diffSec = (((nextPrayer.third - currentDecimalHour) * 3600.0).toInt()).coerceAtLeast(0)
    val remH = diffSec / 3600
    val remM = (diffSec % 3600) / 60
    val remS = diffSec % 60
    val countdownText = "%02d:%02d:%02d".format(remH, remM, remS)

    val qiblaBearing = remember(lat, lon) { PrayerTimeCalculator.qiblaBearingDegrees(lat, lon) }
    val needleAngle = ((qiblaBearing.toFloat() - azimuthDeg) + 360f) % 360f
    val angularError = abs(if (needleAngle > 180f) needleAngle - 360f else needleAngle)
    val isFacingQibla = hasSensor && angularError <= 6f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Next Prayer Live Countdown Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF1E3A8A))))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, null, tint = Color(0xFF5EEAD4), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(cityName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Text(
                    text = if (hanafi) (if (isBn) "হানাফি আসর" else "Hanafi") else (if (isBn) "শাফেয়ী আসর" else "Shafi"),
                    color = Color(0xFF99F6E4),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable {
                            hanafi = !hanafi
                            persistAndReschedule(newHanafi = hanafi)
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = if (isBn) "পরবর্তী: ${nextPrayer.first}" else "Next: ${nextPrayer.second}",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = PrayerTimeCalculator.formatHour(nextPrayer.third % 24.0),
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isBn) "বাকি $countdownText" else "In $countdownText",
                    color = Color(0xFF5EEAD4),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // City / GPS selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (hasLoc) applyGpsLocation() else gpsPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.MyLocation, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "GPS" else "GPS", fontSize = 12.sp)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PRAYER_CITIES.forEach { preset ->
                    val label = if (isBn) preset.nameBn else preset.nameEn
                    FilterChip(
                        selected = cityName == preset.nameBn || cityName == preset.nameEn,
                        onClick = {
                            cityName = label
                            lat = preset.lat
                            lon = preset.lon
                            persistAndReschedule(newCity = label, newLat = lat, newLon = lon)
                        },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        // Daily Prayer Times Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isBn) "আজকের নামাজের সময়সূচি" else "Today's Prayer Times",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            prayerEntries.forEach { (bnName, enName, hour) ->
                val isNext = nextPrayer.second == enName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else Color.Transparent
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) bnName else enName,
                        fontWeight = if (isNext) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = PrayerTimeCalculator.formatHour(hour),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Maghrib Reminder Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isBn) "মাগরিব রিমাইন্ডার ($reminderMinutes মি. আগে)" else "Maghrib Reminder (${reminderMinutes}m before)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (maghribReminder && scheduledPreview.isNotBlank()) {
                                if (isBn) "পরবর্তী অ্যালার্ট: $scheduledPreview" else "Next alert: $scheduledPreview"
                            } else {
                                if (isBn) "মাগরিবের আগে প্রতিদিন অ্যালার্ট পেতে চালু করুন" else "Get daily alert before Maghrib"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = maghribReminder,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            maghribReminder = enabled
                            persistAndReschedule(enabled = enabled)
                        }
                    }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 15, 30).forEach { mins ->
                    FilterChip(
                        selected = reminderMinutes == mins,
                        onClick = {
                            reminderMinutes = mins
                            persistAndReschedule(mins = mins)
                        },
                        label = { Text(if (isBn) "$mins মি." else "${mins}m", fontSize = 11.sp) }
                    )
                }
            }
        }

    // Live Qibla Compass Card — upgraded precision dial
    val isDark = MaterialTheme.colorScheme.background.red < 0.3f
    val dialBgStart = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val dialBgEnd = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val bezelOuter = if (isFacingQibla) Color(0xFF10B981) else if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
    val tickMajor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val tickMinor = if (isDark) Color(0xFF475569) else Color(0xFF94A3B8)
    val accentQibla = if (isFacingQibla) Color(0xFF10B981) else Color(0xFFF59E0B)
    val signedDiff = if (needleAngle > 180f) needleAngle - 360f else needleAngle
    val turnHint = when {
        !hasSensor -> if (isBn) "ম্যাগনেটিক সেন্সর নেই" else "No compass sensor"
        isFacingQibla -> if (isBn) "কিবলামুখী সঠিক ✓" else "Aligned with Qibla ✓"
        signedDiff > 0f -> if (isBn) "ডানে ${angularError.toInt()}° ঘোরান ↻" else "Turn right ${angularError.toInt()}° ↻"
        else -> if (isBn) "বামে ${angularError.toInt()}° ঘোরান ↺" else "Turn left ${angularError.toInt()}° ↺"
    }
    val cardinalOfHeading = run {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[(((azimuthDeg + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)]
    }
    val cardinalOfQibla = run {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[(((qiblaBearing.toFloat() + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)]
    }

    val view = androidx.compose.ui.platform.LocalView.current
    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isFacingQibla) {
        if (isFacingQibla && !wasAligned) {
            runCatching {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        wasAligned = isFacingQibla
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (isFacingQibla) 2.dp else 1.dp,
                color = if (isFacingQibla) Color(0xFF10B981) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Explore, null, tint = accentQibla)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isBn) "কিবলা কম্পাস" else "Qibla Compass",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
            Text(
                text = turnHint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isFacingQibla) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isFacingQibla) Color(0xFF10B981).copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Fixed top reference triangle (shows where top of phone points)
        Box(
            modifier = Modifier.size(258.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val outerR = size.minDimension / 2f - 6f
                val dialR = outerR - 14f

                // Outer glow ring when aligned
                if (isFacingQibla) {
                    drawCircle(
                        color = Color(0xFF10B981).copy(alpha = 0.22f),
                        radius = outerR + 4f,
                        center = c
                    )
                }

                // Metallic bezel
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(dialBgStart, dialBgEnd),
                        center = c,
                        radius = outerR
                    ),
                    radius = outerR,
                    center = c
                )
                drawCircle(
                    color = bezelOuter,
                    radius = outerR,
                    center = c,
                    style = Stroke(width = 6f)
                )
                drawCircle(
                    color = tickMinor.copy(alpha = 0.35f),
                    radius = dialR - 22f,
                    center = c,
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = accentQibla.copy(alpha = 0.12f),
                    radius = dialR * 0.48f,
                    center = c
                )

                // Static phone-top alignment marker
                val topPointer = Path().apply {
                    moveTo(c.x, c.y - outerR - 2f)
                    lineTo(c.x - 10f, c.y - outerR + 12f)
                    lineTo(c.x + 10f, c.y - outerR + 12f)
                    close()
                }
                drawPath(topPointer, color = if (isFacingQibla) Color(0xFF10B981) else Color(0xFFEF4444))

                // Rotating compass rose (5° ticks, 15° medium, 30° major, bold cardinal ticks)
                rotate(degrees = -azimuthDeg, pivot = c) {
                    for (deg in 0 until 360 step 5) {
                        val rad = Math.toRadians(deg.toDouble())
                        val isCardinal = deg % 90 == 0
                        val isMajor = deg % 30 == 0
                        val isMid = deg % 15 == 0
                        val tickLen = when {
                            isCardinal -> 20f
                            isMajor -> 14f
                            isMid -> 9f
                            else -> 5f
                        }
                        val col = when {
                            deg == 0 -> Color(0xFFEF4444)
                            isCardinal -> tickMajor
                            isMajor -> tickMajor.copy(alpha = 0.72f)
                            else -> tickMinor.copy(alpha = 0.55f)
                        }
                        drawLine(
                            color = col,
                            start = Offset(
                                c.x + ((dialR - tickLen) * kotlin.math.sin(rad)).toFloat(),
                                c.y - ((dialR - tickLen) * kotlin.math.cos(rad)).toFloat()
                            ),
                            end = Offset(
                                c.x + (dialR * kotlin.math.sin(rad)).toFloat(),
                                c.y - (dialR * kotlin.math.cos(rad)).toFloat()
                            ),
                            strokeWidth = when {
                                isCardinal -> 4.5f
                                isMajor -> 2.6f
                                else -> 1.4f
                            },
                            cap = StrokeCap.Round
                        )
                    }

                    // North red needle tail hint on rose
                    val northPtr = Path().apply {
                        moveTo(c.x, c.y - dialR + 24f)
                        lineTo(c.x - 8f, c.y - dialR + 40f)
                        lineTo(c.x + 8f, c.y - dialR + 40f)
                        close()
                    }
                    drawPath(northPtr, color = Color(0xFFEF4444))
                }

                // Qibla bearing golden/emerald precision needle
                rotate(degrees = if (hasSensor) needleAngle else qiblaBearing.toFloat(), pivot = c) {
                    // Subtle arc line pointing straight to Kaaba
                    drawLine(
                        color = accentQibla.copy(alpha = 0.45f),
                        start = c,
                        end = Offset(c.x, c.y - dialR + 28f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )

                    val needleFront = Path().apply {
                        moveTo(c.x, c.y - dialR + 22f)
                        lineTo(c.x - 13f, c.y)
                        lineTo(c.x, c.y - 12f)
                        lineTo(c.x + 13f, c.y)
                        close()
                    }
                    drawPath(needleFront, color = accentQibla)

                    val needleBack = Path().apply {
                        moveTo(c.x, c.y + dialR * 0.45f)
                        lineTo(c.x - 8f, c.y)
                        lineTo(c.x, c.y + 8f)
                        lineTo(c.x + 8f, c.y)
                        close()
                    }
                    drawPath(needleBack, color = tickMinor.copy(alpha = 0.55f))

                    // Stylized Kaaba badge at needle tip
                    val tipY = c.y - dialR + 22f
                    drawCircle(color = accentQibla, radius = 15f, center = Offset(c.x, tipY))
                    drawRect(
                        color = Color(0xFF0B0F19),
                        topLeft = Offset(c.x - 8f, tipY - 8f),
                        size = androidx.compose.ui.geometry.Size(16f, 16f)
                    )
                    drawLine(
                        color = Color(0xFFFBBF24),
                        start = Offset(c.x - 8f, tipY - 3f),
                        end = Offset(c.x + 8f, tipY - 3f),
                        strokeWidth = 2.2f
                    )
                }

                // Center pivot cap
                drawCircle(color = Color.White, radius = 11f, center = c)
                drawCircle(color = accentQibla, radius = 7f, center = c)
            }

            // Crisp cardinal labels N / E / S / W rotating smoothly with the dial
            val labelDist = 82.dp
            listOf(
                Triple("N", 0f, Color(0xFFEF4444)),
                Triple("E", 90f, tickMajor),
                Triple("S", 180f, tickMajor),
                Triple("W", 270f, tickMajor)
            ).forEach { (letter, deg, color) ->
                val totalRad = Math.toRadians((deg - azimuthDeg).toDouble())
                val ox = (labelDist.value * kotlin.math.sin(totalRad)).dp
                val oy = (-labelDist.value * kotlin.math.cos(totalRad)).dp
                Box(
                    modifier = Modifier.padding(
                        start = if (ox > 0.dp) ox * 2 else 0.dp,
                        end = if (ox < 0.dp) (-ox) * 2 else 0.dp,
                        top = if (oy > 0.dp) oy * 2 else 0.dp,
                        bottom = if (oy < 0.dp) (-oy) * 2 else 0.dp
                    )
                ) {
                    Text(
                        text = letter,
                        fontSize = if (letter == "N") 14.sp else 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = color
                    )
                }
            }
        }

        // Precision Digital Readouts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isBn) "কিবলার কোণ" else "Qibla Bearing",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${qiblaBearing.toInt()}° $cardinalOfQibla",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentQibla
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isBn) "ফোনের মুখ" else "Heading",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (hasSensor) "${azimuthDeg.toInt()}° $cardinalOfHeading" else "--",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Text(
            text = if (hasSensor) {
                if (isBn) "ফোন সমতল ধরে রাখুন। দিক এলোমেলো মনে হলে ৮-আকৃতিতে ঘুরিয়ে ক্যালিব্রেট করুন।"
                else "Keep phone flat away from magnets. Move in a figure-8 to calibrate."
            } else {
                if (isBn) "এই ডিভাইসে ম্যাগনেটোমিটার সেন্সর সক্রিয় নেই; উত্তর দিক থেকে ${qiblaBearing.toInt()}° কোণে মুখ করুন।"
                else "No magnetic sensor active; face ${qiblaBearing.toInt()}° clockwise from North."
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    }
}


