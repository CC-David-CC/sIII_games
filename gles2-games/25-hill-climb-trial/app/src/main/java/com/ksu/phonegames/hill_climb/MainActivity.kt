package com.ksu.phonegames.hill_climb

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("hc",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    PICK(R.raw.pick), START(R.raw.start), LAND(R.raw.land), COAST(R.raw.coast), WIN(R.raw.win), MISS(R.raw.miss)
}
