package com.ksu.phonegames.sliding_picture

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import com.ksu.phonegames.core.UiShell

class MainActivity : Activity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var hud: TextView
    private lateinit var renderer: GameRenderer
    private val shell = UiShell(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        hud = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(24, 32, 24, 24)
            textSize = 18f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val prefs = getSharedPreferences("sliding_picture", MODE_PRIVATE)
        renderer.bestMoves = prefs.getInt("best", 0)
        renderer.onSaveBest = { b -> prefs.edit().putInt("best", b).apply() }
        shell.attach(renderer)
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        // hold-to-preview button sits below the board's lowest row
        val previewBtn = TextView(this).apply {
            text = "HOLD: PREVIEW"
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0x88000000.toInt())
            setPadding(20, 10, 20, 10)
            textSize = 14f
        }
        previewBtn.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> renderer.setPreview(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.setPreview(false)
            }
            true
        }
        root.addView(previewBtn, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            bottomMargin = 12
            leftMargin = 12
        })
        shell.addTo(root, hud)
        setContentView(root)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (shell.isPaused) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val w = glSurfaceView.width.toFloat()
            val h = glSurfaceView.height.toFloat()
            if (w > 0 && h > 0) {
                val hh = h / w
                val gx = event.x / w * 2f - 1f
                val gy = (1f - event.y / h * 2f) * hh
                renderer.tapAt(gx, gy)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onResume() {
        super.onResume()
        renderer.resetClock()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        if (renderer.isPlaying) renderer.togglePause()
        glSurfaceView.onPause()
        super.onPause()
    }
}
