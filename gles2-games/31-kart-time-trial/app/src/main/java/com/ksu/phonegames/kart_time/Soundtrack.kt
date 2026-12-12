package com.ksu.phonegames.kart_time

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread

internal enum class Cue(val resource: Int) {
    TICK(R.raw.tick), GO(R.raw.go), CONTACT(R.raw.contact), GATE(R.raw.gate),
    LAP(R.raw.lap), FINISH(R.raw.finish), SELECT(R.raw.select)
}

internal class Soundtrack(context: Context, private val prefs: SharedPreferences) {
    // The S III may spend over 200 ms waking its audio device. Never do
    // that work on the render thread or while holding the simulation lock.
    private val thread = HandlerThread("KartAudio").apply { start() }
    private val output = Handler(thread.looper)
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val sounds = Cue.values().associateWith { pool.load(context, it.resource, 1) }
    private var loop = 0
    private var tune = 0
    @Volatile private var ready = false
    @Volatile var effects = prefs.getBoolean("effects", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("effects", value).apply()
        }
    @Volatile var music = prefs.getBoolean("music", false)
        set(value) {
            field = value
            prefs.edit().putBoolean("music", value).apply()
            update()
        }
    @Volatile var active = false
        set(value) {
            field = value
            update()
        }

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (id == tune && status == 0) {
                ready = true
                update()
            }
        }
        tune = pool.load(context, R.raw.paddock, 1)
    }

    private fun update() = output.post {
        if (active && music && ready) {
            if (loop == 0) loop = pool.play(tune, .36f, .36f, 2, -1, 1f)
        } else if (loop != 0) {
            pool.stop(loop)
            loop = 0
        }
    }

    fun play(cue: Cue) {
        output.post {
            if (effects && active) pool.play(sounds.getValue(cue), .64f, .64f, 1, 0, 1f)
        }
    }

    fun release() {
        pool.setOnLoadCompleteListener(null)
        output.post {
            pool.release()
            thread.quit()
        }
    }
}
