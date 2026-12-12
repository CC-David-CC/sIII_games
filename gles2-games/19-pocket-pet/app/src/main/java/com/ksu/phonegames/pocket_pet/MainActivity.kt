package com.ksu.phonegames.pocket_pet

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("willow",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    NIBBLE(R.raw.nibble), PURR(R.raw.purr), BOUNCE(R.raw.bounce), SLEEPY(R.raw.sleepy), RIBBON(R.raw.ribbon), OOPS(R.raw.oops)
}
