package com.ksu.phonegames.parade_pals

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    V00(R.raw.voice00),
    V01(R.raw.voice01),
    V02(R.raw.voice02),
    V03(R.raw.voice03),
    V10(R.raw.voice10),
    V11(R.raw.voice11),
    V12(R.raw.voice12),
    V13(R.raw.voice13),
    V20(R.raw.voice20),
    V21(R.raw.voice21),
    V22(R.raw.voice22),
    V23(R.raw.voice23),
    V30(R.raw.voice30),
    V31(R.raw.voice31),
    V32(R.raw.voice32),
    V33(R.raw.voice33),
    V40(R.raw.voice40),
    V41(R.raw.voice41),
    V42(R.raw.voice42),
    V43(R.raw.voice43),
    CHEER(R.raw.cheer), TRY(R.raw.try_again), WOOD(R.raw.wood)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView{
        val prefs=getSharedPreferences("parade_pals",MODE_PRIVATE)
        // ParadeTrack owns the song clock. SoundPool is for the short replies.
        val sound=GameAudio(this,prefs,Cue.values(),R.raw.wood){it.resource}
        return GameRenderer(this,prefs,sound,saved)
    }
}
