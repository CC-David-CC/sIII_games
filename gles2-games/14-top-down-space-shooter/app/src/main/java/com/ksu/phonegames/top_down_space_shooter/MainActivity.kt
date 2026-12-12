package com.ksu.phonegames.top_down_space_shooter

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("top_down_space_shooter",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    ZAP(R.raw.zap), BURST(R.raw.burst), HIT(R.raw.hit), WARN(R.raw.warn), WIN(R.raw.win), CHIME(R.raw.chime)
}
