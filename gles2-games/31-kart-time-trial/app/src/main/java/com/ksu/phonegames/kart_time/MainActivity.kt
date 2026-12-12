package com.ksu.phonegames.kart_time

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var gl: GLSurfaceView
    private lateinit var game: GameRenderer
    private lateinit var sound: Soundtrack
    private lateinit var hud: RaceHud

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        val prefs = getSharedPreferences("kt", MODE_PRIVATE)
        sound = Soundtrack(this, prefs)
        game = GameRenderer({ course, best, _ ->
            prefs.edit().putFloat("tour2_best_$course", best.toFloat()).apply()
        }, sound::play)
        game.garage(prefs.getInt("tour2_course", 0).coerceIn(0, 2))
        (state?.getSerializable("race") as? KartRace)?.let { game.restore(it) }
        gl = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(game)
        }
        hud = RaceHud(this, game, sound, prefs)
        setContentView(gl)
        addContentView(hud, WindowManager.LayoutParams(-1, -1))
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else hud.suspendRace()
    }

    override fun onResume() {
        super.onResume()
        gl.onResume()
        sound.active = true
    }

    override fun onPause() {
        hud.suspendRace()
        sound.active = false
        gl.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        synchronized(game) {
            if (game.screen != Screen.GARAGE) outState.putSerializable("race", game.race)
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
