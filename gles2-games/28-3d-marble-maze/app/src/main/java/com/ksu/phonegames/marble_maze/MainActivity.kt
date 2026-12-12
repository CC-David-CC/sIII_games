package com.ksu.phonegames.marble_maze

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
        renderer.showMenu()
        renderer.pushHud = shell.hudUpdates(hud)
        intent.extras?.let { ex ->
            renderer.seed = ex.getInt("seed", 1)
            renderer.drill = ex.getBoolean("drill", false)
            renderer.drillMode = ex.getString("drillMode", "physics") ?: "physics"
            renderer.routeMode = ex.getString("routeMode", "safe") ?: "safe"
            renderer.forceLevel = ex.getInt("level", 0)
            if (ex.containsKey("tiltx")) renderer.tiltOverride = floatArrayOf(ex.getFloat("tiltx", 0f), ex.getFloat("tilty", 0f))
        }
    }

    @Deprecated("override in later APIs")
    override fun onBackPressed() {
        if (!shell.onBackPressed()) finish()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) renderer.touch(e.x, e.y)
        return true
    }

    private lateinit var sm: SensorManager
    private var accel: Sensor? = null
    private val listener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        override fun onSensorChanged(e: SensorEvent) {
            renderer.sensor(e.values[0], e.values[1])
        }
    }

    override fun onPause() {
        if (renderer.isPlaying) renderer.togglePause()
        super.onPause(); gl.onPause()
        sm.unregisterListener(listener)
    }

    override fun onResume() {
        super.onResume(); gl.onResume()
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
    }
}
