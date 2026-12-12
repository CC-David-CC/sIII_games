package com.ksu.phonegames.kart_time

import android.content.Context
import android.content.SharedPreferences
import com.ksu.phonegames.core.GameAudio

internal enum class Cue(val resource: Int) {
    TICK(R.raw.tick), GO(R.raw.go), CONTACT(R.raw.contact), GATE(R.raw.gate),
    LAP(R.raw.lap), FINISH(R.raw.finish), SELECT(R.raw.select)
}

internal typealias Soundtrack = GameAudio<Cue>

internal fun soundtrack(context: Context, prefs: SharedPreferences) =
    GameAudio(context, prefs, Cue.values(), R.raw.paddock) { it.resource }
