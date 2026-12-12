package com.ksu.phonegames.hill_climb

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.ksu.phonegames.core.UiShell

class MainActivity : Activity() {
    private lateinit var gl: GLSurfaceView
    private lateinit var hud: TextView
    private val renderer = GameRenderer()
    private val shell = UiShell(this)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        gl = GLSurfaceView(this)
        gl.setEGLContextClientVersion(2)
        gl.setRenderer(renderer)
        gl.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        hud = TextView(this)
        hud.setTextColor(0xFFFFFFFF.toInt())
        hud.textSize = 18f
        hud.setPadding(16, 12, 16, 0)
        val root = FrameLayout(this)
        shell.attach(renderer)
        root.addView(gl, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root, hud)
        setContentView(root)
        renderer.pushHud = shell.hudUpdates(hud)
        renderer.ctx = this
        renderer.showMenu()
        intent.extras?.let { ex ->
            renderer.level = ex.getInt("level", 1)
            renderer.forceLevel = ex.getInt("level", 1)
            renderer.autoMode = ex.getString("auto")
            renderer.drill = ex.getBoolean("drill", false)
            renderer.seed = ex.getInt("seed", 1)
        }
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> renderer.touch(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.touch(false)
        }
        return true
    }

    override fun onPause() {
        if (renderer.isPlaying) renderer.togglePause()
        super.onPause()
        gl.onPause()
    }
    override fun onResume() { super.onResume(); gl.onResume() }
}
