package com.ksu.phonegames.parking_picnic

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved: Bundle?): ArcadeView {
        val prefs = getSharedPreferences("parking_picnic", MODE_PRIVATE)
        val audio = GameAudio(this, prefs, Cue.values(), R.raw.theme) { it.id }
        return GameRenderer(this, prefs, audio, saved)
    }
}

internal enum class Cue(val id:Int){
    ROLL(R.raw.roll), BEEP(R.raw.beep), TIP(R.raw.tip),
    CHEER(R.raw.cheer), UNDO(R.raw.undo), STOP(R.raw.stop)
}
