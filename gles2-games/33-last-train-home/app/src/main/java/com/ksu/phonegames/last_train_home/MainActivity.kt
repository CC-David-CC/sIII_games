package com.ksu.phonegames.last_train_home

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("last_train_home", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    PAPER(R.raw.paper), KEY(R.raw.key), LINK(R.raw.link),
    DOUBT(R.raw.doubt), DONE(R.raw.done), TRAIN(R.raw.train)
}
