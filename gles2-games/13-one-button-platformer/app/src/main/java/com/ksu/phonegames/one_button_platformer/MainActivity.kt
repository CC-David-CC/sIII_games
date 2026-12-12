package com.ksu.phonegames.one_button_platformer

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    HOP(R.raw.hop), SPRING(R.raw.spring), STEP(R.raw.step),
    SUN(R.raw.sun), FALL(R.raw.fall), FLAG(R.raw.flag)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("one_button_platformer",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        return GameRenderer(this,prefs,audio,saved)
    }
}
