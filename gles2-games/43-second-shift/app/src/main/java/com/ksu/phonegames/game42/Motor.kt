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

    @Volatile private var foot=false
    @Volatile private var walking=false
    @Volatile private var siren=0f
    @Volatile private var pan=0f
    @Volatile private var channel=0
    private var phase=0
    private var previous=0
    private var chirp=0
    private val wave=ShortArray(1024){(32767*Math.sin(it*Math.PI/512)).toInt().toShort()}
    fun update(d:Shift){
        val c=d.city
        val car=d.player
        foot=d.follow<0
        walking=foot&&d.person.pace>.1
        val unit=c.cars[1]
        val x=unit.x-car.x
        val z=unit.z-car.z
        val dist=kotlin.math.hypot(x,z)
        siren=if(c.stage in 2..3||c.pursuit)(1/(1+dist*.08)).toFloat() else 0f
        pan=((x*Math.cos(d.cam.heading)+z*Math.sin(d.cam.heading))/(1+dist)).toFloat()
        channel=c.stage+if(!d.quiet&&c.tick<c.flashUntil)10 else 0
        voice.update(if(foot)c.cars[0] else car)
    }
    private fun stereo(mono:ShortArray,out:ShortArray){
        if(previous!=channel){chirp=4000;previous=channel}
        val gait=walking
        val volume=if(foot).13f else .85f
        val left=siren*(1-pan)*.07f
        val right=siren*(1+pan)*.07f
        for(i in mono.indices){
            val t=phase++ and 0x7ffffff
            val step=t%6900
            var value=mono[i]*volume+wave[(t*3) and 1023]*.009f
            if(gait&&step<1000)value+=wave[(t*6) and 1023]*(1000-step)*.00012f
            if(chirp>0){value+=wave[(t*(if(chirp>1900)38 else 49)) and 1023]*.064f;chirp--}
            val tone=wave[(t*(if(t%15700<7850)33 else 43)) and 1023]
            out[2*i]=(value+tone*left).toInt().coerceIn(-32767,32767).toShort()
            out[2*i+1]=(value+tone*right).toInt().coerceIn(-32767,32767).toShort()
        }
    }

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
        val minimum=AudioTrack.getMinBufferSize(MotorVoice.RATE,AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT)
        if(minimum<=0)return
        val pcm=ShortArray(512)
        val mono=ShortArray(256)
        val track=try {
            AudioTrack(AudioManager.STREAM_MUSIC,MotorVoice.RATE,AudioFormat.CHANNEL_OUT_STEREO,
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
                    voice.render(mono)
                    stereo(mono,pcm)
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
