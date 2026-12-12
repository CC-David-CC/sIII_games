package com.ksu.phonegames.garden_defense

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("garden_defense",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    PICK(R.raw.pick), SPRAY(R.raw.spray), RAIN(R.raw.rain), BUY(R.raw.buy), WIN(R.raw.win), MISS(R.raw.miss)
}
