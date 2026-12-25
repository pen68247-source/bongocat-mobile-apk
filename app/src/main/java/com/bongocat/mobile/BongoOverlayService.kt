package com.bongocat.mobile

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
    private val keyCache = HashMap<String, Bitmap>()
    private val autoUpRunnable = Runnable {
        pawImg?.visibility = View.INVISIBLE
        catActive?.visibility = View.INVISIBLE
        catIdle?.visibility = View.VISIBLE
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

    private fun handleKey(action: String, key: String) {
        mainHandler.post {
            val idle = catIdle ?: return@post
            val active = catActive ?: return@post
            val paw = pawImg ?: return@post

            mainHandler.removeCallbacks(autoUpRunnable)
            if (action == "down") {
                idle.visibility = View.INVISIBLE
                active.visibility = View.VISIBLE
                val file = KEY_TO_FILE[key.uppercase()]
                if (file != null) {
                    val bmp = keyCache[file] ?: BongoSprites.loadKeySprite(this, file)?.also { keyCache[file] = it }
                    if (bmp != null) {
                        paw.setImageBitmap(bmp)
                        paw.visibility = View.VISIBLE
                    }
                } else {
                    paw.visibility = View.INVISIBLE
                }
                mainHandler.postDelayed(autoUpRunnable, 140)
            } else {
                paw.visibility = View.INVISIBLE
                active.visibility = View.INVISIBLE
                idle.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(autoUpRunnable)
        rootView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        rootView = null
        if (instanceRef?.get() === this) instanceRef = null
    }

    companion object {
        private var instanceRef: WeakReference<BongoOverlayService>? = null

        private val KEY_TO_FILE = mapOf(
            "A" to "left-keys/KeyA.png", "B" to "left-keys/KeyB.png", "C" to "left-keys/KeyC.png",
            "D" to "left-keys/KeyD.png", "E" to "left-keys/KeyE.png", "F" to "left-keys/KeyF.png",
            "G" to "left-keys/KeyG.png", "H" to "left-keys/KeyH.png", "I" to "left-keys/KeyI.png",
            "J" to "left-keys/KeyJ.png", "K" to "left-keys/KeyK.png", "L" to "left-keys/KeyL.png",
            "M" to "left-keys/KeyM.png", "N" to "left-keys/KeyN.png", "O" to "left-keys/KeyO.png",
            "P" to "left-keys/KeyP.png", "Q" to "left-keys/KeyQ.png", "R" to "left-keys/KeyR.png",
            "S" to "left-keys/KeyS.png", "T" to "left-keys/KeyT.png", "U" to "left-keys/KeyU.png",
            "V" to "left-keys/KeyV.png", "W" to "left-keys/KeyW.png", "X" to "left-keys/KeyX.png",
            "Y" to "left-keys/KeyY.png", "Z" to "left-keys/KeyZ.png",
            "0" to "left-keys/Num0.png", "1" to "left-keys/Num1.png", "2" to "left-keys/Num2.png",
            "3" to "left-keys/Num3.png", "4" to "left-keys/Num4.png", "5" to "left-keys/Num5.png",
            "6" to "left-keys/Num6.png", "7" to "left-keys/Num7.png", "8" to "left-keys/Num8.png",
            "9" to "left-keys/Num9.png",
            "SPACE" to "left-keys/Space.png", "SHIFT" to "left-keys/Shift.png",
            "CTRL" to "left-keys/Control.png", "ALT" to "left-keys/Alt.png",
            "TAB" to "left-keys/Tab.png", "CAPS" to "left-keys/CapsLock.png",
            "ENTER" to "left-keys/Return.png", "ESC" to "left-keys/Escape.png",
            "BACKSPACE" to "left-keys/Backspace.png", "DELETE" to "left-keys/Delete.png",
            "BACKQUOTE" to "left-keys/BackQuote.png", "SLASH" to "left-keys/Slash.png"
        )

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
