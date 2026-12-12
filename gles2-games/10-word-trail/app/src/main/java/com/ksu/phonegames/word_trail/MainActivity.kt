package com.ksu.phonegames.word_trail

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("word_trail",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    LEAF(R.raw.leaf), GOOD(R.raw.good), ERROR(R.raw.error), FINISH(R.raw.finish), HINT(R.raw.hint)
}
