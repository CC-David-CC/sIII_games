package com.ksu.phonegames.orchard_snake

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("orchard_snake",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    EAT(R.raw.eat), TURN(R.raw.turn), NOPE(R.raw.nope), WIN(R.raw.win), BUMP(R.raw.bump), BEGIN(R.raw.begin)
}
