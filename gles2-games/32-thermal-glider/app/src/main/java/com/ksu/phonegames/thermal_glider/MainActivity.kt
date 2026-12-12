package com.ksu.phonegames.thermal_glider

import android.app.Activity
import com.ksu.phonegames.core.GameAudio
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager

internal enum class Cue(val resource: Int) {
    LAUNCH(R.raw.launch), LIFT(R.raw.lift), FINISH(R.raw.chime),
    GATE(R.raw.hoop), DOWN(R.raw.down), TAP(R.raw.tap)
}

class MainActivity : Activity() {
    private lateinit var gl: GLSurfaceView
    private lateinit var game: GameRenderer
    private lateinit var sound: GameAudio<Cue>
    private lateinit var hud: Cockpit

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        val prefs = getSharedPreferences("flights", MODE_PRIVATE)
        sound = GameAudio(this,prefs,Cue.values(),R.raw.breeze) { it.resource }
        game = GameRenderer({ index, score ->
            prefs.edit().putInt("best$index", maxOf(score,prefs.getInt("best$index",0)))
                .putInt("open",maxOf(prefs.getInt("open",0),minOf(index+1,Route.ALL.lastIndex))).apply()
        }, sound::play)
        game.select(prefs.getInt("selected",0).coerceIn(0,Route.ALL.lastIndex))
        (state?.getSerializable("flight") as? Flight)?.let { game.restore(it) }
        gl = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(game)
        }
        hud = Cockpit(this, game, sound, prefs)
        setContentView(gl)
        addContentView(hud, WindowManager.LayoutParams(-1, -1))
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else hud.suspendFlight()
    }

    override fun onResume() {
        super.onResume()
        gl.onResume()
        sound.active = true
    }

    override fun onPause() {
        hud.suspendFlight()
        sound.active = false
        gl.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        synchronized(game) {
            if (game.screen != Screen.HANGAR) outState.putSerializable("flight", game.flight)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (!hud.back()) super.onBackPressed()
    }
}
