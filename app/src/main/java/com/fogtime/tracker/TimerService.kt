package com.fogtime.tracker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.max

/**
 * Работает, пока идёт таймер:
 *  - держит уведомление с таймером и кнопками «Стоп» / быстрое переключение;
 *  - рисует плашку вокруг камеры поверх всех приложений (если дано разрешение).
 */
class TimerService : Service() {

    companion object {
        private const val CHANNEL = "timer"
        private const val NOTIF_ID = 1
        private const val ACTION_STOP = "stop"
        private const val ACTION_SWITCH = "switch"
        private const val EXTRA_ID = "id"

        /** Привести сервис в соответствие с данными: запустить, обновить или остановить. */
        fun sync(ctx: Context) {
            val i = Intent(ctx, TimerService::class.java)
            if (Store.running() != null) {
                ContextCompat.startForegroundService(ctx, i)
            } else {
                ctx.stopService(i)
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pill: View? = null
    private var nameView: TextView? = null
    private var timeView: TextView? = null
    private var dotView: View? = null

    /** Контекст для окна поверх приложений (на Android 11+ так правильно). */
    private val overlayCtx: Context by lazy {
        if (Build.VERSION.SDK_INT >= 30) {
            val dm = getSystemService(DisplayManager::class.java)!!
            createDisplayContext(dm.getDisplay(Display.DEFAULT_DISPLAY))
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else {
            this
        }
    }
    private val wm: WindowManager by lazy { overlayCtx.getSystemService(WindowManager::class.java)!! }

    private val tick = object : Runnable {
        override fun run() {
            refreshPill()
            if (pill != null) handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(applicationContext)
        when (intent?.action) {
            ACTION_STOP -> Store.stop(this, sync = false)
            ACTION_SWITCH -> intent.getStringExtra(EXTRA_ID)?.let { Store.toggle(this, it, sync = false) }
        }

        val s = Store.running()
        val a = s?.let { Store.act(it.actId) }
        if (s == null || a == null) {
            shutdown()
            return START_NOT_STICKY
        }

        ensureChannel()
        val n = buildNotification(a, s)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }

        showPill()
        refreshPill()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 1000L)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        removePill()
        super.onDestroy()
    }

    private fun shutdown() {
        handler.removeCallbacks(tick)
        removePill()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---------- уведомление ----------

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)!!
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Таймер", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(a: Act, s: Session): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).setAction(ACTION_STOP),
            flags
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(a.name)
            .setContentText("с ${hm(s.start)}")
            .setUsesChronometer(true)
            .setWhen(s.start)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(a.color.toInt())
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(open)
            .addAction(0, "Стоп", stop)

        Store.recentOthers(a.id, 2).forEachIndexed { i, o ->
            val pi = PendingIntent.getService(
                this, 10 + i,
                Intent(this, TimerService::class.java).setAction(ACTION_SWITCH).putExtra(EXTRA_ID, o.id),
                flags
            )
            b.addAction(0, o.name, pi)
        }
        return b.build()
    }

    // ---------- плашка вокруг камеры ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun showPill() {
        if (pill != null || !Settings.canDrawOverlays(this)) return

        val side = dp(80)
        val h = dp(30)
        val cut = cameraRect()
        val gap = if (cut != null) max(cut.width() + dp(10), dp(26)) else dp(26)
        val total = side * 2 + gap

        val root = LinearLayout(overlayCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = h / 2f
                setColor(Color.BLACK)
                setStroke(dp(1), 0x38F2B66B)
            }
            setOnClickListener {
                val i = Intent(this@TimerService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(i)
            }
        }

        // левая половина: точка + название, прижаты к камере
        val left = LinearLayout(overlayCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            setPadding(dp(10), 0, 0, 0)
        }
        val dot = View(overlayCtx).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        }
        left.addView(dot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) })
        val name = TextView(overlayCtx).apply {
            setTextColor(0xFFEDE6DA.toInt())
            textSize = 12f
            maxLines = 1
            maxWidth = side - dp(26)
            ellipsize = TextUtils.TruncateAt.END
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        left.addView(name, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(left, LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.MATCH_PARENT))

        // промежуток под саму камеру
        root.addView(Space(overlayCtx), LinearLayout.LayoutParams(gap, 1))

        // правая половина: время
        val time = TextView(overlayCtx).apply {
            setTextColor(0xFFE9C99A.toInt())
            textSize = 12f
            maxLines = 1
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
        }
        root.addView(time, LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.MATCH_PARENT))

        val lp = WindowManager.LayoutParams(
            total, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (cut != null) {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = cut.centerX() - total / 2
            lp.y = cut.centerY() - h / 2
        } else {
            lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            lp.x = 0
            lp.y = max(0, (statusBarHeight() - h) / 2)
        }
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            return
        }
        pill = root
        nameView = name
        timeView = time
        dotView = dot
    }

    private fun refreshPill() {
        val s = Store.running() ?: return
        val a = Store.act(s.actId) ?: return
        nameView?.text = a.name
        timeView?.text = formatShort(System.currentTimeMillis() - s.start)
        (dotView?.background as? GradientDrawable)?.setColor(a.color.toInt())
    }

    private fun removePill() {
        pill?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // окно уже убрано
            }
        }
        pill = null
        nameView = null
        timeView = null
        dotView = null
    }

    /** Где на экране камера-«дырка» (Android 11+). */
    private fun cameraRect(): Rect? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val cutout = wm.currentWindowMetrics.windowInsets.displayCutout ?: return null
            cutout.boundingRects.firstOrNull { it.top < dp(80) && it.width() < dp(80) }
        } catch (e: Exception) {
            null
        }
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(28)
    }
}
