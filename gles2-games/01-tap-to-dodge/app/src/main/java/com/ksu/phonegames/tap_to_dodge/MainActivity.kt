package com.ksu.phonegames.tap_to_dodge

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
            setPadding(24, 48, 24, 24)
            textSize = 20f
            gravity = Gravity.CENTER_HORIZONTAL
            text = "Score: 0"
        }

        renderer = GameRenderer { score, gameOver, level ->
            runOnUiThread {
                hud.text = if (gameOver) {
                    "GAME OVER  ·  Score: $score\nTAP TO RETRY"
                } else {
                    "Level $level/3  Score: $score"
                }
            }
        }

        val prefs = getSharedPreferences("tap_dodge", MODE_PRIVATE)
        renderer.best = prefs.getInt("best", 0)
        renderer.onSaveBest = { b -> prefs.edit().putInt("best", b).apply() }
        shell.attach(renderer)
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root)
        setContentView(root)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    // One ACTION_DOWN = one lane switch (or restart when game over),
    // even if the finger stays down.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    if (shell.swallowTouch(event.x, event.y)) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            renderer.touchDown()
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
