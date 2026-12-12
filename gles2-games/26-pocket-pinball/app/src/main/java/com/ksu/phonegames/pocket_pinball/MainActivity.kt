package com.ksu.phonegames.pocket_pinball

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    FLIP(R.raw.flip), CATCH(R.raw.catch_ball), BUMP(R.raw.bump), GOLD(R.raw.gold),
    DRAIN(R.raw.drain), CLEAR(R.raw.clear)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("pb",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        return GameRenderer(this,prefs,audio,saved)
    }
}
