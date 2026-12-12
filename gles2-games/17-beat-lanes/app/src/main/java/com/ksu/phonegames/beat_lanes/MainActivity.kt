package com.ksu.phonegames.beat_lanes

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import com.ksu.phonegames.core.UiShell

class MainActivity : Activity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var hud: TextView
    private lateinit var renderer: GameRenderer
    private lateinit var judge: TextView
    private lateinit var musicBtn: TextView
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
        judge = TextView(this).apply {
            setTextColor(0xFFFFF0A0.toInt())
            textSize = 34f
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            setPadding(24, 24, 24, 24)
            setShadowLayer(4f, 2f, 2f, 0xFF000000.toInt())
            visibility = android.view.View.GONE
        }
        musicBtn = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            gravity = Gravity.TOP or Gravity.END
            setPadding(12, 8, 12, 8)
            setBackgroundColor(0x66000000.toInt())
            text = "MUSIC: OFF"
        }
        renderer.pushMode = { s2 -> runOnUiThread { musicBtn.text = s2 } }
        renderer.pushJudge = { s2 -> runOnUiThread {
            if (s2 == null) judge.visibility = android.view.View.GONE
            else { judge.text = s2; judge.visibility = android.view.View.VISIBLE }
        } }
        shell.attach(renderer)
        renderer.drillActive = intent.getBooleanExtra("drill", false) ||
            intent.getStringExtra("drill") == "1"
        if (intent.getBooleanExtra("calib", false)) renderer.startCalib()
        intent.getIntExtra("force_track", 0).let {
            if (it > 0) renderer.debugTrack(it)
        }
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root, hud)
        val jp = FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        jp.topMargin = 180
        root.addView(judge, jp)
        val mp = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)
        mp.rightMargin = 8; mp.topMargin = 92
        root.addView(musicBtn, mp)
        setContentView(root)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (shell.isPaused) return super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val b = musicBtn
            if (event.x >= b.x && event.x <= b.x + b.width &&
                event.y >= b.y && event.y <= b.y + b.height) {
                renderer.toggleMusic()
                return true
            }
        }
        // every finger-down registers: second thumb must hit its lane too
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            val w = glSurfaceView.width.toFloat()
            if (w > 0) {
                val x = event.getX(event.actionIndex)
                val lane = (x / w * 4f).toInt().coerceIn(0, 3)
                // eventTime is uptime-based for real touches; some injected
                // sources report bogus stamps, so clamp to a sane range
                val raw = (SystemClock.uptimeMillis() - event.eventTime) / 1000f
                val delay = if (raw >= 0f && raw <= 0.5f) raw else 0f
                renderer.tapLane(lane, delay, x / w)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun onResume() {
        super.onResume()
        renderer.resetClock()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        // leave no music playing in the background: pause clock+track together
        if (renderer.isPlaying) renderer.togglePause()
        glSurfaceView.onPause()
        super.onPause()
    }
}
