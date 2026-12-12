package com.ksu.phonegames.moon_bounce

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity : ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView{
        val prefs=getSharedPreferences("moon_bounce",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int){
    PICK(R.raw.pick), STAR(R.raw.star), WIN(R.raw.win),
    MISS(R.raw.miss), PAL(R.raw.pal), BOUNCE(R.raw.bounce)
}
