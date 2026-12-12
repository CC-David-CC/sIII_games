package com.ksu.phonegames.switchyard

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("switchyard", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    LEVER(R.raw.lever), LOCK(R.raw.lock), DEPART(R.raw.depart),
    BELL(R.raw.bell), CLEAR(R.raw.clear), HALT(R.raw.halt)
}
