package com.ksu.phonegames.brick_breaker

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("brick_breaker",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    SMASH(R.raw.smash), BLAST(R.raw.blast), RETURN_HIT(R.raw.return_hit), SERVE(R.raw.serve), FALL(R.raw.fall), CLEAR(R.raw.clear)
}
