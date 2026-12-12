package com.ksu.phonegames.river_crossing

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("river_crossing", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    HOP(R.raw.hop), RAFT(R.raw.raft), BUMP(R.raw.bump), WIN(R.raw.clear),
    SPLASH(R.raw.splash), REST(R.raw.bank)
}
