package com.myhelper.app.feature.tools

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.myhelper.app.MainActivity
import com.myhelper.app.R
import java.util.Calendar
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val label = intent?.getStringExtra(EXTRA_PRAYER_LABEL) ?: "মাগরিব"
        val minutesBefore = intent?.getIntExtra(EXTRA_MINUTES_BEFORE, 15) ?: 15

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Prayer Reminders / নামাজের রিমাইন্ডার",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts before daily prayer times such as Maghrib"
        }
        nm.createNotificationChannel(channel)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$label এর ওয়াক্ত আসছে")
            .setContentText("আর $minutesBefore মিনিট পর $label এর ওয়াক্ত শুরু হবে। প্রস্তুতি নিন।")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(NOTIF_ID, notif)

        // Automatically schedule tomorrow's Maghrib reminder if toggle remains enabled
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MAGHRIB_REMINDER, false)) {
            val lat = prefs.getFloat(KEY_LAT, 23.8103f).toDouble()
            val lon = prefs.getFloat(KEY_LON, 90.4125f).toDouble()
            val minBefore = prefs.getInt(KEY_MINUTES_BEFORE, 15)
            val hanafi = prefs.getBoolean(KEY_HANAFI, true)
            scheduleNextMaghrib(context, lat, lon, minBefore, hanafi)
        }
    }

    companion object {
        const val CHANNEL_ID = "myhelper_prayer_reminders"
        private const val PREFS_NAME = "myhelper_prayer_prefs"
        private const val KEY_MAGHRIB_REMINDER = "maghrib_reminder_enabled"
        private const val KEY_LAT = "prayer_lat"
        private const val KEY_LON = "prayer_lon"
        private const val KEY_MINUTES_BEFORE = "maghrib_minutes_before"
        private const val KEY_HANAFI = "prayer_hanafi"
        private const val EXTRA_PRAYER_LABEL = "extra_prayer_label"
        private const val EXTRA_MINUTES_BEFORE = "extra_minutes_before"
        private const val REQ_CODE = 5120
        private const val REQ_OPEN = 5121
        private const val NOTIF_ID = 5122

        fun scheduleNextMaghrib(
            context: Context,
            lat: Double,
            lon: Double,
            minutesBefore: Int,
            hanafi: Boolean
        ): Long? {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance()
            val tzHours = cal.timeZone.getOffset(now) / 3_600_000.0
            val todayTimes = PrayerTimeCalculator.calculate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
                lat = lat,
                lon = lon,
                tzHours = tzHours,
                hanafi = hanafi
            )
            var targetCal = calAtHour(cal, todayTimes.maghribHour)
            targetCal.add(Calendar.MINUTE, -minutesBefore)
            if (targetCal.timeInMillis <= now + 30_000L) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                val tomTimes = PrayerTimeCalculator.calculate(
                    year = cal.get(Calendar.YEAR),
                    month = cal.get(Calendar.MONTH) + 1,
                    day = cal.get(Calendar.DAY_OF_MONTH),
                    lat = lat,
                    lon = lon,
                    tzHours = cal.timeZone.getOffset(cal.timeInMillis) / 3_600_000.0,
                    hanafi = hanafi
                )
                targetCal = calAtHour(cal, tomTimes.maghribHour)
                targetCal.add(Calendar.MINUTE, -minutesBefore)
            }

            val intent = Intent(context, PrayerReminderReceiver::class.java).apply {
                putExtra(EXTRA_PRAYER_LABEL, "মাগরিব")
                putExtra(EXTRA_MINUTES_BEFORE, minutesBefore)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetCal.timeInMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetCal.timeInMillis, pi)
            }
            return targetCal.timeInMillis
        }

        fun cancelMaghrib(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_CODE,
                Intent(context, PrayerReminderReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        }

        private fun calAtHour(base: Calendar, decimalHour: Double): Calendar {
            val h = floor(decimalHour).toInt().coerceIn(0, 23)
            val m = floor((decimalHour - h) * 60.0 + 0.5).toInt().coerceIn(0, 59)
            return (base.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
    }
}

data class DailyPrayerHours(
    val fajrHour: Double,
    val sunriseHour: Double,
    val dhuhrHour: Double,
    val asrHour: Double,
    val maghribHour: Double,
    val ishaHour: Double
)

object PrayerTimeCalculator {
    // Standard Karachi / Islamic Foundation BD angles: Fajr 18°, Isha 18°
    fun calculate(
        year: Int,
        month: Int,
        day: Int,
        lat: Double,
        lon: Double,
        tzHours: Double,
        hanafi: Boolean
    ): DailyPrayerHours {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5

        fun sunPos(jdate: Double): Pair<Double, Double> {
            val d = jdate - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = atan2(cosDeg(e) * sinDeg(l), cosDeg(l)) * 180.0 / Math.PI / 15.0
            val decl = asin(sinDeg(e) * sinDeg(l)) * 180.0 / Math.PI
            val eqT = q / 15.0 - fixHour(ra)
            return decl to eqT
        }

        fun sunAngleTime(jdate: Double, angle: Double, isMorning: Boolean): Double {
            val (decl, eqT) = sunPos(jdate)
            val noon = fixHour(12.0 + tzHours - lon / 15.0 - eqT)
            val num = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
            val den = cosDeg(lat) * cosDeg(decl)
            val ratio = (num / den).coerceIn(-0.9999, 0.9999)
            val ha = acos(ratio) * 180.0 / Math.PI / 15.0
            return noon + if (isMorning) -ha else ha
        }

        fun asrTime(jdate: Double, factor: Int): Double {
            val (decl, eqT) = sunPos(jdate)
            val noon = fixHour(12.0 + tzHours - lon / 15.0 - eqT)
            val angle = -Math.toDegrees(atan2(1.0, factor + tan(Math.toRadians(kotlin.math.abs(lat - decl)))))
            val num = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
            val den = cosDeg(lat) * cosDeg(decl)
            val ratio = (num / den).coerceIn(-0.9999, 0.9999)
            val ha = acos(ratio) * 180.0 / Math.PI / 15.0
            return noon + ha
        }

        // Refine using fractional-day offsets (5h Fajr, 6h Sunrise, 12h Noon, 15h Asr, 18h Sunset, 19.5h Isha)
        val baseJd = jd - tzHours / 24.0
        val fajr = sunAngleTime(baseJd + 5.0 / 24.0, 18.0, true)
        val sunrise = sunAngleTime(baseJd + 6.0 / 24.0, 0.833, true)
        val (_, eqMid) = sunPos(baseJd + 12.0 / 24.0)
        val dhuhr = fixHour(12.0 + tzHours - lon / 15.0 - eqMid) + 2.0 / 60.0
        val asr = asrTime(baseJd + 15.0 / 24.0, if (hanafi) 2 else 1)
        val maghrib = sunAngleTime(baseJd + 18.0 / 24.0, 0.833, false) + 2.0 / 60.0
        val isha = sunAngleTime(baseJd + 19.5 / 24.0, 18.0, false)
        return DailyPrayerHours(fajr, sunrise, dhuhr, asr, maghrib, isha)
    }

    fun formatHour(decimalHour: Double, use12h: Boolean = true): String {
        val hNorm = fixHour(decimalHour)
        var h = floor(hNorm).toInt()
        var m = floor((hNorm - h) * 60.0 + 0.5).toInt()
        if (m >= 60) {
            m -= 60
            h = (h + 1) % 24
        }
        return if (use12h) {
            val amPm = if (h < 12) "AM" else "PM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            "%d:%02d %s".format(h12, m, amPm)
        } else {
            "%02d:%02d".format(h, m)
        }
    }

    fun qiblaBearingDegrees(lat: Double, lon: Double): Double {
        val kaabaLat = Math.toRadians(21.422487)
        val kaabaLon = Math.toRadians(39.826206)
        val uLat = Math.toRadians(lat)
        val uLon = Math.toRadians(lon)
        val dLon = kaabaLon - uLon
        val y = sin(dLon) * cos(kaabaLat)
        val x = cos(uLat) * sin(kaabaLat) - sin(uLat) * cos(kaabaLat) * cos(dLon)
        val brg = Math.toDegrees(atan2(y, x))
        return ((brg % 360.0) + 360.0) % 360.0
    }

    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
    private fun fixAngle(a: Double): Double {
        var v = a % 360.0
        if (v < 0) v += 360.0
        return v
    }
    private fun fixHour(h: Double): Double {
        var v = h % 24.0
        if (v < 0) v += 24.0
        return v
    }
}
