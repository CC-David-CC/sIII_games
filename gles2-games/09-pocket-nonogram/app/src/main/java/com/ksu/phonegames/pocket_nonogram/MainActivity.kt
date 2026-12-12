package com.ksu.phonegames.pocket_nonogram

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("pocket_nonogram",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    STITCH(R.raw.stitch), CROSS(R.raw.cross), ERASE(R.raw.erase), HINT(R.raw.hint), DONE(R.raw.done)
}
