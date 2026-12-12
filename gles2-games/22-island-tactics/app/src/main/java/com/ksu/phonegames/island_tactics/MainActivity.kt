package com.ksu.phonegames.island_tactics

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
            setPadding(64, 8, 64, 8)
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        if (intent.hasExtra("map")) renderer.forceMap = intent.getIntExtra("map", 0)
        if (intent.hasExtra("moves")) {
            renderer.movesScript = (intent.getStringExtra("moves") ?: "").split(";").mapNotNull { p ->
                val f = p.split(",")
                if (f.size == 2) f[0].trim().toInt() to f[1].trim().toInt() else null
            }.ifEmpty { null }
        }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val prefs = getSharedPreferences("island_tactics", MODE_PRIVATE)
        renderer.matchWins[0] = prefs.getInt("m0", 0)
        renderer.matchWins[1] = prefs.getInt("m1", 0)
        renderer.onSaveMatch = { a, b -> prefs.edit().putInt("m0", a).putInt("m1", b).apply() }
        renderer.showMenu()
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
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val w = glSurfaceView.width.toFloat()
            val h = glSurfaceView.height.toFloat()
            if (w > 0 && h > 0) {
                val hh = h / w
                val gx = event.x / w * 2f - 1f
                val gy = (1f - event.y / h * 2f) * hh
                if (renderer.inMenu) {
                    renderer.startMatch(event.y >= h / 2f)
                } else {
                    val c = Math.round((gx + 1f) / (2f / 6f) - 0.5f).toInt()
                    val r = Math.round((1.2f - gy) / 0.45f).toInt()
                    renderer.tapCell(c, r)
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
