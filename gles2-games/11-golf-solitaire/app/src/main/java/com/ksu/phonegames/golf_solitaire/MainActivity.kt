package com.ksu.phonegames.golf_solitaire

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
    private lateinit var replayBtn: TextView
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
        if (intent.hasExtra("practice")) renderer.practiceDeal()
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        shell.attach(renderer)
        // drill hooks run after attach so the shell menu cannot overwrite them
        intent.getBooleanExtra("practice", false).let {
            if (it) {
                renderer.drillMode = true
                renderer.debugPractice()
            }
        }
        intent.getIntExtra("force_deal", 0).let {
            if (it > 0) {
                renderer.drillMode = true
                renderer.debugDeal(it)
            }
        }
        intent.getStringExtra("replay")?.let { renderer.debugReplay(it) }
        replayBtn = TextView(this).apply {
            text = "REPLAY: RANDOM DEAL"
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0x88000000.toInt())
            setPadding(20, 10, 20, 10)
            textSize = 14f
        }
        replayBtn.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN && renderer.inMenu) {
                renderer.debugRandom()
            }
            true
        }
        root.addView(replayBtn, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = 12
        })
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root)
        setContentView(root)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    if (shell.swallowTouch(event.x, event.y)) return super.dispatchTouchEvent(event)
    // taps on the replay button belong to the button, not to the game board
    if (::replayBtn.isInitialized) {
        val b = replayBtn
        if (event.x >= b.left && event.x <= b.right &&
            event.y >= b.top && event.y <= b.bottom) {
            return super.dispatchTouchEvent(event)
        }
    }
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
        glSurfaceView.onPause()
        super.onPause()
    }
}
