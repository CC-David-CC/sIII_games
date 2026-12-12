package com.ksu.phonegames.button_buggy

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("atelier",MODE_PRIVATE)
        return GameRenderer(this,prefs,GameAudio(this,prefs,Cue.values(),R.raw.theme){it.sample},saved)
    }
}

internal enum class Cue(val sample:Int){
    SNAP(R.raw.snap),START(R.raw.start),HOP(R.raw.hop),GOLD(R.raw.gold),
    PIT(R.raw.pit),HOME(R.raw.home),PASS(R.raw.pass)
}
