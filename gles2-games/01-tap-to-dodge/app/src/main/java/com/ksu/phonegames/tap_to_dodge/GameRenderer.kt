package com.ksu.phonegames.tap_to_dodge

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                            private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { PORT, READY, RUN, PAUSE, REPORT }
    private var stage=prefs.getInt("route",0).coerceIn(0,3)
    private var run=saved?.getSerializable("run") as? Run ?: Run(stage,false,0)
    private var page=when {
        saved?.containsKey("run")!=true -> Page.PORT
        run.done() -> Page.REPORT
        else -> Page.PAUSE
    }
    private var timer=0.0
    private val open get()=prefs.getInt("open",0).coerceIn(0,3)
    private val best get()=prefs.getInt("record$stage",0)
    override val measuring get()=page==Page.RUN
    private val night=0xff0a0a22.toInt()
    private val dark=0xff241c49.toInt()
    private val teal=0xff46f9df.toInt()
    private val gold=0xffffde68.toInt()
    private val white=0xfff5f6ff.toInt()
    private val rose=0xffff486d.toInt()
    private val violet=0xff967bff.toInt()
    private val stars=java.util.Random(92).let { rng ->
        FloatArray(140) { rng.nextFloat()*640 }
    }
    private val hull=Path().apply {
        moveTo(0f,-Run.NOSE.toFloat())
        lineTo(13f,1f)
        lineTo(29f,19f)
        lineTo(16f,16f)
        lineTo(9f,Run.REAR.toFloat())
        lineTo(-9f,Run.REAR.toFloat())
        lineTo(-16f,16f)
        lineTo(-29f,19f)
        lineTo(-13f,1f)
        close()
        transform(Matrix().apply { setScale(4f,4f) })
    }
    private val gradient=LinearGradient(0f,0f,0f,640f,night,0xff251548.toInt(),Shader.TileMode.CLAMP)
    private val scores=Array(500) { it.toString().padStart(2,'0') }
    private val goals=Array(3) { "/ "+intArrayOf(8,12,16)[it] }
    private val lessons=arrayOf("Tap anywhere to switch rails. Avoid red cargo.",
        "Wait for long trains and double shipments to pass.",
        "Striped drones cross once. Watch the arrow.",
        "Endless cargo, trains and drones. Beat your best.")

    private fun change(p:Page){
        page=p
        clearButtons()
        timer=0.0
        invalidate()
    }
    private fun select(i:Int){
        stage=(i+4)%4
        prefs.edit().putInt("route",stage).apply()
        change(Page.PORT)
    }
    private fun start(practice:Boolean){
        run=Run(stage,practice,System.nanoTime())
        change(Page.READY)
        timer=1.6
    }
    override fun pause(){
        // Night shift has no finish line. Keep a new best on Back, Home or Retry.
        if(page==Page.RUN && stage==3 && run.score>best)saveRecord()
        if(page==Page.RUN || page==Page.READY)change(Page.PAUSE)
    }
    override fun save(out:Bundle){
        if(page!=Page.PORT)out.putSerializable("run",run)
    }
    override fun back():Boolean{
        when(page){
            Page.PORT ->return false
            Page.RUN,Page.READY ->pause()
            else ->select(stage)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            0 ->select(stage-1)
            1 ->select(stage+1)
            2 ->start(false)
            3 ->start(true)
            4 ->audio.effects=!audio.effects
            5 ->audio.music=!audio.music
            6 ->pause()
            7 ->{ change(Page.READY);timer=1.6 }
            8 ->start(run.practice)
            9 ->select(stage)
            10 ->select(open)
        }
        audio.play(Cue.TAP)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(e.actionMasked!=MotionEvent.ACTION_DOWN)return
        if(page==Page.RUN){
            run.tap()
            if(run.crashed)finish() else audio.play(Cue.SHIFT)
        }else if(page==Page.REPORT && run.crashed && timer>.42)start(run.practice)
    }
    private fun saveRecord(){
        if(!run.practice){
            val edit=prefs.edit().putInt("record$stage",max(best,run.score))
            if(run.score>prefs.getInt("best",0))edit.putInt("best",run.score)
            if(run.won)edit.putInt("open",max(open,min(stage+1,3)))
            edit.apply()
        }
    }
    private fun finish(){
        saveRecord()
        audio.play(if(run.won)Cue.CLEAR else Cue.CRASH)
        Log.i("Dodge","route=$stage practice=${run.practice} score=${run.score} won=${run.won} switches=${run.switches}")
        change(Page.REPORT)
    }
    private fun Canvas.space(time:Double){
        brush.shader=gradient
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 0 until 70){
            val y=((stars[i*2]+time*(20+i%5*16))%640).toFloat()
            val x=stars[i*2+1]*.56f
            dot(x,y,if(i%6==0)1.4f else .8f,if(i%6==0)violet else 0xff625691.toInt())
        }
    }
    private val planets=intArrayOf(0xff352d79.toInt(),0xff702c52.toInt(),0xff2c5571.toInt(),0xff492067.toInt())
    private fun Canvas.orbit(){
        // The twilight planet moves behind the separate freight lanes.
        val x=if(stage%2==0)356f else 4f
        val y=255f+36f*sin((run.time*.19).toFloat())
        save()
        translate(x,y)
        rotate(-18f)
        dot(0f,0f,106f,0x255965bf)
        dot(0f,0f,98f,planets[stage])
        dot(17f,13f,92f,0xff1a1439.toInt())
        drawArc(-164f,-35f,164f,35f,0f,180f,false,brush.apply {
            style=Paint.Style.STROKE
            strokeWidth=6f
            color=0x526661ad
        })
        brush.style=Paint.Style.FILL
        dot(if(stage%2==0)-126f else 126f,22f,5f,0xff8077b8.toInt())
        restore()
    }
    private fun Canvas.ship(x:Float,y:Float,scale:Float=1f){
        save()
        translate(x,y)
        scale(scale,scale)
        val fire=(7+sin(run.time*48)*3).toInt()
        for(s in -1..1 step 2){
            panel(12*s-2,16,4,fire+4,0x6669fff8,2f)
            dot(s*12f,20f,2f,teal)
        }
        panel(-6,19,12,fire+11,0x7756fff5,4f)
        panel(-3,20,6,fire+5,teal,3f)
        brush.color=white
        save()
        scale(.25f,.25f)
        drawPath(hull,brush)
        restore()
        panel(-8,11,16,8,violet,2f)
        for(s in -1..1 step 2) {
            panel(12*s-3,5,6,13,0xff413689.toInt(),2f)
            panel(12*s-2,10,4,6,teal,1f)
        }
        panel(-5,-11,10,21,night,5f)
        panel(-3,-9,6,11,teal,3f)
        restore()
    }
    private fun Canvas.crate(x:Float,y:Float,h:Int,drone:Boolean,left:Boolean){
        save()
        translate(x,y)
        val color=if(drone)gold else rose
        panel(-33,-h,66,2*h,color,8f)
        panel(-29,4-h,58,2*h-8,0xff531835.toInt(),6f)
        for(i in 0 until (if(h>30)3 else 1)){
            val a=if(h>30)(i-1)*34 else 0
            panel(-23,a-14,46,28,0xff852643.toInt(),4f)
            if(drone){
                label(if(left)"‹‹" else "››",0,9,31,gold,heavy)
            }else{
                brush.strokeWidth=5f
                brush.color=color
                drawLine(-13f,a-9f,13f,a+9f,brush)
                drawLine(13f,a-9f,-13f,a+9f,brush)
            }
        }
        for(side in -1..1 step 2)panel(side*30-3,-9,6,18,white,1f)
        restore()
    }
    private fun Canvas.settings(){
        button(4,if(audio.effects)"SOUND ON" else "SOUND OFF",15,579,160,45,dark,white,14)
        button(5,if(audio.music)"MUSIC ON" else "MUSIC OFF",185,579,160,45,dark,white,14)
    }
    private fun Canvas.port(){
        label("TAP TO",180,66,39,white,slant)
        label("DODGE",180,128,67,teal,slant)
        label("S T A R L I N E    /    C O U R I E R",180,155,14,gold)
        for(i in 0..4) {
            val a=i*18
            panel(109-a,177+a,4,90,violet,2f)
            panel(247+a,177+a,4,90,violet,2f)
        }
        ship(180f,246f,2.2f)
        button(0,"‹",15,333,54,66,dark,white,30)
        button(1,"›",291,333,54,66,dark,white,30)
        label("ROUTE  0${stage+1}   /   04",180,352,14,teal)
        label(Run.TITLES[stage],180,382,24,white,heavy,208)
        label(lessons[stage],180,426,16,white,body,328)
        label("BEST   $best     /     ALL TIME   ${prefs.getInt("best",0)}",180,452,15,gold)
        if(stage<=open)button(2,if(stage==3)"RUN ENDLESS" else "LAUNCH",15,469,330,52,teal,night,20)
        else button(10,"RETURN TO ROUTE  0${open+1}",15,469,330,52,violet,night)
        button(3,"PRACTICE   /   70% SPEED",15,530,330,41,dark,white,14)
        settings()
        contentDescription="Route ${stage+1}"
    }
    private fun Canvas.play(){
        val t=run.time
        orbit()
        val next=run.queue[0]
        for(lane in 0..1){
            val mid=103+154*lane
            val lit=run.lane==lane
            panel(mid-56,103,112,462,if(lit)0x221fdac5 else 0x122d2058,15f)
            for(i in 0..8){
                val y=107+((t*104+i*51)%459).toInt()
                for(s in -1..1 step 2)panel(mid+55*s,y,2,13,if(lit)teal else violet,1f)
            }
        }
        save()
        clipRect(0,Run.TOP,360,566)
        for(i in run.queue.indices.reversed()){
            val b=run.queue[i]?:continue
            val y=b.center(t).toFloat()
            if(t>=b.start && y-b.half<566)crate(b.x(t),y,b.half,b.drone,b.lane==0)
        }
        restore()
        val cx=103+154*run.lane
        if(run.flash>0) {
            val alpha=(run.flash*1200).toInt()
            for(i in 0..9)panel(cx+(if(run.lane==1)-1 else 1)*(14*i)-4,Run.Y-3,8,6,(alpha shl 24) or 0x46f9df,2f)
        }
        ship(cx.toFloat(),Run.Y.toFloat())
        panel(0,0,360,97,night,0f)
        if(run.done())return
        label(if(run.practice)"PRACTICE" else Run.TITLES[stage],92,36,18,white,heavy)
        val count=scores.getOrNull(run.score)?:run.score.toString()
        label(count,222,49,35,teal,slant)
        if(stage<3)label(goals[stage],265,48,16,white)
        if(page==Page.RUN || page==Page.READY)button(6,"Ⅱ",292,12,56,54,dark,white,22)
        if(!run.done()){
            val warn=103+154*next.lane
            val hue=if(next.drone)gold else rose
            panel(warn-54,71,108,24,hue,5f)
            label(if(next.drone)"CROSSING" else if(next.half>30)"TRAIN" else "CARGO",warn,88,13,night,heavy)
            val alert=next.lane==run.lane
            // Show the real approach on the threatened rail, then the remaining
            // contact span. A white bar means the cargo still overlaps the ship.
            val entry=next.entry()
            val now=(if(t<entry)1.0+t-entry else (next.exit()-t)/(next.exit()-entry)).coerceIn(0.0,1.0)
            panel(warn-48,97,96,3,dark,1f)
            panel(warn-48,97,(96*now).toInt(),3,if(t<entry)hue else white,1f)
            if(stage<3){
                val step=160/run.target
                repeat(run.target){i->
                    panel(12+i*step,52,step-2,5,if(i<run.score)teal else if(i==run.score)gold else dark,2f)
                }
            }
            val label=when {
                page==Page.READY -> "WATCH THE SIGNAL"
                alert -> "TAP  •  SWITCH"
                t>=entry -> "STAY  •  LET IT PASS"
                else -> "HOLD LANE"
            }
            label(label,180,606,20,if(alert)gold else teal,heavy)
            contentDescription=if(page==Page.READY)"Ready" else if(alert)"Switch" else "Hold"
        }
    }
    private fun Canvas.overlay(){
        when(page){
            Page.READY ->{
                panel(84,238,192,95,night)
                label(if(timer>.8)"2" else "1",180,282,33,gold,slant)
                label("Avoid the marked rail",180,313,16,white)
            }
            Page.PAUSE ->{
                drawColor(0x99000011.toInt())
                panel(15,126,330,339,night)
                label("PAUSED",180,191,36,teal,slant)
                button(7,"RESUME",32,226,296,58,teal,night)
                button(8,"RESTART",32,297,296,58,dark,white)
                button(9,"ROUTES",32,368,296,58,dark,white)
                settings()
                contentDescription="Paused"
            }
            Page.REPORT ->{
                if(run.crashed)for(i in 0..15){
                    val a=i*PI/8
                    dot((103+154*run.lane+cos(a)*min(.46,timer)*131).toFloat(),
                        (Run.Y+sin(a)*min(.46,timer)*131).toFloat(),3f,if(i%2==0)rose else gold)
                }
                panel(15,110,330,302,night)
                label(if(run.won)"DELIVERED" else "IMPACT",180,163,32,if(run.won)teal else rose,slant)
                label("${run.score} DODGED",180,207,23,white,heavy)
                val reason=when{
                    run.won && run.practice -> "Practice complete   •   Unranked"
                    run.won -> "Next route unlocked"
                    run.queue[0].drone -> "Follow the drone’s arrow to see where it lands."
                    run.queue[0].half>30 -> "Wait for the entire train to clear."
                    else -> "Switch before the cargo reaches your nose."
                }
                label(reason,180,237,15,gold,body,305)
                if(run.won && !run.practice)button(1,"NEXT ROUTE",32,258,296,57,teal,night)
                else button(8,"RETRY",32,258,296,57,teal,night)
                button(9,"ROUTES",32,328,296,57,dark,white)
                contentDescription=if(run.won)"Delivered" else "Impact"
            }
            else ->Unit
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        when(page){
            Page.READY ->{
                timer-=dt
                if(timer<=0)change(Page.RUN)
            }
            Page.RUN ->{
                val before=run.score
                run.step(dt)
                if(run.done())finish() else if(run.score!=before)audio.play(Cue.SCORE)
            }
            Page.REPORT ->timer+=dt
            else ->Unit
        }
        c.space(if(page==Page.PORT)0.0 else run.time)
        if(page==Page.PORT)c.port() else {
            c.play()
            c.overlay()
        }
        return measuring || page==Page.READY || page==Page.REPORT && timer<.5
    }
}
