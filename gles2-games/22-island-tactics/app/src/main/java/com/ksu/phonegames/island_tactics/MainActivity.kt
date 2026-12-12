package com.ksu.phonegames.island_tactics

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    PICK(R.raw.pick), STEP(R.raw.step), SHELL(R.raw.shell),
    MISS(R.raw.miss), WIN(R.raw.win)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("island_tactics",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        return GameRenderer(this,prefs,audio,saved)
    }
}
