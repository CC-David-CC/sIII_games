package com.ksu.phonegames.clockwork_workshop

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val id:Int) {
    CRAFT(R.raw.clank), DONE(R.raw.bell), PART(R.raw.wind), BLOCK(R.raw.nope),
    BONUS(R.raw.perfect), TAP(R.raw.button)
}

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("clockwork",Context.MODE_PRIVATE)
        return GameRenderer(this,prefs,GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id},saved)
    }
}
