package com.gesertepi

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cfg", MODE_PRIVATE) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
        slider(box, "Sensitivitas (%)", "sens", 100, 50, 300)
        slider(box, "Jarak aktivasi / pengaman (dp)", "slop", 36, 16, 100)
        slider(box, "Lebar area sentuh (dp)", "width", 16, 8, 32)
        slider(box, "Tinggi area sentuh (% layar)", "height", 60, 30, 100)
        button(box, "1. Izinkan tampil di atas aplikasi lain") { open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }
        button(box, "2. Izinkan ubah kecerahan") { open(Settings.ACTION_MANAGE_WRITE_SETTINGS) }
        button(box, "AKTIFKAN") {
            if (Settings.canDrawOverlays(this) && Settings.System.canWrite(this))
                startForegroundService(Intent(this, EdgeService::class.java))
            else Toast.makeText(this, "Berikan izin 1 dan 2 dulu", Toast.LENGTH_SHORT).show()
        }
        button(box, "MATIKAN") { stopService(Intent(this, EdgeService::class.java)) }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(box) })
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }

    private fun open(action: String) = startActivity(Intent(action, Uri.parse("package:$packageName")))

    private fun button(box: LinearLayout, label: String, run: () -> Unit) =
        box.addView(Button(this).apply { text = label; setOnClickListener { run() } })

    private fun slider(box: LinearLayout, label: String, key: String, def: Int, lo: Int, hi: Int) {
        val title = TextView(this).apply { text = "$label: ${prefs.getInt(key, def)}" }
        val bar = SeekBar(this).apply { max = hi - lo; progress = prefs.getInt(key, def) - lo; setPadding(32, 16, 32, 48) }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) {
                title.text = "$label: ${v + lo}"
                prefs.edit().putInt(key, v + lo).apply()
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        box.addView(title); box.addView(bar)
    }
}
