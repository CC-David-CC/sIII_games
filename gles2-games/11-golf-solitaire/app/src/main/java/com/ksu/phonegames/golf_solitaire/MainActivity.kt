package com.ksu.phonegames.golf_solitaire

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("golf_solitaire", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    PLAY(R.raw.place), DRAW(R.raw.draw), ERROR(R.raw.blocked),
    WIN(R.raw.clear), STUCK(R.raw.stuck), UNDO(R.raw.undo)
}
