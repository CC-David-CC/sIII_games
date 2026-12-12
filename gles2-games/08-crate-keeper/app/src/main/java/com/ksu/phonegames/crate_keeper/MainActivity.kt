package com.ksu.phonegames.crate_keeper

import android.content.Context
import android.os.Bundle
import com.ksu.phonegames.core.*

class MainActivity:ArcadeActivity() {
    override fun createGame(saved:Bundle?):ArcadeView {
        val prefs=getSharedPreferences("crate_keeper",Context.MODE_PRIVATE)
        val audio=GameAudio(this,prefs,Cue.values(),R.raw.theme){it.id}
        return GameRenderer(this,prefs,audio,saved)
    }
}

internal enum class Cue(val id:Int) {
    STEP(R.raw.step), PUSH(R.raw.push), DOCK(R.raw.dock), UNDO(R.raw.undo), BLOCK(R.raw.block), WIN(R.raw.win)
}
