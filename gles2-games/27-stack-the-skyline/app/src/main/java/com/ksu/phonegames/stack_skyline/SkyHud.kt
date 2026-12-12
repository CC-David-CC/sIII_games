package com.ksu.phonegames.stack_skyline

import android.content.*
import android.graphics.Canvas
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class SkyHud(ctx:Context,private val prefs:SharedPreferences,private val audio:GameAudio<Cue>,
    saved:Bundle?,private val city:GameRenderer,private val gl:GLSurfaceView):ArcadeView(ctx,audio){
    private val night=0xff141930.toInt()
    private val slate=0xff333e68.toInt()
    private val milk=0xfffff4df.toInt()
    private val mint=0xff87fbe2.toInt()
    private val gold=0xffffcb72.toInt()
    private var t=saved?.getSerializable("tower") as? Tower ?: Tower(prefs.getInt("level",0),false)
    private var page=when(saved?.getInt("page")){1,2->2;3->3;else->0}
    private val targets=arrayOf("6","8","10","12","13")
    private fun show(p:Int){page=p;clearButtons();invalidate()}
    override fun pause(){if(page==1)show(2)}
    override fun back():Boolean{
        when(page){0->return false;1->pause();else->show(0)}
        return true
    }
    override fun save(out:Bundle){out.putSerializable("tower",t);out.putInt("page",page)}
    private fun start(i:Int,practice:Boolean){
        t=Tower(i,practice)
        prefs.edit().putInt("level",i).apply()
        show(1)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=1 || e.actionMasked!=MotionEvent.ACTION_DOWN || y<90)return
        val n=t.n
        t.place()
        if(t.n==n && !t.lost)return
        audio.play(when{
            t.lost->Cue.MISS
            t.won()->Cue.SKY
            t.message.startsWith("Restored")->Cue.RESTORE
            t.message.startsWith("Perfect")->Cue.ALIGN
            else->Cue.DROP
        })
        if(t.won() || t.lost){
            if(t.won() && !t.practice){
                val key="perfect"+t.level
                prefs.edit().putInt(key,maxOf(t.perfect,prefs.getInt(key,-1))).apply()
            }
            Log.i("Sky","stage="+(t.level+1)+" floors="+t.n+" perfect="+t.perfect+" practice="+t.practice+" won="+t.won())
            show(3)
        }
    }
    override fun activate(id:Int){
        when(id){
            in 0..4->t=Tower(id,false)
            5->start(t.level,false)
            6->start(t.level,true)
            7->pause()
            8->show(1)
            9->start(t.level,t.practice)
            10->show(0)
            11->start(t.level+1,t.practice)
            12->audio.effects=!audio.effects
            13->audio.music=!audio.music
        }
    }
    private fun Canvas.menu(){
        panel(0,0,360,213,night,0f)
        label("Stack the Skyline",180,48,31,milk,heavy)
        for(i in 0..4)button(i,targets[i],11+i*69,69,62,54,if(i==t.level)gold else slate,if(i==t.level)night else milk,20)
        label(Tower.NAMES[t.level]+"   •   "+t.goal+" floors",180,160,23,gold,heavy)
        val score=prefs.getInt("perfect"+t.level,-1)
        label(Tower.CUES[t.level]+"   •   "+if(score<0)"New" else "Best $score perfect",180,193,17,milk)
        panel(0,413,360,227,night,0f)
        label("Tap when the mint bar lines up with gold",180,445,17,mint)
        label("Three clean drops restore width",180,472,16,milk)
        button(5,"Build",14,491,159,62,mint,night,21)
        button(6,"Slow practice",185,491,161,62,gold,night)
        button(12,"Sound "+if(audio.effects)"on" else "off",14,568,159,55,slate,milk)
        button(13,"Music "+if(audio.music)"on" else "off",185,568,161,55,slate,milk)
    }
    private fun Canvas.play(){
        panel(0,0,360,95,night,0f)
        label((if(t.practice)"Practice" else Tower.NAMES[t.level])+"    "+t.n+" / "+t.goal,132,38,21,milk,heavy,247)
        label("Perfect "+t.perfect+"    •    Streak "+t.streak,132,73,17,gold)
        button(7,"Pause",267,17,81,58,slate,milk)
        panel(0,452,360,188,night,0f)
        label(t.message,180,483,17,gold,heavy)
        val w=maxOf(1,(t.size()*24).roundToInt())
        panel(16,501,328,47,slate,6f)
        panel(180-w/2,526,w,16,gold,3f)
        panel(180+(t.offset*24).roundToInt()-w/2,506,w,16,mint,3f)
        val ready=abs(t.offset)<=minOf(.65,t.size()*.8)
        panel(16,562,328,61,if(ready)mint else slate,10f)
        label(if(ready)"Drop!" else "Tap to drop",180,600,23,if(ready)night else milk,heavy)
        val cue=if(ready)"Drop!" else "Tap to drop"
        if(contentDescription!=cue)contentDescription=cue
    }
    private fun Canvas.report(){
        val paused=page==2
        val next=t.won() && t.level<4
        val title=if(paused)"Paused" else if(t.won())"Tower complete" else "Missed the roof"
        contentDescription=title
        panel(0,0,360,143,night,0f)
        label(title,180,56,30,milk,heavy)
        label("Floors "+t.n+" / "+t.goal+"    •    Perfect "+t.perfect,180,105,19,gold)
        panel(0,368,360,272,night,0f)
        label(when{
            t.lost->t.message
            paused->"Match the mint and gold bars"
            t.practice->"Practice • no record saved"
            else->"Best perfect drops    "+prefs.getInt("perfect"+t.level,0)
        },180,405,18,mint)
        button(if(paused)8 else if(next)11 else 9,if(paused)"Resume" else if(next)"Next tower" else "Retry",18,427,324,58,mint,night,21)
        if(paused || next)button(9,"Restart",18,496,324,55,slate,milk)
        button(10,"Tower menu",18,565,324,55,slate,milk)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==1)t.update(dt)
        city.submit(t,page==1)
        gl.requestRender()
        when(page){
            0->{contentDescription="Stack the Skyline";c.menu()}
            1->c.play()
            else->c.report()
        }
        return page==1
    }
}
