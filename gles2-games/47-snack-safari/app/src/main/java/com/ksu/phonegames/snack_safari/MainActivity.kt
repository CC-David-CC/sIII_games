package com.ksu.phonegames.snack_safari

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("snack_safari",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    ONE(R.raw.one),
    TWO(R.raw.two),
    THREE(R.raw.three),
    FOUR(R.raw.four),
    FIVE(R.raw.five),
    SIX(R.raw.six),
    BACK(R.raw.back),
    HINT(R.raw.hint),
    FEAST(R.raw.feast)
}
