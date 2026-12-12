package com.ksu.phonegames.gles2test

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var infoText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Activity created")

        val root = FrameLayout(this)

        infoText = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(24, 48, 24, 24)
            textSize = 13f
        }

        glSurfaceView = GLSurfaceView(this).apply {
            // Require an OpenGL ES 2.0 context — fails loudly if unavailable
            setEGLContextClientVersion(2)
            setRenderer(TriangleRenderer { info ->
                runOnUiThread { infoText.text = info }
            })
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        root.addView(glSurfaceView, FrameLayout.LayoutParams(-1, -1))
        root.addView(infoText, FrameLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        glSurfaceView.onPause()
        super.onPause()
    }

    companion object {
        const val TAG = "GLES2Test"
    }
}
