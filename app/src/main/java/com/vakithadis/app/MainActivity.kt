package com.vakithadis.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvTimings: TextView
    private lateinit var tvHadith: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvTimings = findViewById(R.id.tvTimings)
        tvHadith = findViewById(R.id.tvHadith)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }

        val prefs = getSharedPreferences("vakit_hadis", Context.MODE_PRIVATE)
        val cached = prefs.getString("last_summary", null)
        if (!cached.isNullOrEmpty()) tvTimings.text = cached
        val idx = prefs.getInt("hadith_idx", 0) % ContentRepo.HADITHS.size
        tvHadith.text = ContentRepo.HADITHS[idx]

        findViewById<Button>(R.id.btnSync).setOnClickListener { syncAndSchedule() }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            val testIntent = Intent(this, PrayerAlarmReceiver::class.java).apply {
                putExtra("is_test", true)
            }
            sendBroadcast(testIntent)
            tvStatus.text = "Test bildirimi gönderildi!"
        }

        syncAndSchedule()
    }

    private fun syncAndSchedule() {
        tvStatus.text = "Vakitler alınıyor ve alarmlar kuruluyor..."
        Thread {
            try {
                val (summary, count) = PrayerScheduler.fetchAndSchedule(this)
                runOnUiThread {
                    tvTimings.text = summary
                    tvStatus.text = "Hazır ✓ ($count vakit için 20 dk kala alarm kuruldu)"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "İnternet bağlantısı kontrol edilsin"
                }
            }
        }.start()
    }
}
