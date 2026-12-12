package com.ksu.phonegames.tap_to_dodge

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("tap_dodge",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme) { it.id }
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    SHIFT(R.raw.jump), SCORE(R.raw.pass), CRASH(R.raw.crash), CLEAR(R.raw.win), TAP(R.raw.tick)
}
