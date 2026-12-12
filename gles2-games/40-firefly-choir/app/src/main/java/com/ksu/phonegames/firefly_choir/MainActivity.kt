package com.ksu.phonegames.firefly_choir

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("firefly_choir",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    POND(R.raw.pond), REED(R.raw.reed), STAR(R.raw.star), MOON(R.raw.moon), BLOOM(R.raw.bloom), RESET(R.raw.reset)
}
