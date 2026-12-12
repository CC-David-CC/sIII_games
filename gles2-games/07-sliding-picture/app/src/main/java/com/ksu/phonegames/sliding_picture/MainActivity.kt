package com.ksu.phonegames.sliding_picture

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("sliding_picture",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    TILE(R.raw.tile), DENY(R.raw.deny), REVEAL(R.raw.reveal), HINT(R.raw.hint), SOLVE(R.raw.solve)
}
