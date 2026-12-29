package com.vakithadis.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Thread {
                try {
                    PrayerScheduler.fetchAndSchedule(context)
                } catch (_: Exception) {}
            }.start()
        }
    }
}
