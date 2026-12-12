package com.ksu.phonegames.tinker_treehouse

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    PLACE(R.raw.place), ROLL(R.raw.roll), BOING(R.raw.boing), FORK(R.raw.fork),
    LIGHT(R.raw.light), WIN(R.raw.win), STOP(R.raw.stop)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("tinker_treehouse",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        return GameRenderer(this,prefs,audio,saved)
    }
}
