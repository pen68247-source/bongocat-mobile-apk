package com.bongocat.mobile

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import java.lang.ref.WeakReference

class BongoOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var catIdle: ImageView? = null
    private var catActive: ImageView? = null
    private var pawImg: ImageView? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val heldKeys = ArrayList<String>()

    private val safetyRelease = Runnable {
        heldKeys.clear()
        renderPose()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instanceRef = WeakReference(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        buildOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        applySavedTransform()
        return START_STICKY
    }

    private fun buildOverlay() {
        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        val container = FrameLayout(this).apply {
            alpha = prefs.getFloat("alpha", 1f).coerceIn(0.2f, 1f)
        }

        val bgView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            BongoSprites.getBackground()?.let { setImageBitmap(it) }
        }
        val idle = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            BongoSprites.getCover()?.let { setImageBitmap(it) }
        }
        val active = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            BongoSprites.getActive()?.let { setImageBitmap(it) }
            visibility = View.INVISIBLE
        }
        val paw = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.INVISIBLE
        }

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        container.addView(bgView, lp)
        container.addView(idle, lp)
        container.addView(active, lp)
        container.addView(paw, lp)

        rootView = container
        catIdle = idle
        catActive = active
        pawImg = paw

        try {
            windowManager?.addView(container, createParams())
        } catch (_: Exception) {
            rootView = null
            stopSelf()
        }
    }

    private fun createParams(): WindowManager.LayoutParams {
        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density
        val baseW = 240f * density
        val baseH = baseW * 354f / 612f
        val scale = prefs.getFloat("scale", 1f).coerceIn(0.4f, 2.6f)
        val posX = prefs.getFloat("pos_x", 40f * density).toInt()
        val posY = prefs.getFloat("pos_y", 40f * density).toInt()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            (baseW * scale).toInt(),
            (baseH * scale).toInt(),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = posX
            y = posY
        }
    }

    private fun applySavedTransform() {
        val view = rootView ?: return
        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        view.alpha = prefs.getFloat("alpha", 1f).coerceIn(0.2f, 1f)
        try {
            windowManager?.updateViewLayout(view, createParams())
        } catch (_: Exception) {}
    }

    private fun setViewHidden(hidden: Boolean) {
        mainHandler.post {
            rootView?.visibility = if (hidden) View.GONE else View.VISIBLE
        }
    }

    private fun renderPose() {
        val idle = catIdle ?: return
        val active = catActive ?: return
        val paw = pawImg ?: return

        if (heldKeys.isEmpty()) {
            paw.visibility = View.INVISIBLE
            active.visibility = View.INVISIBLE
            idle.visibility = View.VISIBLE
            return
        }

        val currentKey = heldKeys.last()
        val bmp = BongoSprites.getKeyBitmap(this, currentKey)
        if (bmp != null) {
            idle.visibility = View.INVISIBLE
            active.visibility = View.VISIBLE
            paw.setImageBitmap(bmp)
            paw.visibility = View.VISIBLE
        } else {
            // Segurança extra: nunca mostra catActive sem pata
            paw.visibility = View.INVISIBLE
            active.visibility = View.INVISIBLE
            idle.visibility = View.VISIBLE
        }
    }

    private fun handleKey(action: String, rawKey: String) {
        val k = rawKey.uppercase()
        mainHandler.post {
            mainHandler.removeCallbacks(safetyRelease)
            if (action == "down") {
                heldKeys.remove(k)
                heldKeys.add(k) // sempre pula imediatamente para a tecla mais nova!
                renderPose()
                mainHandler.postDelayed(safetyRelease, 1200)
            } else {
                heldKeys.remove(k)
                renderPose()
                if (heldKeys.isNotEmpty()) {
                    mainHandler.postDelayed(safetyRelease, 1200)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(safetyRelease)
        rootView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        rootView = null
        if (instanceRef?.get() === this) instanceRef = null
    }

    companion object {
        private var instanceRef: WeakReference<BongoOverlayService>? = null

        fun isRunning(): Boolean = instanceRef?.get() != null

        fun setHidden(hidden: Boolean) {
            instanceRef?.get()?.setViewHidden(hidden)
        }

        fun onKeyEvent(action: String, key: String) {
            instanceRef?.get()?.handleKey(action, key)
        }

        fun refreshLayout() {
            instanceRef?.get()?.let { svc ->
                svc.mainHandler.post { svc.applySavedTransform() }
            }
        }

        fun start(ctx: Context) {
            try {
                ctx.startService(Intent(ctx, BongoOverlayService::class.java))
            } catch (_: Exception) {}
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, BongoOverlayService::class.java))
            } catch (_: Exception) {}
        }
    }
}
