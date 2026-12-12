package com.ksu.phonegames.paddle_duel

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("paddle_duel",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme) { it.id }
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    WALL(R.raw.net), HOME(R.raw.pong), AWAY(R.raw.ping),
    POINT(R.raw.goal), MISS(R.raw.miss), SERVE(R.raw.serve)
}
