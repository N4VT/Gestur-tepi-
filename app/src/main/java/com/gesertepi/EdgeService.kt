package com.gesertepi

import android.app.*
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.media.AudioManager
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.TextView
import kotlin.math.*

class EdgeService : Service() {
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val views = mutableListOf<View>()
    private lateinit var label: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val hide = Runnable { label.animate().alpha(0f).duration = 300 }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("edge", "GeserTepi", NotificationManager.IMPORTANCE_MIN))
        val tap = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        startForeground(1, Notification.Builder(this, "edge").setContentTitle("GeserTepi aktif")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).setContentIntent(tap).build())
        build()
        return START_STICKY
    }

    // Dibangun ulang saat layar diputar
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); build() }
    override fun onDestroy() { clear(); super.onDestroy() }

    private fun clear() {
        handler.removeCallbacks(hide)
        views.forEach { wm.removeView(it) }
        views.clear()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun params(w: Int, h: Int, gravity: Int, extra: Int = 0) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or extra, PixelFormat.TRANSLUCENT
    ).also { it.gravity = gravity }

    private fun build() {
        clear()
        if (!Settings.canDrawOverlays(this)) return
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        val height = resources.displayMetrics.heightPixels * prefs.getInt("height", 60) / 100
        for (right in listOf(false, true)) {
            val side = if (right) Gravity.RIGHT else Gravity.LEFT
            val strip = Strip(right, prefs.getInt("slop", 36), prefs.getInt("sens", 100) / 100f)
            add(strip, params(dp(prefs.getInt("width", 16)), height, side or Gravity.CENTER_VERTICAL))
        }
        label = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 18f; alpha = 0f
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0xCC222222.toInt()); cornerRadius = dp(20).toFloat() }
        }
        val lp = params(-2, -2, Gravity.CENTER_VERTICAL or Gravity.LEFT, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        lp.x = dp(40); lp.alpha = 0.8f
        add(label, lp)
    }

    private fun add(v: View, lp: WindowManager.LayoutParams) { wm.addView(v, lp); views.add(v) }

    private fun maxBright(): Int {
        val id = resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        return if (id != 0) resources.getInteger(id) else 255
    }

    private fun read(volume: Boolean): Float =
        if (volume) audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        else sqrt(Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128).toFloat() / maxBright()).coerceIn(0f, 1f)

    private fun write(volume: Boolean, p: Float) {
        runCatching {
            if (volume) {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (p * max).roundToInt(), 0) // 0 = tanpa panel
            } else {
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                // Kurva kuadrat agar perubahan terasa rata di mata
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, max(1, (p * p * maxBright()).roundToInt()))
            }
        }
    }

    private inner class Strip(val volume: Boolean, val slop: Int, val sens: Float) : View(this@EdgeService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var x0 = 0f
        private var y0 = 0f
        private var start = 0f
        private var level = 0f
        private var active = false

        override fun onDraw(c: Canvas) {
            val w = dp(if (active) 4 else 2).toFloat()
            val left = if (volume) width - w else 0f
            paint.color = if (active) 0x55FFFFFF else 0x30888888
            c.drawRect(left, 0f, left + w, height.toFloat(), paint)
            if (active) {
                paint.color = Color.WHITE
                c.drawRect(left, height * (1 - level), left + w, height.toFloat(), paint)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; active = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(e.rawX - x0)
                    val dy = abs(e.rawY - y0)
                    // Pengaman: harus cukup jauh DAN dominan vertikal (bukan gestur back)
                    if (!active && dy > dp(slop) && dy > dx * 1.5f) {
                        active = true; y0 = e.rawY; start = read(volume); level = start
                        handler.removeCallbacks(hide)
                        label.animate().alpha(1f).duration = 150
                    }
                    if (active) {
                        level = (start + (y0 - e.rawY) / dp(300) * sens).coerceIn(0f, 1f)
                        write(volume, level)
                        val shown = if (volume) read(true) else level
                        label.text = (if (volume) "Volume " else "Cerah ") + "${(shown * 100).roundToInt()}%"
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    active = false; invalidate()
                    handler.postDelayed(hide, 600)
                }
            }
            return true
        }
    }
}
