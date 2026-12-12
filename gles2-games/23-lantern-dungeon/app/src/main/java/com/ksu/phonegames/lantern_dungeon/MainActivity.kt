package com.ksu.phonegames.lantern_dungeon

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("lantern_dungeon",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    FOOT(R.raw.foot), GLOW(R.raw.glow), BUMP(R.raw.bump), STING(R.raw.sting), GATE(R.raw.gate)
}
