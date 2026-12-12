package com.ksu.phonegames.marble_maze

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.*
import com.ksu.phonegames.core.*

class MainActivity:Activity() {
    private lateinit var gl:GLSurfaceView
    private lateinit var hud:MazeHud
    override fun onCreate(saved:Bundle?){
        super.onCreate(saved)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        val prefs=getSharedPreferences("marble_maze",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        val city=GameRenderer()
        gl=GLSurfaceView(this).apply{
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8,8,8,0,16,0)
            setRenderer(city)
            renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        hud=MazeHud(this,prefs,audio,saved,city,gl)
        setContentView(gl)
        addContentView(hud,WindowManager.LayoutParams(-1,-1))
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        else if(::hud.isInitialized)hud.suspendGame()
    }
    override fun onPause(){hud.stopSensors();hud.suspendGame();hud.sound.active=false;gl.onPause();super.onPause()}
    override fun onResume(){super.onResume();gl.onResume();hud.startSensors();hud.sound.active=true}
    override fun onDestroy(){hud.sound.release();super.onDestroy()}
    override fun onSaveInstanceState(out:Bundle){hud.save(out);super.onSaveInstanceState(out)}
    override fun onBackPressed(){if(!hud.back())super.onBackPressed()}
}

internal enum class Cue(val id:Int){
    KNOCK(R.raw.knock), HOLE(R.raw.hole), CHIME(R.raw.chime), NEUTRAL(R.raw.neutral), ROLL(R.raw.roll)
}
