package com.ksu.phonegames.mini_golf_3d

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("mini_golf_3d",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    PICK(R.raw.pick), PUTT(R.raw.putt), RAIL(R.raw.rail), CUP(R.raw.cup), WIN(R.raw.win), MISS(R.raw.miss)
}
