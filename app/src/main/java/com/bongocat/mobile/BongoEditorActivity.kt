package com.bongocat.mobile

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BongoEditorActivity : AppCompatActivity() {

    private lateinit var bongoBox: FrameLayout
    private lateinit var scalePill: TextView
    private var currentScale = 1f
    private var currentAlpha = 1f
    private var baseW = 0f
    private var baseH = 0f
    private var posX = 0f
    private var posY = 0f
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var isDragging = false

    override fun onResume() {
        super.onResume()
        BongoOverlayService.setHidden(true)
    }

    override fun onPause() {
        super.onPause()
        BongoOverlayService.setHidden(false)
    }

    private fun applyBoxBounds() {
        val w = (baseW * currentScale).toInt().coerceAtLeast(1)
        val h = (baseH * currentScale).toInt().coerceAtLeast(1)
        val lp = bongoBox.layoutParams as FrameLayout.LayoutParams
        lp.width = w
        lp.height = h
        bongoBox.layoutParams = lp
        bongoBox.x = posX
        bongoBox.y = posY
        bongoBox.alpha = currentAlpha
        scalePill.text = "Tamanho: ${(currentScale * 100).toInt()}%"
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )

        val prefs = getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density
        baseW = 240f * density
        baseH = baseW * 354f / 612f

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#2B2D31"))
        }

        val boxBg = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke((1.5f * density).toInt(), Color.parseColor("#66FFFFFF"), 8f * density, 5f * density)
            cornerRadius = 8f * density
        }
        bongoBox = FrameLayout(this).apply {
            background = boxBg
            pivotX = 0f
            pivotY = 0f
        }

        val bgView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            BongoSprites.getBackground()?.let { setImageBitmap(it) }
        }
        val coverView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            BongoSprites.getCover()?.let { setImageBitmap(it) }
        }
        val imgLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        bongoBox.addView(bgView, imgLp)
        bongoBox.addView(coverView, imgLp)

        currentScale = prefs.getFloat("scale", 1f).coerceIn(0.4f, 2.6f)
        currentAlpha = prefs.getFloat("alpha", 1f).coerceIn(0.2f, 1f)
        posX = prefs.getFloat("pos_x", 60f * density)
        posY = prefs.getFloat("pos_y", 72f * density)

        val boxLp = FrameLayout.LayoutParams(
            (baseW * currentScale).toInt(),
            (baseH * currentScale).toInt()
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        root.addView(bongoBox, boxLp)
        bongoBox.x = posX
        bongoBox.y = posY
        bongoBox.alpha = currentAlpha

        // Barra inferior compacta: Tamanho + controle de Opacidade (padrão 100% sólido!)
        val bottomBarBg = GradientDrawable().apply {
            setColor(Color.parseColor("#CC1E1F22"))
            cornerRadius = 22f * density
        }
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bottomBarBg
            elevation = 12f * density
            setPadding((14f * density).toInt(), (6f * density).toInt(), (14f * density).toInt(), (6f * density).toInt())
        }

        scalePill = TextView(this).apply {
            text = "Tamanho: ${(currentScale * 100).toInt()}%"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, (14f * density).toInt(), 0)
        }

        val alphaLabel = TextView(this).apply {
            text = "Opacidade: ${(currentAlpha * 100).toInt()}%"
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, (8f * density).toInt(), 0)
        }

        val alphaSeek = SeekBar(this).apply {
            max = 80 // 20% .. 100%
            progress = ((currentAlpha - 0.2f) * 100f).toInt().coerceIn(0, 80)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                    currentAlpha = (20 + prog) / 100f
                    bongoBox.alpha = currentAlpha
                    alphaLabel.text = "Opacidade: ${20 + prog}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        bottomBar.addView(scalePill)
        bottomBar.addView(alphaLabel)
        bottomBar.addView(alphaSeek, LinearLayout.LayoutParams((160f * density).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))

        root.addView(
            bottomBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = (14f * density).toInt() }
        )

        // Só os 2 botões flutuantes limpos no topo (sem texto gigante no meio)
        val cancelBg = GradientDrawable().apply {
            setColor(Color.parseColor("#CC3A3D42"))
            cornerRadius = 20f * density
        }
        val btnCancel = Button(this).apply {
            text = "Cancelar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 14f
            background = cancelBg
            elevation = 12f * density
            setPadding((18f * density).toInt(), 0, (18f * density).toInt(), 0)
            setOnClickListener { finish() }
        }
        root.addView(
            btnCancel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                (40f * density).toInt(),
                Gravity.TOP or Gravity.START
            ).apply {
                leftMargin = (16f * density).toInt()
                topMargin = (12f * density).toInt()
            }
        )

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
            elevation = 12f * density
            setPadding((22f * density).toInt(), 0, (22f * density).toInt(), 0)
            setOnClickListener {
                prefs.edit()
                    .putFloat("pos_x", posX)
                    .putFloat("pos_y", posY)
                    .putFloat("scale", currentScale)
                    .putFloat("alpha", currentAlpha)
                    .apply()
                BongoOverlayService.refreshLayout()
                finish()
            }
        }
        root.addView(
            btnSave,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                (40f * density).toInt(),
                Gravity.TOP or Gravity.END
            ).apply {
                rightMargin = (16f * density).toInt()
                topMargin = (12f * density).toInt()
            }
        )

        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    val prevW = baseW * currentScale
                    val prevH = baseH * currentScale
                    val nextScale = (currentScale * d.scaleFactor).coerceIn(0.4f, 2.6f)
                    val nextW = baseW * nextScale
                    val nextH = baseH * nextScale
                    posX -= (nextW - prevW) / 2f
                    posY -= (nextH - prevH) / 2f
                    currentScale = nextScale
                    applyBoxBounds()
                    return true
                }
            }
        )

        bongoBox.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            if (e.pointerCount > 1) {
                isDragging = false
                return@setOnTouchListener true
            }
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragOffsetX = posX - e.rawX
                    dragOffsetY = posY - e.rawY
                    isDragging = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDragging) {
                        posX = e.rawX + dragOffsetX
                        posY = e.rawY + dragOffsetY
                        bongoBox.x = posX
                        bongoBox.y = posY
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    true
                }
                else -> true
            }
        }

        root.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            true
        }

        setContentView(root)
    }
}
