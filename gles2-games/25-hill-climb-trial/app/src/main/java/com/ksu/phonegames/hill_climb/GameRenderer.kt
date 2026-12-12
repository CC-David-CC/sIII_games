package com.ksu.phonegames.hill_climb

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.roundToInt

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                           private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,RIDE,PAUSED}
    private val ink=0xff182335.toInt()
    private val steel=0xff36475c.toInt()
    private val cream=0xfffff1d2.toInt()
    private val amber=0xffffc442.toInt()
    private val mint=0xff71f2cc.toInt()
    private val coral=0xffff8562.toInt()
    private val art=Scenery()
    @Suppress("DEPRECATION")
    private var t=saved?.getSerializable("trial") as? Trial ?: Trial(0,false)
    private val records=FloatArray(6){prefs.getFloat("best_r${it+1}",999f)}
    private var page=if(saved?.getBoolean("ride")==true)Page.PAUSED else Page.MENU
    private var record=saved?.getBoolean("record")?:false
    private var landing=0.0
    private var pedalMask=0
    private var gas=false
    private var brake=false
    private var guide=-1
    private var timeIndex=-1
    private var timer=""
    private var distance=""
    private var speed=""
    private var result=""
    private var summary=""
    private val advice=arrayOf("Hold Drive to launch","Drive","Crest ahead","Coast")
    private val speedLabels=Array(20){"$it m/s"}
    private val meters=Array(194){"$it m left"}
    private val tenths=Array(601){"${it/10}.${it%10} s"}
    override val measuring get()=page==Page.RIDE && t.state==Trial.RUN

    init {show(page)}

    private fun best():String{
        val r=records[t.level]
        return if(r>=999f)"No time yet" else "Best   %.2f s".format(r)
    }
    private fun release(){
        gas=false;brake=false;pedalMask=0
    }
    private fun show(next:Page){
        page=next
        release()
        clearButtons()
        guide=-1
        timeIndex=-1
        if(t.state>=Trial.CRASH){
            timer="%.2f s".format(t.seconds())
            distance=meters[(t.finish-t.x).toInt().coerceIn(0,193)]
            speed=speedLabels[t.vx.roundToInt().coerceIn(0,19)]
        }
        if(t.state==Trial.WIN){
            result=when{
                t.practice -> "Practice clear"
                t.seconds()<=Trial.GOLD[t.level] -> "Gold time!"
                else -> "Finished"
            }
            summary="%.2f s".format(t.seconds())+"   •   "+when{
                t.practice -> "Practice only"
                record -> "New best"
                else -> best()
            }
        }else if(t.state==Trial.CRASH){
            result=if(t.roof)"Roof hit" else "Rolled"
            summary=if(t.angle>0)"Release Drive before the jump." else "Less brake. Tap Drive to lift the nose."
        }
        contentDescription=when(page){
            Page.MENU -> "Hill Climb. ${Trial.ROUTES[t.level]}. ${best()}"
            Page.PAUSED -> "Paused. ${Trial.ROUTES[t.level]}"
            Page.RIDE -> if(t.state>=Trial.CRASH)"$result. $summary" else advice[0]
        }
        invalidate()
    }
    override fun save(out:Bundle){
        out.putSerializable("trial",t)
        out.putBoolean("ride",page!=Page.MENU)
        out.putBoolean("record",record)
    }
    override fun pause(){if(page==Page.RIDE)show(Page.PAUSED)}
    override fun back():Boolean{
        if(page==Page.MENU)return false
        if(page==Page.PAUSED || t.state>=Trial.CRASH)show(Page.MENU) else pause()
        return true
    }
    private fun start(course:Int=t.level,practice:Boolean=t.practice){
        t=Trial(course,practice)
        landing=0.0
        record=false
        show(Page.RIDE)
    }
    override fun activate(id:Int){
        audio.play(Cue.PICK)
        when(id){
            in 1..6 -> {t=Trial(id-1,false);show(Page.MENU)}
            7 -> start(t.level,false)
            8 -> start(t.level,true)
            9 -> audio.effects=!audio.effects
            10 -> audio.music=!audio.music
            11 -> pause()
            12 -> show(Page.RIDE)
            13 -> show(Page.MENU)
            14 -> start()
            15 -> if(t.practice)start(t.level,false) else if(t.level==5)show(Page.MENU) else start(t.level+1)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.RIDE || t.state>=Trial.CRASH)return
        val mask=1 shl e.getPointerId(e.actionIndex)
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> if(y>=521f)pedalMask=pedalMask or mask
            MotionEvent.ACTION_CANCEL -> release()
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> pedalMask=pedalMask and mask.inv()
        }
        gas=false;brake=false
        for(i in 0 until e.pointerCount){
            if((pedalMask and (1 shl e.getPointerId(i)))==0 || e.getY(i)*640/height<504)continue
            val px=e.getX(i)*360/width
            if(px<=176f)brake=true
            if(px>=184f)gas=true
        }
        if(t.state==Trial.READY && gas && !brake)audio.play(Cue.START)
    }
    private fun tick(dt:Double){
        landing=maxOf(0.0,landing-dt)
        t.advance(dt,gas,brake)
        if(t.landed){t.landed=false;landing=.48;audio.play(Cue.LAND)}
        if(t.state>=Trial.CRASH){
            if(t.state==Trial.WIN && !t.practice && t.seconds()<records[t.level]){
                record=true
                records[t.level]=t.seconds().toFloat()
                prefs.edit().putFloat("best_r${t.level+1}",records[t.level]).apply()
            }
            audio.play(if(t.state==Trial.WIN)Cue.WIN else Cue.MISS)
            Log.i("Hill","route=${t.level+1} practice=${t.practice} win=${t.state==Trial.WIN} x=${t.x} time=${t.seconds()} jumps=${t.jumps} landings=${t.landings} wheels=${t.contact} air=${t.biggest}")
            show(Page.RIDE)
            return
        }
        val next=when(t.guide()){2->3;3->2;else->t.guide()}
        if(next!=guide){
            guide=next
            contentDescription=advice[guide]
            if(guide==3)audio.play(Cue.COAST)
        }
        val i=(t.seconds()*10).toInt()
        if(timeIndex!=i){
            timeIndex=i
            timer=if(i<tenths.size)tenths[i] else "${i/10}.${i%10} s"
        }
        speed=speedLabels[t.vx.roundToInt().coerceIn(0,19)]
        distance=meters[(t.finish-t.x).toInt().coerceIn(0,193)]
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.RIDE && t.state<Trial.CRASH)tick(dt)
        c.drawColor(ink)
        when(page){
            Page.MENU->c.menu()
            Page.PAUSED->c.rest()
            Page.RIDE->c.course()
        }
        return measuring
    }
    private fun Canvas.settings(){
        button(9,if(audio.effects)"Sound on" else "Sound off",15,567,160,53,steel,cream)
        button(10,if(audio.music)"Music on" else "Music off",185,567,160,53,steel,cream)
    }
    private fun Canvas.menu(){
        panel(15,18,330,145,steel,20f)
        dot(249f,75f,41f,amber)
        art.buggy(this,167f,104f,9f,30f,3.87f,false)
        label("HILL CLIMB",180,212,40,cream,slant)
        for(i in 0..5)button(i+1,(i+1).toString(),16+i*55,237,51,51,if(i==t.level)mint else steel,
            if(i==t.level)ink else if(records[i]<=Trial.GOLD[i])amber else cream,20)
        label(Trial.ROUTES[t.level],180,327,23,cream,heavy)
        label(Trial.TIPS[t.level],180,352,16,cream,body,334)
        art.profile(this,t,401f,false)
        label("${best()}      •      Gold   ${Trial.GOLD[t.level]} s",180,443,17,amber)
        button(8,"Practice",15,466,160,56,steel,cream,18)
        button(7,"Time trial",185,466,160,56,mint,ink,18)
        label("Practice runs at 70% speed with no timer target.",180,546,15,cream)
        settings()
    }
    private fun Canvas.rest(){
        label("Paused",180,92,34,cream,heavy)
        label(Trial.ROUTES[t.level],180,136,22,mint,heavy)
        label("Release Drive at the gold signs.",180,190,17,amber)
        label("In the air Drive raises the nose. Brake lowers it.",180,215,15,cream)
        button(12,"Resume",26,258,308,59,mint,ink,19)
        button(14,"Restart",26,332,308,59,steel,cream)
        button(13,"Courses",26,406,308,59,steel,cream)
        settings()
    }
    private fun Canvas.course(){
        art.draw(this,t,brake)
        val finished=t.state>=Trial.CRASH
        label(Trial.ROUTES[t.level],89,28,17,cream,heavy,157)
        label(if(t.practice)"Practice" else timer,89,53,17,mint)
        label(distance,219,28,16,cream)
        label(speed,219,53,17,mint)
        button(11,"Pause",279,10,72,49,steel,cream)
        panel(8,435,344,67,ink,12f)
        art.profile(this,t,482f,true)
        if(finished){
            panel(16,98,328,101,ink,15f)
            label(result,180,141,27,if(t.state==Trial.WIN)amber else coral,heavy)
            label(summary,180,174,17,cream,body,308)
            button(13,"Courses",13,535,98,79,steel,cream)
            if(t.state==Trial.WIN){
                button(14,"Retry",119,535,98,79,steel,cream)
                button(15,if(t.practice)"Time trial" else if(t.level==5)"Menu" else "Next",225,535,122,79,mint,ink,17)
            }else button(14,"Retry",119,535,228,79,mint,ink,21)
            return
        }
        panel(32,84,296,67,ink,13f)
        val correction=t.contact==0 && (t.angle>.56 || t.angle<-.52)
        val heading=when{
            correction->if(t.angle>0)"Nose high" else "Nose low"
            landing>0 && t.contact==3 && guide==1->"Landed!"
            else->advice[guide]
        }
        label(heading,180,113,22,when{correction->coral;guide>=2->amber;else->mint},heavy)
        if(t.flightTicks>=8 || landing>0)art.attitude(this,t,correction)
        label(when{
            guide==0 -> "Let go to coast. Brake slows you down."
            t.contact==0 && t.angle>.56 -> "Tap Brake to lower the nose"
            t.contact==0 && t.angle<-.52 -> "Tap Drive to raise the nose"
            guide==2 -> "Prepare to release at the gold sign"
            guide==3 -> "Lift your thumb until the green sign"
            landing>0 && t.contact==3 -> "Hold Drive to pick up speed"
            else -> "Keep both tires down for the finish"
        },180,137,15,cream,body,280)
        panel(10,521,166,101,if(brake)coral else steel,15f)
        panel(184,521,166,101,if(gas && !brake)mint else steel,15f)
        label("BRAKE",93,566,23,if(brake)ink else coral,heavy)
        label("Nose down",93,594,15,if(brake)ink else cream)
        label("DRIVE",267,566,23,if(gas && !brake)ink else mint,heavy)
        label("Nose up",267,594,15,if(gas && !brake)ink else cream)
    }
}
