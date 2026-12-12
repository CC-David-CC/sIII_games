package com.ksu.phonegames.flick_curling

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("flick_curling",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    PICK(R.raw.pick), SLIDE(R.raw.slide), STONE(R.raw.stone), WIN(R.raw.win), MISS(R.raw.miss)
}
