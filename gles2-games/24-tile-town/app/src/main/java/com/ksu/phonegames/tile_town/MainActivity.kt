package com.ksu.phonegames.tile_town

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("tile_town", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    BUILD(R.raw.build),UNDO(R.raw.undo), COIN(R.raw.coin), END(R.raw.end),
    ERROR(R.raw.error), WIN(R.raw.win)
}
