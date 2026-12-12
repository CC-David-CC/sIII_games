package com.ksu.phonegames.beat_lanes

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("beat_lanes",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    KICK(R.raw.kick), BELL(R.raw.bell), HAT(R.raw.hat), LEAD(R.raw.lead), SLIP(R.raw.slip), CLEAR(R.raw.clear)
}
