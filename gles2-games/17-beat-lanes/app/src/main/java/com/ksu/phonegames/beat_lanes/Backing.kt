package com.ksu.phonegames.beat_lanes

import android.media.*
import android.os.SystemClock
import android.util.Log
import kotlin.math.*
import java.util.Random

/**
 * Render from the chart itself. Extra silence at the end lets the activity
 * retire the player before a static AudioTrack wraps its playback head.
 */
internal class Backing {
    private val rate=22050
    private val noise=Random(32)
    private val kit=Array(11){ k->
        val hz=doubleArrayOf(126.0,182.0,1100.0,880.0,261.63,329.63,392.0,523.25,130.81,98.0,110.0)[k]
        val len=when(k){0,1->.15;2,3->.065;else->.31}
        IntArray((len*rate).toInt()){i->
            val t=i.toDouble()/rate
            val a=t*2*PI*hz
            val sample=when(k){
                0->sin(a*(1.3-2*t))+.6*sin(2*a)
                1->.65*sin(a)+noise.nextDouble()*1.6-.8
                2->noise.nextDouble()-.5
                3->sin(a)+.4*sin(a*2)
                else->sin(a)+.32*sin(2*a)+.21*sin(3*a)
            }
            (sample*min(1.0,t*940)*(1-t/len).pow(2)*if(k>=8)3900 else 7400).toInt()
        }
    }
    private var player:AudioTrack?=null
    private var last=0
    private var anchor=0L
    private var running=false
    private fun mix(chart:Chart):ShortArray {
        val buf=ShortArray(((chart.end+1200)*rate.toLong()/1000).toInt())
        fun add(ms:Int,k:Int) {
            val pos=ms*rate/1000
            val data=kit[k]
            for(i in 0 until min(data.size,buf.size-pos))buf[pos+i]=(buf[pos+i]+data[i]).coerceIn(-32767,32767).toShort()
        }
        var ms=0
        var beat=0
        while(ms<=chart.times.last()){
            if(beat<4 || chart.mode==Chart.SYNC)add(ms,3)
            else{
                add(ms,beat%2)
                add(ms+chart.beat/2,2)
                add(ms,8+(beat/4+chart.stage)%3)
            }
            ms+=chart.beat
            beat++
        }
        if(chart.mode!=Chart.SYNC)for(i in chart.times.indices)add(chart.times[i],4+chart.lanes[i])
        return buf
    }
    fun prepare(chart:Chart,at:Int){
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
            Log.w("Beat","Backing unavailable",e)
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
