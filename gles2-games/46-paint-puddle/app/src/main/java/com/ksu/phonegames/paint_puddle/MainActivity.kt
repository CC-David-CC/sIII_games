package com.ksu.phonegames.paint_puddle

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("paint_puddle",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    TAP(R.raw.tap),
    DRAW(R.raw.draw),
    WIPE(R.raw.wipe),
    DROP(R.raw.drop),
    STAMP(R.raw.stamp),
    TADA(R.raw.tada)
}
