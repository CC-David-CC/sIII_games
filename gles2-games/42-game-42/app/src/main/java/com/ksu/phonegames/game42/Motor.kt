package com.ksu.phonegames.game42

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process

/** Android 7.1 audio focus. Keep all PCM generation and blocking writes off
 * the game, GL and UI threads. Only the worker owns the hardware track. */
@Suppress("DEPRECATION")
internal class Motor(context:Context) : AudioManager.OnAudioFocusChangeListener {
    private val manager=context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val voice=MotorVoice()
    private val monitor=Object()
    @Volatile private var running=false
    @Volatile private var released=false
    private var requested=false
    private var focus=false
    private val worker=Thread(::mix,"Quay audio").apply{start()}

    fun update(car:Car){voice.update(car)}

    private fun signal(){
        synchronized(monitor){
            running=requested && focus && !released
            monitor.notifyAll()
        }
    }
    // UI thread. Do not take audio focus again during an interruption.
    fun active(on:Boolean){
        if(on==requested || released)return
        requested=on
        if(on){
            focus=manager.requestAudioFocus(this,AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }else{
            manager.abandonAudioFocus(this)
            focus=false
        }
        signal()
    }
    override fun onAudioFocusChange(change:Int){
        if(released || !requested)return
        // Also mute for duck requests, including navigation prompts.
        focus=change==AudioManager.AUDIOFOCUS_GAIN
        signal()
    }
    fun release(){
        active(false)
        released=true
        signal()
    }

    private fun mix(){
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val minimum=AudioTrack.getMinBufferSize(MotorVoice.RATE,AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT)
        if(minimum<=0)return
        val pcm=ShortArray(256)
        val track=try {
            AudioTrack(AudioManager.STREAM_MUSIC,MotorVoice.RATE,AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,maxOf(minimum,2048),AudioTrack.MODE_STREAM)
        } catch(e:IllegalArgumentException){return}
        try {
            if(track.state!=AudioTrack.STATE_INITIALIZED)return
            while(!released){
                synchronized(monitor){
                    while(!running && !released)monitor.wait()
                }
                if(released)break
                track.play()
                while(running){
                    voice.render(pcm)
                    var cursor=0
                    while(cursor<pcm.size && running){
                        val n=track.write(pcm,cursor,pcm.size-cursor)
                        if(n<=0)return
                        cursor+=n
                    }
                }
                track.pause()
                track.flush()
            }
        }catch(_:IllegalStateException){
            // Lost output device. The game remains fully playable muted.
        }finally{
            track.release()
        }
    }
}
