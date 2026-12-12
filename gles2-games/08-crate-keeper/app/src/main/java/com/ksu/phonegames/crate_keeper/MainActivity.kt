package com.ksu.phonegames.crate_keeper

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

    private var downX = 0f
    private var downY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        hud = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(24, 32, 24, 24)
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val prefs = getSharedPreferences("crate_keeper", MODE_PRIVATE)
        renderer.bestMoves = prefs.getInt("best", 0)
        renderer.onSaveBest = { b -> prefs.edit().putInt("best", b).apply() }
        shell.attach(renderer)
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.label(root, "UNDO", 360f / 720f, 1072f / 1280f)
        shell.addTo(root, hud)
        setContentView(root)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (shell.isPaused) return super.dispatchTouchEvent(event)
        val w = glSurfaceView.width.toFloat()
        val h = glSurfaceView.height.toFloat()
        if (w <= 0 || h <= 0) return super.dispatchTouchEvent(event)
        val hh = h / w
        val gx = event.x / w * 2f - 1f
        val gy = (1f - event.y / h * 2f) * hh
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (Math.abs(dx) < 40f && Math.abs(dy) < 40f) {
                    renderer.tapAt(gx, gy)
                } else if (Math.abs(dx) > Math.abs(dy)) {
                    renderer.swipe(0, if (dx > 0) 1 else -1)   // horizontal: dc
                } else {
                    renderer.swipe(if (dy > 0) 1 else -1, 0)   // vertical: dr (row grows downward)
                }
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
