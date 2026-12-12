package com.ksu.phonegames.parade_pals

import android.media.*
import android.os.SystemClock
import android.util.Log
import kotlin.math.*
import java.util.Random

/**
 * Render from the chart itself. Extra silence at the end lets the activity
 * retire the player before a static AudioTrack wraps its playback head.
 */
internal class ParadeTrack {
    private val rate=22050
    private val noise=Random(32)
    private var player:AudioTrack?=null
    private var last=0
    private var anchor=0L
    private var running=false
    private fun mix(chart:March):ShortArray {
        val score=ShortArray((chart.end+1200)*rate/1000)
        val voices=HashMap<Int,ShortArray>()
        fun add(ms:Int,key:Int,volume:Double){
            val clip=voices.getOrPut(key){
                val hz=440.0*2.0.pow((key-69)/12.0)
                val len=if(key<0).15 else .48
                ShortArray((rate*len).toInt()){i->
                    val t=i.toDouble()/rate
                    val a=2*PI*hz*t
                    val value=when(key){
                        -1->sin(2*PI*(118-160*t)*t)
                        -2->noise.nextDouble()-.5
                        -3->sin(t*2*PI*940)
                        else->sin(a)+.34*sin(a*2)+.12*sin(a*4)
                    }
                    (value*min(1.0,t*140)*(1-t/len).pow(2)*11500).toInt().toShort()
                }
            }
            val start=ms*rate/1000
            for(i in clip.indices){
                val n=i+start
                score[n]=(score[n]+clip[i]*volume).toInt().coerceIn(-32767,32767).toShort()
            }
        }
        val tonic=chart.song().root
        for(i in 0..3)add(i*chart.beat,-3,.58)
        for(i in 0 until 2*chart.count){
            val at=(4+i)*chart.beat
            val j=i%chart.width
            val phrase=i/(2*chart.width)
            val symbol=chart.symbols[phrase*chart.width+j]
            val bass=if(j==0||j%2==0)tonic-12 else tonic-5
            add(at,bass,.55)
            add(at,if(i%2==0)-1 else -2,.45)
            if(chart.level>=1)add(at+chart.beat/2,-2,.36)
            if(chart.level>=2)add(at+chart.beat/2,tonic+if(j%2==0)7 else 4,.23)
            if(chart.level==4)add(at+chart.beat*3/4,tonic+12,.19)
            if(i/chart.width%2==0){
                add(at,tonic+March.SCALE[symbol],.8)
                add(at,tonic+12+March.SCALE[symbol],.31)
            }
        }
        add(chart.end-540,tonic,.65)
        add(chart.end-470,tonic+7,.56)
        add(chart.end-400,tonic+12,.53)
        return score
    }
    fun prepare(chart:March,at:Int){
        release()
        last=at
        val data=mix(chart)
        try{
            val tr=AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(data.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
            player=tr
            check(tr.write(data,0,data.size)==data.size)
            if(at>0)check(tr.setPlaybackHeadPosition(at*rate/1000)==AudioTrack.SUCCESS)
        }catch(e:RuntimeException){
            Log.w("Parade","Music unavailable",e)
            release()
        }
    }
    fun volume(on:Boolean){player?.setVolume(if(on).81f else 0f)}
    fun play(){
        player?.play()
        running=true
        anchor=SystemClock.uptimeMillis()-last
    }
    fun time():Int {
        if(!running)return last
        val now=SystemClock.uptimeMillis()
        val head=player?.playbackHeadPosition
        if(head==null)last=(now-anchor).toInt()
        else{
            val ms=(head.toLong()*1000/rate).toInt()
            if(ms>last){last=ms;anchor=now-ms}
            if(now-anchor-last>750){
                release()
                running=true
                anchor=now-last
            }
        }
        return last
    }
    fun pause():Int{
        player?.pause()
        time()
        running=false
        return last
    }
    fun release(){
        player?.release()
        player=null
        running=false
    }
    val available get()=player!=null
}
