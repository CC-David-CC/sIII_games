package com.ksu.phonegames.sudoku

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val res: Int) {
    PAPER(R.raw.paper), INK(R.raw.ink), BELL(R.raw.bell), FINISH(R.raw.finish)
}

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("sudoku_v1", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.finish) { it.res }
        return Desk(this, prefs, audio)
    }
}
