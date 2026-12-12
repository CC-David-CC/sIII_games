package com.ksu.phonegames.pocket_pet

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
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
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer(applicationContext) { text -> runOnUiThread { hud.text = text } }
        renderer.restore()
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(-1, -2).apply { gravity = Gravity.BOTTOM }
        }
        fun btn(label: String, fn: () -> Unit) = Button(this).apply {
            text = label
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { fn() }
        }
        bar.addView(btn("FEED") { renderer.feed() })
        bar.addView(btn("PLAY") { renderer.play() })
        bar.addView(btn("BED") { renderer.bed() })
        renderer.showMenu()
        shell.attach(renderer)
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        root.addView(bar)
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
            if (!renderer.isPlaying) {
                renderer.screenTap()
                return true
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onPause() {
        if (renderer.isPlaying) renderer.togglePause()
        renderer.saveNow()
        glSurfaceView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        renderer.resetClock()
        glSurfaceView.onResume()
    }
}
