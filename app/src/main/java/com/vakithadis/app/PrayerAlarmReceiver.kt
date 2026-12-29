package com.vakithadis.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("prayer_name") ?: "Ezan"
        val prayerTime = intent.getStringExtra("prayer_time") ?: ""
        val isTest = intent.getBooleanExtra("is_test", false)

        val prefs = context.getSharedPreferences("vakit_hadis", Context.MODE_PRIVATE)
        val idx = prefs.getInt("hadith_idx", 0) % ContentRepo.HADITHS.size
        val hadith = ContentRepo.HADITHS[idx]
        prefs.edit().putInt("hadith_idx", (idx + 1) % ContentRepo.HADITHS.size).apply()

        val title = if (isTest) {
            "Vakit & Hadis Test Bildirimi"
        } else {
            "$prayerName vaktine 20 dakika kaldı ($prayerTime)"
        }

        showNotification(context, title, hadith, prayerName.hashCode())

        if (!isTest) {
            // Bir sonraki günü de otomatik taze tut
            Thread {
                try {
                    PrayerScheduler.fetchAndSchedule(context)
                } catch (_: Exception) {}
            }.start()
        }
    }

    companion object {
        const val CHANNEL_ID = "vakit_hadis_alerts"

        fun showNotification(context: Context, title: String, body: String, notifId: Int) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Ezan 20 dk Kala Bildirimleri",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Ezan vaktine 20 dakika kala sesli hadis bildirimi"
                    enableVibration(true)
                    setSound(soundUri, attrs)
                }
                nm.createNotificationChannel(channel)
            }

            val openIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                notifId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(soundUri)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()

            nm.notify(notifId, notification)
        }
    }
}
