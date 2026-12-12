package com.ksu.phonegames.gem_swap

import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("gem_swap",MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    PICK(R.raw.pick), SLIDE(R.raw.slide), BACK(R.raw.back), SHINE(R.raw.shine),
    CHAIN(R.raw.chain), WIN(R.raw.win), MISS(R.raw.miss)
}
