package com.ksu.phonegames.the_lantern_map

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("atlas", MODE_PRIVATE)
        val sound = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, sound, saved)
    }
}

internal enum class Cue(val id: Int) {
    LOW(R.raw.low), MID(R.raw.mid), HIGH(R.raw.high), PAGE(R.raw.page),
    SPARK(R.raw.spark), STAMP(R.raw.stamp), SOFT(R.raw.soft)
}
