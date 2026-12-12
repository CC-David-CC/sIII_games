package com.ksu.phonegames.shape_harbor

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView{
        val prefs=getSharedPreferences("harbor_v1",Context.MODE_PRIVATE)
        val sound=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,sound,saved)
    }
}

internal enum class Cue(val id:Int){
    PICK(R.raw.pop), SOFT(R.raw.water), FIT(R.raw.bell), WIN(R.raw.cheer), SAIL(R.raw.whistle)
}
