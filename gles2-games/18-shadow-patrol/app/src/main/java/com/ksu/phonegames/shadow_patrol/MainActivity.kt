package com.ksu.phonegames.shadow_patrol

import android.os.Bundle
import com.ksu.phonegames.core.*

internal enum class Cue(val resource:Int){
    FOOT(R.raw.foot), WAIT(R.raw.wait), SEAL(R.raw.seal),
    DANGER(R.raw.danger), ESCAPE(R.raw.escape)
}

class MainActivity:ArcadeActivity(){
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("shadow_patrol",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.resource}
        return GameRenderer(this,prefs,audio,saved)
    }
}
