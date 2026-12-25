package com.bongocat.mobile

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BongoEditorActivity : AppCompatActivity() {

    private lateinit var bongoBox: FrameLayout
    private lateinit var scalePill: TextView
    private var currentScale = 1f
    private var baseW = 0f
    private var baseH = 0f
    private var dX = 0f
    private var dY = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density
        baseW = 240f * density
        baseH = baseW * 354f / 612f

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#2B2D31"))
        }

        // Caixa do Bongo com borda tracejada suave
        val boxBg = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke((1.5f * density).toInt(), Color.parseColor("#80FFFFFF"), 10f * density, 6f * density)
            cornerRadius = 10f * density
        }
        bongoBox = FrameLayout(this).apply {
            background = boxBg
            clipChildren = false
            clipToPadding = false
        }

        val bgView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            assets.open("sprites/background.png").use { setImageBitmap(BitmapFactory.decodeStream(it)) }
        }
        val coverView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            assets.open("sprites/cover.png").use { setImageBitmap(BitmapFactory.decodeStream(it)) }
        }
        val imgLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        bongoBox.addView(bgView, imgLp)
        bongoBox.addView(coverView, imgLp)

        // Alça de mover (✥) no canto superior direito — estilo editor de HUD de Minecraft
        val handleSize = (42f * density).toInt()
        val handleBg = GradientDrawable().apply {
            setColor(Color.parseColor("#007AFF"))
            shape = GradientDrawable.OVAL
            setStroke((2f * density).toInt(), Color.WHITE)
        }
        val moveHandle = TextView(this).apply {
            text = "✥"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = handleBg
            elevation = 8f * density
        }
        val handleLp = FrameLayout.LayoutParams(handleSize, handleSize).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = (-14f * density).toInt()
            rightMargin = (-14f * density).toInt()
        }
        bongoBox.addView(moveHandle, handleLp)

        // Estado salvo
        currentScale = prefs.getFloat("scale", 1f).coerceIn(0.4f, 2.6f)
        val savedX = prefs.getFloat("pos_x", 60f * density)
        val savedY = prefs.getFloat("pos_y", 72f * density)

        val boxLp = FrameLayout.LayoutParams(baseW.toInt(), baseH.toInt()).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        root.addView(bongoBox, boxLp)
        bongoBox.x = savedX
        bongoBox.y = savedY
        bongoBox.scaleX = currentScale
        bongoBox.scaleY = currentScale

        // Barra superior: Cancelar | título | Salvar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((16f * density).toInt(), (10f * density).toInt(), (16f * density).toInt(), (10f * density).toInt())
            setBackgroundColor(Color.parseColor("#CC1E1F22"))
        }

        val cancelBg = GradientDrawable().apply {
            setColor(Color.parseColor("#40FFFFFF"))
            cornerRadius = 20f * density
        }
        val btnCancel = Button(this).apply {
            text = "Cancelar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 14f
            background = cancelBg
            setPadding((18f * density).toInt(), 0, (18f * density).toInt(), 0)
            setOnClickListener { finish() }
        }

        val title = TextView(this).apply {
            text = "Configurar o Bongo  •  Arraste ✥ para mover  •  Pinça para tamanho"
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val saveBg = GradientDrawable().apply {
            setColor(Color.parseColor("#007AFF"))
            cornerRadius = 20f * density
        }
        val btnSave = Button(this).apply {
            text = "Salvar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            background = saveBg
            setPadding((22f * density).toInt(), 0, (22f * density).toInt(), 0)
            setOnClickListener {
                prefs.edit()
                    .putFloat("pos_x", bongoBox.x)
                    .putFloat("pos_y", bongoBox.y)
                    .putFloat("scale", currentScale)
                    .apply()
                BongoOverlayService.refreshLayout()
                finish()
            }
        }

        topBar.addView(btnCancel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (38f * density).toInt()))
        topBar.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        topBar.addView(btnSave, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (38f * density).toInt()))

        root.addView(
            topBar,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        )

        // Indicador discreto de tamanho
        val pillBg = GradientDrawable().apply {
            setColor(Color.parseColor("#AA000000"))
            cornerRadius = 16f * density
        }
        scalePill = TextView(this).apply {
            text = "Tamanho: ${(currentScale * 100).toInt()}%"
            setTextColor(Color.WHITE)
            textSize = 12f
            background = pillBg
            setPadding((14f * density).toInt(), (6f * density).toInt(), (14f * density).toInt(), (6f * density).toInt())
        }
        root.addView(
            scalePill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = (14f * density).toInt() }
        )

        // Mover segurando a alça ✥
        moveHandle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = bongoBox.x - e.rawX
                    dY = bongoBox.y - e.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    bongoBox.x = e.rawX + dX
                    bongoBox.y = e.rawY + dY
                    true
                }
                else -> false
            }
        }

        // Movimento de pinça com 2 dedos em qualquer lugar da tela/Bongo
        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    currentScale = (currentScale * d.scaleFactor).coerceIn(0.4f, 2.6f)
                    bongoBox.scaleX = currentScale
                    bongoBox.scaleY = currentScale
                    scalePill.text = "Tamanho: ${(currentScale * 100).toInt()}%"
                    return true
                }
            }
        )

        root.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            true
        }
        bongoBox.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            true
        }

        setContentView(root)
    }
}
