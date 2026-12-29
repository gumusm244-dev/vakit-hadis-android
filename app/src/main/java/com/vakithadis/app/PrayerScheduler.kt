package com.vakithadis.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

object PrayerScheduler {
    private val PRAYERS = listOf(
        "Fajr" to "İmsak",
        "Dhuhr" to "Öğle",
        "Asr" to "İkindi",
        "Maghrib" to "Akşam",
        "Isha" to "Yatsı"
    )

    fun fetchAndSchedule(context: Context): Pair<String, Int> {
        val url = URL("https://api.aladhan.com/v1/timingsByCity?city=Izmir&country=Turkey&method=13")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        val body = conn.inputStream.bufferedReader().readText()
        conn.disconnect()

        val timings = JSONObject(body).getJSONObject("data").getJSONObject("timings")
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val summary = StringBuilder()
        var scheduledCount = 0
        val now = System.currentTimeMillis()

        for ((key, label) in PRAYERS) {
            val raw = timings.optString(key, "").split(" ")[0]
            summary.append("$label: $raw\n")
            val parts = raw.split(":")
            if (parts.size < 2) continue
            val h = parts[0].toIntOrNull() ?: continue
            val m = parts[1].toIntOrNull() ?: continue

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, -20)
            }
            if (cal.timeInMillis <= now) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }

            val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                putExtra("prayer_name", label)
                putExtra("prayer_time", raw)
                putExtra("is_test", false)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                key.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
                scheduledCount++
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                scheduledCount++
            }
        }

        val prefs = context.getSharedPreferences("vakit_hadis", Context.MODE_PRIVATE)
        prefs.edit().putString("last_summary", summary.toString().trim()).apply()
        return summary.toString().trim() to scheduledCount
    }
}
