package com.ksu.phonegames.brick_breaker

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
        val forceWallExtra = intent.getIntExtra("force_wall", 0)
        val lastBrickSpec = intent.getStringExtra("last_brick")
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        shell.attach(renderer)
        // drill hooks run after attach so the shell's start menu cannot
        // overwrite the forced state; serving skips the menu for drills
        if (forceWallExtra > 0) {
            renderer.drillMode = true
            renderer.forceWall(forceWallExtra)
            var brickCol = -1
            lastBrickSpec?.let { spec ->
                val parts = spec.split(",")
                if (parts.size == 2) {
                    val r = parts[0].trim().toInt()
                    brickCol = parts[1].trim().toInt()
                    renderer.forceLastBrick(r, brickCol)
                }
            }
            if (lastBrickSpec != null && brickCol >= 0) {
                renderer.debugServeUnder(brickCol)
                android.util.Log.i("BrickBreaker", "debug: serving under col $brickCol on wall $forceWallExtra")
            } else {
                renderer.debugSkipMenu()
            }
        }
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
        val w = glSurfaceView.width.toFloat()
        val h = glSurfaceView.height.toFloat()
        if (w <= 0 || h <= 0) return super.dispatchTouchEvent(event)
        val hh = h / w
        val gx = event.x / w * 2f - 1f
        val gy = (1f - event.y / h * 2f) * hh
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                renderer.drag(gx)
            }
            MotionEvent.ACTION_MOVE -> renderer.drag(gx)
            MotionEvent.ACTION_UP -> {
                if (Math.abs(event.x - downX) < 40f) renderer.serve()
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
