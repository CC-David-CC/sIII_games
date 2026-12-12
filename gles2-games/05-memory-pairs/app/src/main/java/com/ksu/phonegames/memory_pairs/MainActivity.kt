package com.ksu.phonegames.memory_pairs

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("memory_pairs",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    FLIP(R.raw.flip), PAIR(R.raw.pair), MISS(R.raw.miss), DIVE(R.raw.dive), SURFACE(R.raw.surface)
}
