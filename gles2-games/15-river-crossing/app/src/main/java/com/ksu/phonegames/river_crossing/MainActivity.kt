package com.ksu.phonegames.river_crossing

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import com.ksu.phonegames.core.UiShell
import kotlin.math.abs
import kotlin.math.sign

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
        shell.attach(renderer)
        // drill hooks after attach so the shell menu cannot overwrite them
        // crossing first: debugCrossing resets the run, the drill then places on it
        intent.getIntExtra("force_crossing", 0).let {
            if (it > 0) renderer.debugCrossing(it)
        }
        if (intent.getStringExtra("drill") == "ride") {
            renderer.startDrillRide(intent.getIntExtra("drillrow", 6))
        }
        intent.getStringExtra("probes")?.let { spec ->
            spec.split(";").forEach { pair ->
                val rc = pair.split(",")
                if (rc.size == 2) renderer.debugProbe(rc[0].toInt(), rc[1].toInt())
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
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (abs(dx) < 40f && abs(dy) < 40f) {
                    renderer.tapUp()
                } else if (abs(dx) > abs(dy)) {
                    renderer.swipe(sign(dx).toInt(), 0)
                } else {
                    renderer.swipe(0, sign(-dy).toInt())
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
