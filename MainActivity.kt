package com.vakithadis.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvNextName: TextView
    private lateinit var tvNextTime: TextView
    private lateinit var tvCountdown: TextView
    private lateinit var tvHadith: TextView
    private lateinit var tvCounter: TextView

    private val timeViews = mutableMapOf<String, TextView>()
    private val boxViews = mutableMapOf<String, LinearLayout>()
    private var currentTimings = mapOf<String, String>()
    private var hadithIdx = 0

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000)
        }
    }

    private val prayerOrder = listOf(
        "Fajr" to "İmsak",
        "Sunrise" to "Güneş",
        "Dhuhr" to "Öğle",
        "Asr" to "İkindi",
        "Maghrib" to "Akşam",
        "Isha" to "Yatsı"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvNextName = findViewById(R.id.tvNextName)
        tvNextTime = findViewById(R.id.tvNextTime)
        tvCountdown = findViewById(R.id.tvCountdown)
        tvHadith = findViewById(R.id.tvHadith)
        tvCounter = findViewById(R.id.tvCounter)

        val dateStr = SimpleDateFormat("d MMMM yyyy, EEEE", Locale("tr", "TR")).format(Date())
        findViewById<TextView>(R.id.tvDate).text = dateStr

        timeViews["Fajr"] = findViewById(R.id.tvFajr)
        timeViews["Sunrise"] = findViewById(R.id.tvSunrise)
        timeViews["Dhuhr"] = findViewById(R.id.tvDhuhr)
        timeViews["Asr"] = findViewById(R.id.tvAsr)
        timeViews["Maghrib"] = findViewById(R.id.tvMaghrib)
        timeViews["Isha"] = findViewById(R.id.tvIsha)

        boxViews["Fajr"] = findViewById(R.id.boxFajr)
        boxViews["Sunrise"] = findViewById(R.id.boxSunrise)
        boxViews["Dhuhr"] = findViewById(R.id.boxDhuhr)
        boxViews["Asr"] = findViewById(R.id.boxAsr)
        boxViews["Maghrib"] = findViewById(R.id.boxMaghrib)
        boxViews["Isha"] = findViewById(R.id.boxIsha)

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
        hadithIdx = prefs.getInt("hadith_idx", 0) % ContentRepo.HADITHS.size
        renderHadith()

        currentTimings = PrayerScheduler.getCachedTimings(this)
        renderTimings()

        findViewById<Button>(R.id.btnPrev).setOnClickListener {
            hadithIdx = (hadithIdx - 1 + ContentRepo.HADITHS.size) % ContentRepo.HADITHS.size
            prefs.edit().putInt("hadith_idx", hadithIdx).apply()
            renderHadith()
        }
        findViewById<Button>(R.id.btnNext).setOnClickListener {
            hadithIdx = (hadithIdx + 1) % ContentRepo.HADITHS.size
            prefs.edit().putInt("hadith_idx", hadithIdx).apply()
            renderHadith()
        }
        findViewById<Button>(R.id.btnSync).setOnClickListener { syncAndSchedule() }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            val testIntent = Intent(this, PrayerAlarmReceiver::class.java).apply {
                putExtra("is_test", true)
            }
            sendBroadcast(testIntent)
            tvStatus.text = "Test bildirimi gönderildi ✓"
        }

        syncAndSchedule()
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun renderHadith() {
        tvHadith.text = "“${ContentRepo.HADITHS[hadithIdx]}”"
        tvCounter.text = "${hadithIdx + 1} / ${ContentRepo.HADITHS.size}"
    }

    private fun renderTimings() {
        for ((k, _) in prayerOrder) {
            timeViews[k]?.text = currentTimings[k] ?: "--:--"
        }
        updateCountdown()
    }

    private fun updateCountdown() {
        if (currentTimings.isEmpty()) return
        val cal = Calendar.getInstance()
        val nowSecs = cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)

        var nextKey = "Fajr"
        var nextLabel = "İmsak"
        var nextTime = currentTimings["Fajr"] ?: "--:--"
        var diffSecs = -1

        for ((key, label) in prayerOrder) {
            val t = currentTimings[key] ?: continue
            val parts = t.split(":")
            if (parts.size < 2) continue
            val h = parts[0].toIntOrNull() ?: continue
            val m = parts[1].toIntOrNull() ?: continue
            val pSecs = h * 3600 + m * 60
            if (pSecs > nowSecs) {
                nextKey = key
                nextLabel = label
                nextTime = t
                diffSecs = pSecs - nowSecs
                break
            }
        }

        if (diffSecs < 0) {
            val fajr = currentTimings["Fajr"] ?: "06:00"
            val parts = fajr.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 6
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            diffSecs = (24 * 3600 - nowSecs) + (h * 3600 + m * 60)
        }

        val hh = diffSecs / 3600
        val mm = (diffSecs % 3600) / 60
        val ss = diffSecs % 60
        tvNextName.text = nextLabel
        tvNextTime.text = nextTime
        tvCountdown.text = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)

        for ((key, _) in prayerOrder) {
            boxViews[key]?.setBackgroundResource(
                if (key == nextKey) R.drawable.bg_pill_active else R.drawable.bg_pill_inactive
            )
        }
    }

    private fun syncAndSchedule() {
        tvStatus.text = "Vakitler güncelleniyor..."
        Thread {
            try {
                val (map, count) = PrayerScheduler.fetchAndSchedule(this)
                currentTimings = map
                runOnUiThread {
                    renderTimings()
                    tvStatus.text = "● Hazır · $count vakit için 20 dk kala alarm kuruldu"
                }
            } catch (_: Exception) {
                runOnUiThread {
                    tvStatus.text = "● İnternet bağlantısı kontrol edilsin"
                }
            }
        }.start()
    }
}
