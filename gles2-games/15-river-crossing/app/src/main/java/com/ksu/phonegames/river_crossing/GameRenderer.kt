package com.ksu.phonegames.river_crossing

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

@Suppress("DEPRECATION")
internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private val dark=0xff102934.toInt()
    private val tile=0xff1b4550.toInt()
    private val mint=0xff94efd2.toInt()
    private val cream=0xfffff8dc.toInt()
    private val lime=0xffb6f368.toInt()
    private val amber=0xffffd26b.toInt()
    private val coral=0xffff886c.toInt()
    private val names=arrayOf("Willow Bend","Mill Road","Twin Rapids","Wild Cascades","Dusk Marsh")
    private val arrows=arrayOf("↑","→","↓","←")
    private enum class Page { MENU,PLAY,PAUSE,RESULT }
    private var g=(saved?.getSerializable("run") as? Crossing) ?: Crossing(0,false)
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var practice=saved?.getBoolean("practice") ?: false
    private var sx=0f
    private var sy=0f
    private var dragging=false
    private var lastStatus=-1
    override val measuring get()=page==Page.PLAY && g.started

    init { if(page==Page.PLAY)page=Page.PAUSE }
    private var facing=saved?.getInt("facing",0)?:0
    override fun save(out:Bundle){
        out.putInt("facing",facing)
        out.putSerializable("run",g)
        out.putBoolean("practice",practice)
        out.putString("page",page.name)
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        dragging=false
        lastStatus=-1
        invalidate()
    }
    override fun pause(){ if(page==Page.PLAY)show(Page.PAUSE) }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    private fun begin(i:Int){
        facing=0
        g=Crossing(i,practice)
        show(Page.PLAY)
    }
    private fun hop(i:Int){
        if(page==Page.PLAY && g.hop(i)){facing=i;audio.play(Cue.HOP)}
    }
    override fun activate(id:Int){
        when(id){
            in 0..3->hop(id)
            in 10..14->{if(page==Page.RESULT)practice=true;begin(id-10)}
            4->pause()
            5->show(Page.PLAY)
            6->begin(g.course)
            7->show(Page.MENU)
            8->begin((g.course+1)%5)
            9->{practice=!practice;lastStatus=-1}
            15->{audio.effects=!audio.effects;audio.play(Cue.HOP)}
            16->audio.music=!audio.music
        }
    }
    // Only the original finger may release a button or end a swipe.
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    private var primary=-1
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                sx=x;sy=y;primary=e.getPointerId(0);dragging=true
            }
            MotionEvent.ACTION_CANCEL->dragging=false
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                if(!dragging || primary!=e.getPointerId(e.actionIndex))return
                dragging=false
                val dx=x-sx
                val dy=y-sy
                if(max(abs(dx),abs(dy))>=18)
                    hop(if(abs(dx)>abs(dy)){if(dx>0)1 else 3}else if(dy>0)2 else 0)
            }
        }
    }
    private fun cause()=when(g.cause){
        Crossing.CAR->"Hit by a car"
        Crossing.WATER->"Missed the log"
        Crossing.DRIFT->"Drifted out of bounds"
        else->""
    }
    private fun record(i:Int):String{
        val hops=prefs.getInt("best$i",0)
        if(hops==0)return "No crossing yet"
        return "Best $hops"+(if(prefs.getBoolean("clean$i",false))"   Clean" else "")+
            (if(prefs.getBoolean("fly$i",false))"   Fly" else "")
    }
    private fun update(dt:Double){
        val landing=g.isAirborne()
        val losses=g.losses
        val fly=g.collected
        g.advance(dt)
        val i=g.course
        if(g.losses>losses){
            audio.play(if(g.cause==Crossing.CAR)Cue.BUMP else Cue.SPLASH)
            Log.i("River","stage=$i loss=${cause()} lives=${g.lives} row=${g.row}")
        }else if(g.state==Crossing.WON){
            audio.play(Cue.WIN)
            if(!practice){
                val edit=prefs.edit().putInt("best$i",min(g.hops,prefs.getInt("best$i",99999)))
                if(g.losses==0)edit.putBoolean("clean$i",true)
                if(g.collected)edit.putBoolean("fly$i",true)
                edit.apply()
            }
        }else if(landing && !g.isAirborne()){
            if(!fly && g.collected)audio.play(Cue.REST)
            else if(g.riding())audio.play(Cue.RAFT)
        }
        if(g.state!=Crossing.PLAY){
            Log.i("River","stage=$i won=${g.state==Crossing.WON} practice=$practice hops=${g.hops} losses=${g.losses} firefly=${g.collected}")
            show(Page.RESULT)
        }
    }
    private fun status(){
        val k=(((g.hops*10+g.col())*10+g.row)*4+g.cause)*2+(if(g.recover>0)1 else 0)
        if(k==lastStatus)return
        lastStatus=k
        val p=when(page){
            Page.PAUSE->"Paused"
            Page.PLAY->if(g.recover>0)"Recovering" else "Playing"
            Page.RESULT->if(g.state==Crossing.WON)"Clear" else "Lost"
            Page.MENU->"River Crossing"
        }
        contentDescription="$p  ${names[g.course]}  row ${g.row} tile ${g.col()+1}  ${g.hops} ${if(g.hops==1)"hop" else "hops"}  "+
            (if(practice)"Practice" else if(g.lives==1)"1 life" else "${g.lives} lives")+"  "+cause()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(dark)
        if(page==Page.PLAY)update(dt)
        status()
        if(page==Page.MENU)menu() else{
            field()
            if(page==Page.PLAY)controls() else overlay()
        }
        page==Page.PLAY
    }
    private fun Canvas.audioButtons(y:Int){
        button(15,if(audio.effects)"Sound on" else "Sound off",16,y,159,49,tile,cream)
        button(16,if(audio.music)"Music on" else "Music off",185,y,159,49,tile,cream)
    }
    private fun Canvas.menu(){
        frog(42f,51f,1.5f)
        label("RIVER CROSSING",211,58,31,lime,slant,266)
        label("Swipe or tap arrows to reach the flag.",180,101,18,cream)
        label("Ride logs, dodge cars and catch a firefly.",180,126,16,mint)
        for(i in names.indices){
            val y=147+68*i
            button(i+10,"",16,y,328,60,if(i==0)lime else tile,cream)
            val ink=if(i==0)dark else cream
            label("${i+1}",42,y+38,22,ink,heavy)
            label(names[i],125,y+36,17,ink,heavy,127)
            label(if(practice)"Slow practice" else record(i),266,y+35,14,ink,body,139)
        }
        button(9,if(practice)"Practice on    •    Slow, unlimited lives" else "Practice off    •    3 lives, best scores",
            16,495,328,55,if(practice)amber else mint,dark)
        audioButtons(563)
    }

    private fun Canvas.frog(x:Float,y:Float,s:Float,dir:Int=0){
        save()
        translate(x,y);rotate(dir*90f);scale(s,s)
        val green=0xff6ac445.toInt()
        for(d in -1..1 step 2){
            dot(d*10f,7f,6f,dark)
            dot(d*10f,7f,4f,green)
            dot(d*12f,11f,2.5f,lime)
        }
        dot(0f,2f,12f,dark);dot(0f,2f,10f,green)
        dot(0f,5f,6f,cream)
        panel(-14,-10,28,15,dark,8f);panel(-12,-9,24,12,lime,7f)
        for(d in -1..1 step 2){
            dot(d*7f,-9f,7f,dark);dot(d*7f,-9f,5.4f,cream)
            dot(d*7f,-10f,3f,dark);dot(d*7f+1,-11f,1f,cream)
        }
        panel(-3,-2,6,2,dark)
        restore()
    }
    private fun Canvas.vehicle(positive:Boolean,paint:Int){
        save()
        if(!positive)scale(-1f,1f)
        panel(-17,-15,34,30,dark,4f)
        panel(-23,-12,46,24,paint,6f)
        panel(-14,-10,25,20,tile,5f)
        panel(-9,-10,12,20,paint,4f)
        panel(5,-8,4,16,mint,2f)
        for(y in -9..5 step 14){
            panel(20,y,4,5,cream)
            panel(-23,y,3,5,coral)
        }
        restore()
    }
    private fun Canvas.logBoat(speed:Double){
        val stern=if(speed>0)-1 else 1
        val phase=(g.t*abs(speed)*40%12).toInt()
        for(side in -1..1 step 2){
            // Wake behind the log shows the direction of drift.
            panel(stern*(66+phase)-6,side*10,12,2,mint)
            panel(stern*(77+phase)-4,side*14,8,2,0x998de2da.toInt())
        }
        panel(-64,-13,128,29,0xff663c34.toInt(),8f)
        panel(-62,-12,124,22,0xffb56e42.toInt(),6f)
        panel(-54,-9,108,4,0xffedac62.toInt())
        for(x in -45..45 step 30)panel(x-6,4,16,2,0xff85492e.toInt())
        panel(-63,-12,10,24,0xffffc585.toInt())
        panel(-60,-6,4,13,0xff915439.toInt())
        dot(17f,1f,5f,0xff85492e.toInt());dot(17f,1f,2f,amber)
    }
    private fun Canvas.field(){
        label(names[g.course],85,29,18,cream,heavy,158)
        label(if(practice)"Practice" else if(g.lives==1)"1 life" else "${g.lives} lives",216,29,17,lime)
        label("Row ${g.row}    Tile ${g.col()+1}    •    ${g.hops} ${if(g.hops==1)"hop" else "hops"}    •    "+if(g.collected)"Fly caught" else "Find the fly",134,56,14,mint)
        for(r in 0..8){
            val y=455-r*45
            val lane=g.lane(r)
            if(lane==null){
                panel(0,y-22,360,45,if(r==8)0xff427b4a.toInt() else 0xff326449.toInt(),0f)
                for(i in 0..8){
                    val x=40*i+20
                    panel(x-17,y-18,34,35,0xff45845b.toInt(),12f)
                    if((r*5+i+g.course)%4==0){
                        for(j in -1..1 step 2){
                            dot(x+9f+j*2.6f,y-9f,2.6f,cream)
                            dot(x+9f,y-9f+j*2.6f,2.6f,cream)
                        }
                        dot(x+9f,y-9f,2.4f,amber)
                    }
                    dot(x-8f,y+7f,3f,0xff65a15c.toInt())
                    dot(x-3f,y+4f,2f,0xff65a15c.toInt())
                }
            }else{
                panel(0,y-22,360,45,if(lane.river)0xff146481.toInt() else 0xff344253.toInt(),0f)
                if(lane.river){
                    for(i in -1..9){
                        val x=i*45+(g.t*lane.speed*24%45).toInt()
                        panel(x,y-18,16,2,0xff429aad.toInt())
                        panel(x+26,y+17,10,2,0xff429aad.toInt())
                    }
                }else for(i in 0..8)panel(i*40+10,y-1,18,3,0xffadac9a.toInt())
                var pos=lane.first(g.t)
                while(pos<9+lane.half){
                    if(pos>=-lane.half){
                        save();translate(pos.toFloat()*40,y.toFloat())
                        if(lane.river)logBoat(lane.speed) else vehicle(lane.speed>0,if(lane.speed>0)amber else coral)
                        restore()
                    }
                    pos+=lane.spacing
                }
            }
        }
        val goal=Crossing.FLAG[g.course]*40+20
        panel(goal-17,78,34,35,amber,14f)
        panel(goal-7,83,3,25,dark)
        panel(goal-5,83,16,11,0xffd24239.toInt(),3f)
        if(!g.collected){
            val x=Crossing.FIREFLY_COL[g.course]*40+20f
            val y=455-Crossing.FIREFLY_ROW[g.course]*45f
            dot(x,y,15f+3f*sin(5*g.t).toFloat(),0x55fff65b)
            dot(x-5,y-5,4f,cream);dot(x+5,y-5,4f,cream)
            dot(x,y,6f,dark);dot(x,y+2,5f,amber)
        }
        if(g.row<8 && g.open(0)){
            // Offset only on objective tiles so both the hint and item stay legible.
            val goal=g.row==7 && Crossing.FLAG[g.course]==g.col()
            val fly=!g.collected && Crossing.FIREFLY_ROW[g.course]==g.row+1 &&
                Crossing.FIREFLY_COL[g.course]==g.col()
            val x=g.col()*40+20+if(goal || fly)10 else 0
            val y=410-g.row*45+if(goal || fly)13 else 0
            panel(x-9,y-9,18,18,dark)
            label("↑",x,y+5,15,lime,heavy)
        }
        val x=g.x.toFloat()*40
        val y=455-g.y().toFloat()*45
        if(g.recover>0 || g.state==Crossing.LOST){
            facing=0
            val px=x.coerceIn(19f,341f)
            dot(px,y,18f,if(g.cause==Crossing.CAR)coral else mint)
            label("!",px.toInt(),y.toInt()+8,23,dark,heavy)
        }else{
            dot(x,y+6,14f,0x60000000)
            frog(x,y-g.arc().toFloat()*11,1f+.17f*g.arc().toFloat(),facing)
        }
    }
    private fun Canvas.controls(){
        button(4,"Pause",270,10,81,51,tile,cream)
        val speed=g.lane(g.row)?.speed ?: 0.0
        val edge=g.riding() && (if(speed>0)9-g.x else g.x)<abs(speed)*g.scale*1.35
        val tip=when{
            g.recover>0->"${cause()}   •   Back to row ${g.bank}"
            !g.started->"First hop starts the crossing"
            g.row==8->if(Crossing.FLAG[g.course]>g.col())"Flag on the right  →" else "←  Flag on the left"
            edge->"Edge ahead! Hop off the log"
            g.riding()->"Ride the log or hop off before the edge"
            g.lane(g.row)!=null->"Keep moving! Cars won't stop"
            g.cause!=0->"${cause()}   •   Safe on the bank"
            else->"Safe bank   •   Checkpoint ${g.bank}"
        }
        label(tip,180,505,17,if(g.recover>0 || edge)coral else cream,heavy)
        label(if(g.row==8)"You can move along this bank" else "Green arrow means room to hop forward",180,530,15,mint)
        for(i in 0..3)button(i,arrows[i],11+86*i,546,80,75,if(i==0 && g.open(0))lime else tile,
            if(i==0 && g.open(0))dark else cream,31)
    }
    private fun Canvas.overlay(){
        panel(0,0,360,640,0x90000000.toInt(),0f)
        panel(9,95,342,462,dark,20f)
        val paused=page==Page.PAUSE
        val won=g.state==Crossing.WON
        label(if(paused)"Paused" else if(won)"Across!" else "Out of lives",180,158,34,if(paused || won)lime else coral,slant)
        label(if(!paused && !won)cause() else "${names[g.course]}   •   ${g.hops} ${if(g.hops==1)"hop" else "hops"}",180,202,20,cream)
        label(when{
            paused->"Hop between banks to set checkpoints."
            !won->"Try slow practice with unlimited lives."
            practice->"Practice complete   •   No score saved"
            else->record(g.course)
        },180,237,17,mint)
        label(if(paused)"Green means a gap, not a permanent stop." else
            "${g.losses} ${if(g.losses==1)"miss" else "misses"}   •   "+if(g.collected)"Firefly caught" else "Firefly missed",180,264,15,cream)
        when{
            paused->button(5,"Resume",23,292,314,60,lime,dark)
            won->button(8,if(g.course==4)"Back to Willow Bend" else "Next crossing",23,292,314,60,lime,dark)
            else->button(6,"Try again",23,292,314,60,lime,dark)
        }
        if(paused || won)button(6,if(paused)"Restart" else "Replay",23,369,150,57,tile,cream)
        if(!paused && !won)button(10+g.course,"Practice",23,369,150,57,mint,dark)
        button(7,"Courses",187,369,150,57,tile,cream)
        audioButtons(468)
    }
}
