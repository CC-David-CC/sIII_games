package com.ksu.phonegames.pocket_pinball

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
        hud.textSize = 14f
        hud.setPadding(36, 28, 180, 0)
        val root = FrameLayout(this)
        shell.attach(renderer)
        root.addView(gl, FrameLayout.LayoutParams(-1, -1))
        root.addView(hud, FrameLayout.LayoutParams(-1, -2))
        shell.addTo(root, hud)
        setContentView(root)
        renderer.ctx = this
        renderer.showMenu()
        renderer.pushHud = shell.hudUpdates(hud)
        intent.extras?.let { ex ->
            renderer.forceLevel = ex.getInt("level", ex.getInt("forceLevel", 0))
            renderer.drill = ex.getBoolean("drill", false)
            renderer.drillMode = ex.getString("drillMode", "flippers") ?: "flippers"
            renderer.launchPower = ex.getFloat("power", 1.0f)
        }
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                renderer.pointer(e.getPointerId(i), e.getX(i) < resources.displayMetrics.widthPixels / 2f, true)
            }
            MotionEvent.ACTION_CANCEL -> renderer.clearInput()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                renderer.pointer(e.getPointerId(i), e.getX(i) < resources.displayMetrics.widthPixels / 2f, false)
            }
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
