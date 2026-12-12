package com.ksu.phonegames.core

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread

class GameAudio<T>(
    context: Context,
    private val prefs: SharedPreferences,
    cues: Array<T>,
    musicResource: Int,
    resource: (T) -> Int
) {
    // The S III may spend over 200 ms waking its audio device. Never do
    // that work on the render thread or while holding the simulation lock.
    private val thread = HandlerThread("GameAudio").apply { start() }
    private val output = Handler(thread.looper)
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val sounds = cues.associateWith { pool.load(context, resource(it), 1) }
    private val manager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Volatile private var released=false
    @Volatile private var focused=false
    private var requested=false
    private val listener=AudioManager.OnAudioFocusChangeListener { change ->
        if(!released && requested) {
            focused=change==AudioManager.AUDIOFOCUS_GAIN
            update()
        }
    }
    private val voices=IntArray(6)
    private var nextVoice=0
    private var loop = 0
    private var tune = 0
    @Volatile private var ready = false
    @Volatile var effects = prefs.getBoolean("effects", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("effects", value).apply()
            focus()
        }
    @Volatile var music = prefs.getBoolean("music", false)
        set(value) {
            field = value
            prefs.edit().putBoolean("music", value).apply()
            focus()
        }
    @Volatile var active = false
        set(value) {
            field = value
            focus()
        }

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (id == tune && status == 0) {
                ready = true
                update()
            }
        }
        tune = pool.load(context, musicResource, 1)
    }

    // The audio-focus listener and lifecycle setters run on the UI thread.
    @Suppress("DEPRECATION")
    private fun focus() {
        val want=active && (music || effects) && !released
        if(want!=requested){
            requested=want
            if(want){
                focused=manager.requestAudioFocus(listener,AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }else{
                focused=false
                manager.abandonAudioFocus(listener)
            }
        }
        update()
    }
    private fun update() = output.post {
        if (!active || !focused || !effects) {
            for(i in voices.indices)if(voices[i]!=0){
                pool.stop(voices[i])
                voices[i]=0
            }
        }
        if (active && focused && music && ready) {
            if (loop == 0) loop = pool.play(tune, .36f, .36f, 2, -1, 1f)
        } else if (loop != 0) {
            pool.stop(loop)
            loop = 0
        }
    }

    fun play(cue: T) {
        output.post {
            if (effects && active && focused && !released) {
                voices[nextVoice]=pool.play(sounds.getValue(cue), .64f, .64f, 1, 0, 1f)
                nextVoice=(nextVoice+1)%voices.size
            }
        }
    }

    fun release() {
        if(released)return
        released=true
        active=false
        pool.setOnLoadCompleteListener(null)
        output.post {
            pool.release()
            thread.quit()
        }
    }
}
