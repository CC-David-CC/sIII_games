package com.ksu.phonegames.one_button_platformer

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
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
        }
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        if (intent.hasExtra("drill")) renderer.startDrill()
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        shell.attach(renderer)
        // drill hooks run after attach so the shell menu cannot overwrite them
        intent.getIntExtra("force_course", 0).let {
            if (it > 0) renderer.debugCourse(it)
        }
        intent.getFloatExtra("freeze", 0f).let {
            if (it > 0f) renderer.debugFreeze(it)
        }
        if (intent.getBooleanExtra("coyote", false)) renderer.debugCoyoteTap()
        if (intent.getBooleanExtra("buffer", false)) renderer.debugBufferTap()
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
        // taps must run on the GL thread: physics state is only touched there,
        // and a main-thread tap can otherwise interleave mid-step (seen on first launch)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) glSurfaceView.queueEvent { renderer.tap() }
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
