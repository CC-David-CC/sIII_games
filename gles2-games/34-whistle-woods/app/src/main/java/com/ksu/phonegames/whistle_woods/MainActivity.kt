package com.ksu.phonegames.whistle_woods

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("whistle_woods", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    MOVE(R.raw.move), WHISTLE(R.raw.whistle), HELLO(R.raw.hello),
    FINISH(R.raw.finish), TIP(R.raw.tip), KNOCK(R.raw.knock)
}
