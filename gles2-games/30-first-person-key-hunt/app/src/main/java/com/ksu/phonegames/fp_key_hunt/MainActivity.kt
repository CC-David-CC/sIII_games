package com.ksu.phonegames.fp_key_hunt

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.*
import com.ksu.phonegames.core.GameAudio

internal enum class Cue(val resource:Int){
    STEP(R.raw.step),LOCK(R.raw.lock),KEY(R.raw.key),
    CRYSTAL(R.raw.crystal),ESCAPE(R.raw.escape)
}

class MainActivity:Activity(){
    private lateinit var surface:GLSurfaceView
    private lateinit var hud:Explorer
    private lateinit var sound:GameAudio<Cue>
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        val prefs=getSharedPreferences("fp_key_hunt",MODE_PRIVATE)
        sound=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        val scene=GameRenderer()
        surface=GLSurfaceView(this).apply{
            setEGLContextClientVersion(2)
            setRenderer(scene)
            renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
            holder.setFixedSize(540,960)
        }
        hud=Explorer(this,prefs,sound,scene,surface,savedInstanceState)
        setContentView(surface)
        addContentView(hud,WindowManager.LayoutParams(-1,-1))
    }
    override fun onWindowFocusChanged(focus:Boolean){
        super.onWindowFocusChanged(focus)
        if(focus)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        else if(::hud.isInitialized)hud.suspendGame()
    }
    override fun onResume(){
        super.onResume()
        surface.onResume()
        sound.active=true
    }
    override fun onPause(){
        hud.suspendGame()
        sound.active=false
        surface.onPause()
        super.onPause()
    }
    override fun onSaveInstanceState(out:Bundle){
        hud.save(out)
        super.onSaveInstanceState(out)
    }
    override fun onDestroy(){sound.release();super.onDestroy()}
    override fun onBackPressed(){if(!hud.back())super.onBackPressed()}
}
