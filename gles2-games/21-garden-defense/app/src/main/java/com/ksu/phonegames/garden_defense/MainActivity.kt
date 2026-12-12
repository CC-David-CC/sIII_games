package com.ksu.phonegames.garden_defense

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
        renderer = GameRenderer { text -> runOnUiThread { hud.text = text } }
        if (intent.hasExtra("auto")) renderer.autoMode = true
        if (intent.hasExtra("plan")) {
            // "w1:x,y,fast;w2:x,y,long;..." scripted build-phase placements
            renderer.plan = (intent.getStringExtra("plan") ?: "").split(";").mapNotNull { p ->
                val f = p.split(":")
                if (f.size == 3) {
                    val c = f[2].split(",")
                    if (c.size == 2) GameRenderer.PlanStep(((f[0].removePrefix("w").toIntOrNull() ?: 1) - 1).coerceAtLeast(0),
                        c[0].toFloat(), c[1].toFloat(), f[1] == "fast") else null
                } else null
            }
        }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(-1, -2).apply { gravity = Gravity.BOTTOM }
        }
        fun btn(label: String, fn: () -> Unit) = Button(this).apply {
            text = label
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnClickListener { fn() }
        }
        bar.addView(btn("FAST 10w") { renderer.selectFast() })
        bar.addView(btn("LONG 15w") { renderer.selectLong() })
        bar.addView(btn("WAVE!", { renderer.startWaveNow() }))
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

    private lateinit var bar: LinearLayout
    private var usingToolbar = false
    private var startingGame = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (shell.isPaused) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            startingGame = !renderer.isPlaying
            usingToolbar = event.y >= bar.top
        }
        if (startingGame) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) renderer.startGame()
            return true
        }
        if (usingToolbar) return super.dispatchTouchEvent(event)
        val w = glSurfaceView.width.toFloat()
        val h = glSurfaceView.height.toFloat()
        if (w > 0 && h > 0) {
            val hh = h / w
            val gx = event.x / w * 2f - 1f
            val gy = (1f - event.y / h * 2f) * hh
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> renderer.holdAt(gx, gy)
                MotionEvent.ACTION_MOVE -> renderer.holdAt(gx, gy)
                MotionEvent.ACTION_CANCEL -> renderer.cancelHold()
                MotionEvent.ACTION_UP -> renderer.release()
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
