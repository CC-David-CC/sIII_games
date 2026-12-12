package com.ksu.phonegames.orchard_snake

import android.app.Activity
import android.opengl.GLSurfaceView
import android.util.Log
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
            textSize = 18f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        intent.getIntExtra("force_level", 0).let {
            if (it > 0) renderer.debugLevel(it)
        }
        intent.getStringExtra("force_head")?.let { spec ->
            val parts = spec.split(",")
            if (parts.size == 4) {
                renderer.debugHead(parts[0].trim().toInt(), parts[1].trim().toInt(),
                    parts[2].trim().toInt(), parts[3].trim().toInt())
            }
        }
        intent.getStringExtra("force_apple")?.let { spec ->
            val parts = spec.split(",")
            if (parts.size == 2) {
                renderer.debugApple(parts[0].trim().toInt(), parts[1].trim().toInt())
            }
        }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val prefs = getSharedPreferences("orchard_snake", MODE_PRIVATE)
        renderer.wins = prefs.getInt("wins", 0)
        renderer.losses = prefs.getInt("losses", 0)
        renderer.onSaveRecord = { w, l -> prefs.edit().putInt("wins", w).putInt("losses", l).apply() }
        shell.attach(renderer)
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root, hud)
        setContentView(root)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (shell.isPaused) return super.dispatchTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (Math.abs(dx) < 40f && Math.abs(dy) < 40f) {
                    renderer.tap()
                } else if (Math.abs(dx) > Math.abs(dy)) {
                    renderer.swipe(if (dx > 0) 1 else -1, 0)
                } else {
                    renderer.swipe(0, if (dy > 0) -1 else 1)  // screen y is inverted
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
