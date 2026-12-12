package com.ksu.phonegames.hide_and_peep

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView{
        val prefs=getSharedPreferences("meadow_v1",Context.MODE_PRIVATE)
        val sound=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,sound,saved)
    }
}

internal enum class Cue(val id:Int){
    COW(R.raw.cow), DOG(R.raw.dog), SHEEP(R.raw.sheep), CHICK(R.raw.chick),
    DUCK(R.raw.duck), FROG(R.raw.frog), CRICKET(R.raw.cricket), BIRD(R.raw.bird),
    OWL(R.raw.owl), CAT(R.raw.cat), FOX(R.raw.fox), MOUSE(R.raw.mouse),
    LEAF(R.raw.leaf), CHORD(R.raw.chord)
}
