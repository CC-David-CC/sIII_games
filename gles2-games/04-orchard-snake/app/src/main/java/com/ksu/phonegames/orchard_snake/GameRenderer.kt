package com.ksu.phonegames.orchard_snake

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.abs
import kotlin.math.sin

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                            private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MAP, PLAY, PAUSE, END }
    private var level=prefs.getInt("grove",0).coerceIn(0,2)
    private var g=saved?.getSerializable("orchard") as? Orchard ?: Orchard(level,false,false,0)
    private var page=when{
        saved?.containsKey("orchard")!=true ->Page.MAP
        g.done()->Page.END
        else->Page.PAUSE
    }
    private var remaining=1.6
    private var ready=true
    private var flash=.0
    private var error=.0
    private var pilot=-1
    private var ox=0f
    private var oy=0f
    private val grass=intArrayOf(0xffb1d96a.toInt(),0xffb5dba2.toInt(),0xffffda8c.toInt())
    private val light=intArrayOf(0xffc6e582.toInt(),0xffc8e9b6.toInt(),0xffffe3a7.toInt())
    private val green=0xff154737.toInt()
    private val teal=0xff27705c.toInt()
    private val mint=0xffb0f49c.toInt()
    private val cream=0xfffff3d7.toInt()
    private val pink=0xffff6862.toInt()
    private val yellow=0xffffce56.toInt()
    private val red=0xffcc3545.toInt()
    private val bark=0xff925236.toInt()
    private val black=0xff143337.toInt()
    private val arrows=arrayOf("→","↓","←","↑")
    private val hints=arrayOf("Follow the apples around the field.",
        "Turn around the trees in the middle.","Use the top path to cross the orchard.")
    private val open get()=prefs.getInt("open",0).coerceIn(0,2)
    override val measuring get()=page==Page.PLAY
    private var appleLabel=""
    private var lengthLabel=""
    private var steps=""
    private var cue=""
    private fun refresh(){
        appleLabel="${g.count} / ${g.goal()}"
        lengthLabel="LENGTH   ${g.size}"
        steps="MOVES   ${g.moves}"
        cue="Move ${g.moves} Head ${g.body[0]} Apple ${g.apple}"
    }
    init { level=g.level; refresh() }

    private fun change(p:Page){
        page=p
        pilot=-1
        clearButtons()
        invalidate()
    }
    private fun map(index:Int=level){
        level=(index+3)%3
        prefs.edit().putInt("grove",level).apply()
        change(Page.MAP)
    }
    private fun begin(practice:Boolean,shuffle:Boolean){
        g=Orchard(level,practice,shuffle,System.nanoTime())
        ready=true
        remaining=1.7
        error=.0
        flash=.0
        refresh()
        change(Page.PLAY)
    }
    override fun pause(){if(page==Page.PLAY)change(Page.PAUSE)}
    override fun save(out:Bundle){
        if(page!=Page.MAP)out.putSerializable("orchard",g)
    }
    override fun back():Boolean{
        when(page){
            Page.MAP->return false
            Page.PLAY->pause()
            else->map()
        }
        return true
    }
    private fun turn(d:Int){
        if(g.turn(d))audio.play(Cue.TURN)
        else if(g.second==0 && ((if(g.queued>=0)g.queued else g.dir)+2)%4==d){
            error=.43
            audio.play(Cue.NOPE)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(y>=511 && y<=613){
                    turn(when{ x<90->2;x<180->3;x<270->1;else->0 })
                }else{
                    pilot=e.getPointerId(0)
                    ox=x
                    oy=y
                }
            }
            MotionEvent.ACTION_CANCEL->pilot=-1
            MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                val index=e.findPointerIndex(pilot)
                if(index<0)return
                val dx=e.getX(index)*360/width-ox
                val dy=e.getY(index)*640/height-oy
                if(maxOf(abs(dx),abs(dy))>=16){
                    turn(if(abs(dx)>abs(dy))if(dx>0)0 else 2 else if(dy>0)1 else 3)
                    pilot=-1
                }
                if(e.actionMasked!=MotionEvent.ACTION_MOVE && e.actionIndex==index)pilot=-1
            }
        }
    }
    override fun activate(id:Int){
        when(id){
            0->map(level-1)
            1->map(level+1)
            2->begin(false,false)
            3->begin(true,false)
            4->begin(false,true)
            5->audio.effects=!audio.effects
            6->audio.music=!audio.music
            7->pause()
            8->{ready=true;remaining=1.4;change(Page.PLAY)}
            9->map()
            10->begin(g.practice,g.shuffle)
            11->map(open)
        }
        audio.play(Cue.BEGIN)
    }
    private fun update(dt:Double){
        remaining-=dt
        flash-=dt
        error-=dt
        if(remaining>0)return
        if(ready){
            ready=false
            remaining=g.period()
            return
        }
        val previous=g.count
        g.step()
        remaining+=g.period()
        refresh()
        if(g.count!=previous){
            flash=.27
            if(!g.done())audio.play(Cue.EAT)
        }
        if(g.done()){
            if(!g.practice){
                val key=if(g.won())"wins" else "losses"
                val edit=prefs.edit().putInt(key,prefs.getInt(key,0)+1)
                if(g.won() && !g.shuffle){
                    val best="moves$level"
                    edit.putInt("open",maxOf(open,minOf(2,level+1)))
                    edit.putInt(best,minOf(g.moves,prefs.getInt(best,Int.MAX_VALUE)))
                }
                edit.apply()
            }
            audio.play(if(g.won())Cue.WIN else Cue.BUMP)
            Log.i("Orchard","round=$level apples=${g.count} size=${g.size} moves=${g.moves} won=${g.won()} practice=${g.practice}")
            change(Page.END)
        }
    }
    private fun Canvas.apple(x:Float,y:Float,s:Float=1f){
        save()
        translate(x,y)
        scale(s,s)
        dot(0f,5f,11f,0x33262b28)
        panel(-1,-14,3,9,bark,1f)
        dot(-4f,2f,9f,red)
        dot(4f,2f,9f,red)
        dot(-4f,0f,8f,pink)
        dot(4f,0f,8f,pink)
        dot(-6f,-2f,2.4f,cream)
        rotate(-28f)
        panel(1,-11,11,6,green,3f)
        restore()
    }
    private fun Canvas.head(x:Float,y:Float,dir:Int,s:Float=1f){
        save()
        translate(x,y)
        rotate(dir*90f)
        scale(s,s)
        panel(-15,-14,30,30,green,11f)
        panel(-13,-13,27,26,teal,11f)
        panel(6,-9,8,18,mint,4f)
        for(a in -1..1 step 2){
            dot(5f,a*8f,5.5f,cream)
            dot(6f,a*8f,3.4f,black)
            dot(7f,a*8f-1,1f,Color.WHITE)
            dot(-4f,a*10f,2f,pink)
        }
        restore()
    }
    private fun Canvas.tree(x:Float,y:Float){
        panel(x.toInt()-5,y.toInt(),10,16,bark,2f)
        panel(x.toInt()-3,y.toInt()+4,3,10,0xffce7f4b.toInt(),1f)
        dot(x,y-3,12f,bark)
        val blossom=0xffac5074.toInt()
        dot(x-7,y-1,8f,blossom)
        dot(x+7,y-1,8f,blossom)
        dot(x,y-8,9f,blossom)
        dot(x-7,y-4,6f,0xffffacc0.toInt())
        dot(x+7,y-4,6f,0xffffacc0.toInt())
        dot(x,y-10,6f,0xffffacc0.toInt())
        dot(x,y-4,4f,cream)
    }
    private fun Canvas.settings(){
        button(5,if(audio.effects)"SOUND ON" else "SOUND OFF",15,579,160,46,teal,cream,14)
        button(6,if(audio.music)"MUSIC ON" else "MUSIC OFF",185,579,160,46,teal,cream,14)
    }
    private fun Canvas.orchards(){
        label("ORCHARD",180,62,40,cream,heavy)
        label("SNAKE",180,119,54,yellow,heavy)
        panel(15,143,330,135,grass[level],20f)
        for(i in 0..5){
            val x=53f+32*i
            val y=205f+19*sin(i*1.15f)
            dot(x,y+3,21f,green)
            dot(x,y,20f,teal)
            dot(x-3,y-5,6f,mint)
        }
        head(221f,205f,0,1.8f)
        apple(299f,205f,1.7f)
        button(0,"‹",16,303,53,65,teal,cream,29)
        button(1,"›",291,303,53,65,teal,cream,29)
        label(Orchard.TITLE[level],180,330,23,cream,heavy)
        val best=prefs.getInt("moves$level",0)
        label(if(best>0)"Best   $best moves" else "${Orchard.FRUIT[level].size} apples",180,356,16,yellow)
        label(hints[level],180,397,16,cream)
        label("Swipe or tap an arrow to turn.",180,422,16,mint)
        if(level<=open)button(2,"PLAY   /   ORCHARD  0${level+1}",15,446,330,58,yellow,green)
        else button(11,"BACK TO ORCHARD  0${open+1}",15,446,330,58,yellow,green)
        button(3,"SLOW PRACTICE",15,515,160,52,mint,green,14)
        button(4,"SHUFFLE",185,515,160,52,mint,green,14)
        settings()
        contentDescription="Orchard ${level+1}"
    }
    private fun Canvas.field(){
        label(if(g.practice)"Slow practice" else if(g.shuffle)"Shuffle" else Orchard.TITLE[level],105,39,21,cream,heavy)
        label(lengthLabel,66,75,14,mint)
        label(steps,185,75,14,mint)
        apple(214f,31f)
        label(appleLabel,258,40,18,yellow)
        button(7,"Ⅱ",295,12,53,61,teal,cream,22)
        panel(10,98,340,340,bark,11f)
        for(i in 0..80){
            val x=36f+i%9*36
            val y=124f+i/9*36
            panel(x.toInt()-18,y.toInt()-18,36,36,if(i%2==0)grass[level] else light[level],0f)
            // Small grass tufts and fallen petals belong to the board, never a pickup.
            if((i*11+level)%7==2){
                brush.color=0x50649942
                brush.strokeWidth=2f
                drawLine(x-7,y+8,x-10,y+4,brush)
                drawLine(x-7,y+8,x-5,y+3,brush)
                if(level==1)dot(x+8,y-8,2f,cream)
            }
            if(g.post[i])tree(x,y)
        }
        apple(36f+g.apple%9*36,124f+g.apple/9*36,if(flash>0)1.12f else 1f)
        for(i in g.size-1 downTo 0){
            val a=g.body[i]
            val x=36f+a%9*36
            val y=124f+a/9*36
            if(i>0){
                val b=g.body[i-1]
                brush.color=green
                brush.strokeWidth=21f
                drawLine(x,y,36f+b%9*36,124f+b/9*36,brush)
                dot(x,y,if(i==g.size-1)11f else 14f,green)
                dot(x,y-2,if(i==g.size-1)9f else 12f,teal)
                dot(x-3,y-5,3.5f,mint)
            }else head(x,y,g.dir)
        }
        val cell=g.nextCell()
        val danger=g.blocked(cell)
        if(!ready){
            val dir=if(g.queued<0)g.dir else g.queued
            val dx=Orchard.DX[dir]
            val dy=Orchard.DY[dir]
            val x=36f+g.body[0]%9*36+dx*(if(cell<0)19f else 27f)
            val y=124f+g.body[0]/9*36+dy*(if(cell<0)19f else 27f)
            if(danger){
                dot(x,y,9f,red)
                label("!",x.toInt(),y.toInt()+5,15,cream,heavy)
            }else if(cell!=g.apple){
                dot(x,y,3.5f,green)
                dot(x+6*dx,y+6*dy,2f,teal)
            }
        }
        val note=when {
            error>0->"No reversing"
            ready->"Get ready   •   Swipe to steer"
            danger && g.queued<0 ->"Turn now!"
            g.second>0->"Turning   ${arrows[g.queued]}   then   ${arrows[g.second-1]}"
            g.queued>=0->"Turning   ${arrows[g.queued]}"
            flash>0->"Apple collected!"
            else->"Swipe or tap a direction"
        }
        label(note,180,470,17,if(error>0)yellow else cream)
        panel(20,484,320,7,teal,3f)
        panel(20,484,(320*minOf(1.0,remaining/g.period())).toInt(),7,if(danger)red else yellow,3f)
        for(i in 0..3){
            val d=when(i){0->2;1->3;2->1;else->0}
            val active=if(g.queued>=0)g.queued else g.dir
            panel(6+90*i,511,78,102,if(active==d)yellow else teal,16f)
            label(arrows[d],45+i*90,573,35,if(active==d)green else cream,heavy)
        }
        contentDescription=if(ready)"Ready" else cue
    }

    private fun Canvas.summary(){
        val paused=page==Page.PAUSE
        val success=g.won()
        panel(16,67,328,476,cream,22f)
        head(180f,143f,0,2f)
        label(if(paused)"PAUSED" else if(success)"HARVEST!" else "ROUND OVER",180,223,27,green,heavy)
        val moves=if(g.moves==1)"1 move" else "${g.moves} moves"
        label("${g.count} / ${g.goal()} apples    •    $moves",180,265,18,green)
        label(when{
            paused->if(g.queued>=0)"Your planned turns are saved." else "Get ready to turn when you resume."
            !success->g.reason
            g.practice->"Practice complete"
            g.shuffle->"Shuffle complete"
            level==2->"All three orchards cleared"
            else->"Next orchard unlocked"
        },180,298,16,bark,body,300)
        if(paused)button(8,"RESUME",32,326,296,56,green,cream)
        else if(success && !g.practice && !g.shuffle && level<2)button(1,"NEXT ORCHARD",32,326,296,56,green,cream)
        button(10,if(paused)"RESTART" else "PLAY AGAIN",32,396,296,54,yellow,green)
        button(9,"ORCHARDS",32,464,296,54,teal,cream)
        if(paused)settings()
        contentDescription=if(paused)"Paused" else if(success)"Harvest" else "Crash"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        c.drawColor(green)
        if(page==Page.PLAY)update(dt)
        when(page){
            Page.MAP->c.orchards()
            Page.PLAY->c.field()
            else->c.summary()
        }
        return measuring
    }
}
