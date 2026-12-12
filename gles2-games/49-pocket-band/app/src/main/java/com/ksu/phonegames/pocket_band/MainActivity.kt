package com.ksu.phonegames.pocket_band

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("studio",MODE_PRIVATE)
        return GameRenderer(this,prefs,GameAudio(this,prefs,Cue.values(),R.raw.theme){it.sample},saved)
    }
}

internal enum class Cue(val sample:Int){
    N0(R.raw.note0),
    N1(R.raw.note1),
    N2(R.raw.note2),
    N3(R.raw.note3),
    N4(R.raw.note4),
    N5(R.raw.note5),
    N6(R.raw.note6),
    N7(R.raw.note7),
    N8(R.raw.note8),
    N9(R.raw.note9),
    N10(R.raw.note10),
    N11(R.raw.note11),
    N12(R.raw.note12),
    N13(R.raw.note13),
    N14(R.raw.note14),
    N15(R.raw.note15),
    N16(R.raw.note16),
    N17(R.raw.note17),
    CHIME(R.raw.chime), BLOOM(R.raw.bloom)
}
