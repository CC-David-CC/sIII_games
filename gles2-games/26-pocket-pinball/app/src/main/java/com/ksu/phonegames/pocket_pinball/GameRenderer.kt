package com.ksu.phonegames.pocket_pinball

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val night=0xff0e1028.toInt()
private const val navy=0xff23204b.toInt()
private const val indigo=0xff3f3874.toInt()
private const val white=0xfff8f6ff.toInt()
private const val silver=0xffb9caf1.toInt()
private const val gold=0xffffd36a.toInt()
private const val pink=0xffff68a3.toInt()
private const val mint=0xff5efbe1.toInt()
private enum class Page { MENU, TABLE, PAUSE, END }

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private var g=saved?.getSerializable("pin") as? Pin ?: Pin(0,false)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private val table get()=g.table()
    private val best=IntArray(5){prefs.getInt("best${it+1}",0)}
    private val cleared=BooleanArray(5){prefs.getBoolean("clear$it",false)}
    private var practice=saved?.getBoolean("practice")?:false
    private val accent=intArrayOf(mint,pink,0xffae92ff.toInt(),0xff72beff.toInt(),0xffff9369.toInt())
    private val names=arrayOf("1","2","3")
    private val pointers=IntArray(32){-1}
    private val preview=Pin.Preview()
    private var aim=-1
    private var bonus=0f
    private var bonusLabel=""
    private var bonusX=0
    private var bonusY=0
    private var ax=0f
    private var ay=0f
    private var clock=0f
    private var debt=0.0
    private var points=""
    private var hud=""
    private var info=""
    private val trailX=FloatArray(8)
    private val trailY=FloatArray(8)
    private var trail=0
    private val sky=LinearGradient(0f,0f,0f,550f,navy,night,Shader.TileMode.CLAMP)
    override val measuring get()=page==Page.TABLE && (g.state==Pin.LIVE||g.state==Pin.LOCK)
    override fun save(out:Bundle){
        out.putSerializable("pin",g)
        out.putInt("page",page.ordinal)
        out.putBoolean("practice",practice)
    }
    private fun clearInput(){
        pointers.fill(-1)
        aim=-1
        g.clear()
    }
    override fun pause(){
        clearInput()
        if(page==Page.TABLE)show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.TABLE->pause()
            Page.PAUSE->show(Page.TABLE)
            else->show(Page.MENU)
        }
        return true
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        clearInput()
        debt=0.0
        trail=0
        refresh()
        invalidate()
    }
    private fun refresh(){
        val n=Integer.bitCount(g.lit)
        points="${g.score} pts"
        hud=(if(g.practice)"Practice" else "Balls ${g.balls}")+"   /   $n of 3"
        info=when(g.state){
            Pin.READY->if(g.balls==3&&g.score==0)"Light all 3 bumpers. Gold adds 500." else "Lights saved. Launch the next ball."
            Pin.LOCK->"Caught! Tap a target or drag to aim."
            Pin.WON->"All three lights!"
            Pin.LOST->"Out of balls"
            else->"Tap to flip. Hold one side to catch."
        }
        contentDescription=when(page){
            Page.MENU->if(practice)"Practice tables" else "Pocket Pinball"
            Page.PAUSE->"Paused"
            Page.END->if(g.state==Pin.WON)"Clear ${g.stage+1}" else "Out of balls"
            Page.TABLE->when(g.state){
                Pin.READY->"Launch ${g.stage+1}"
                Pin.LOCK->"Caught $n"
                else->"In play $n"
            }
        }
    }
    private fun start(stage:Int){
        g=Pin(stage,practice)
        bonus=0f
        show(Page.TABLE)
    }
    override fun activate(id:Int){
        when(id){
            in 10..14->start(id-10)
            1->pause()
            2->show(Page.TABLE)
            3->start(g.stage)
            4->show(Page.MENU)
            5->{practice=!practice;show(Page.MENU)}
            6->if(g.launch()){
                audio.play(Cue.FLIP)
                show(Page.TABLE)
            }
            7->start(g.stage+1)
            20->{audio.effects=!audio.effects;audio.play(Cue.BUMP)}
            21->audio.music=!audio.music
        }
    }
    private fun aimAt(x:Float,y:Float){
        ax=x
        ay=y
        for(i in 0..3){
            val dx=x-table.x[i]
            val dy=y-table.y[i]
            if(dx*dx+dy*dy<=24*24){
                ax=table.x[i].toFloat()
                ay=table.y[i].toFloat()
                break
            }
        }
        preview.trace(g,ax.toDouble(),ay.toDouble())
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.TABLE)return
        val action=e.actionMasked
        if(action==MotionEvent.ACTION_CANCEL){clearInput();return}
        val id=e.getPointerId(e.actionIndex)
        if(g.state==Pin.LOCK){
            when(action){
                MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->if(aim<0){
                    aim=id
                    aimAt(x,y)
                }
                MotionEvent.ACTION_MOVE->{
                    val p=e.findPointerIndex(aim)
                    if(p>=0)aimAt(e.getX(p)*360/width,e.getY(p)*640/height)
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(id==aim){
                    aimAt(x,y)
                    aim=-1
                    if(g.shoot(ax.toDouble(),ay.toDouble())){
                        audio.play(Cue.FLIP)
                        show(Page.TABLE)
                    }
                }
            }
        }else if(g.state==Pin.LIVE && id in pointers.indices){
            when(action){
                MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                    pointers[id]=if(x<180)0 else 1
                    audio.play(Cue.FLIP)
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->pointers[id]=-1
            }
            for(i in 0..1)g.held[i]=pointers.contains(i)
        }
    }
    private fun advance(dt:Double){
        val oldScore=g.score
        debt+=dt*(if(g.practice).65 else 1.0)
        while(debt>=Pin.DT && g.state==Pin.LIVE){
            val rate=if(g.shots>0&&g.age<108).68 else 1.0
            if(debt<Pin.DT/rate)break
            debt-=Pin.DT/rate
            g.step()
        }
        if(g.events!=0||g.state!=Pin.LIVE){
            val flags=g.events
            if(g.score>oldScore){
                bonus=.6f
                bonusLabel="+"+(g.score-oldScore)
                bonusX=g.x.toInt().coerceIn(55,272)
                bonusY=g.y.toInt().coerceIn(143,417)
            }
            g.events=0
            val end=g.state==Pin.LOST||g.state==Pin.WON
            if(!g.practice&&g.score>best[g.stage]){
                best[g.stage]=g.score
                prefs.edit().putInt("best${g.stage+1}",g.score).apply()
            }
            when{
                g.state==Pin.WON->{
                    audio.play(Cue.CLEAR)
                    if(!g.practice){
                        cleared[g.stage]=true
                        prefs.edit().putBoolean("clear${g.stage}",true).apply()
                    }
                }
                flags and Pin.DRAIN!=0->audio.play(Cue.DRAIN)
                flags and Pin.CATCH!=0->audio.play(Cue.CATCH)
                flags and Pin.GOLD!=0->audio.play(Cue.GOLD)
                flags and Pin.BUMP!=0->audio.play(Cue.BUMP)
            }
            if(end){
                Log.i("Pinball","stage=${g.stage+1} state=${g.state} balls=${g.balls} points=${g.score} shots=${g.shots} flips=${g.hits} gold=${g.gold} practice=${g.practice}")
                show(Page.END)
            }else if(g.state!=Pin.LIVE)show(Page.TABLE)
            else refresh()
        }
        if(g.state==Pin.LIVE){
            val i=trail++%8
            trailX[i]=g.x.toFloat()
            trailY[i]=g.y.toFloat()
        }
    }
    private fun Canvas.space(){
        brush.shader=sky
        brush.alpha=255
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 1..58){
            val x=(i*173%360).toFloat()
            val y=(i*i*47%550).toFloat()
            dot(x,y,if(i%4==0)1.3f else .75f,0x807a92e9.toInt())
        }
    }
    private fun Canvas.line(ax:Float,ay:Float,bx:Float,by:Float,w:Float,color:Int){
        brush.strokeWidth=w
        brush.color=color
        brush.strokeCap=Paint.Cap.ROUND
        drawLine(ax,ay,bx,by,brush)
    }
    private fun Canvas.marble(x:Float,y:Float,r:Float){
        dot(x,y+2,r+1,night)
        dot(x,y,r,silver)
        dot(x+r*.12f,y+r*.22f,r*.71f,indigo)
        dot(x-r*.22f,y-r*.22f,r*.66f,white)
        dot(x+r*.35f,y+r*.45f,r*.18f,mint)
    }
    private fun Canvas.planet(x:Float,y:Float,r:Float,tint:Int){
        dot(x,y,r+8f,0x242caaff)
        dot(x,y,r,tint)
        dot(x+r*.18f,y+r*.1f,r*.85f,indigo)
        line(x-r*1.4f,y+r*.45f,x+r*1.4f,y-r*.45f,5f,night)
        line(x-r*1.4f,y+r*.45f,x+r*1.4f,y-r*.45f,2f,tint)
    }
    private fun Canvas.settings(){
        button(20,if(audio.effects)"Sound on" else "Sound off",16,570,159,50,indigo,white)
        button(21,if(audio.music)"Music on" else "Music off",185,570,159,50,indigo,white)
    }
    private fun Canvas.menu(){
        planet(180f,52f,30f,pink)
        marble(217f,39f,9f)
        label("POCKET PINBALL",180,124,31,white,slant)
        label("Light three bumpers. Catch to aim a shot.",180,150,16,silver)
        for(i in 0..4){
            val cy=193+62*i
            button(i+10,"",16,cy-26,328,52,indigo,white)
            planet(50f,cy.toFloat(),14f,accent[i])
            label(Pin.TABLES[i].name,155,cy+6,19,white,heavy,144)
            label(if(cleared[i])"Clear  ${best[i]}" else "Best  ${best[i]}",281,cy+6,16,accent[i],body,110)
        }
        button(5,if(practice)"Practice on   /   Slow + unlimited" else "Practice off   /   Three balls",16,490,328,55,if(practice)mint else navy,if(practice)night else silver,17)
        settings()
    }
    private val orbitInk=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style=Paint.Style.STROKE
        strokeWidth=1.1f
    }
    private fun Canvas.backglass(tint:Int){
        val rgb=tint and 0xffffff
        // Printed ornament stays dim. Only white-edged rails bounce the ball.
        save()
        clipRect(23,84,304,425)
        rotate(-21f,161f,250f)
        orbitInk.color=0x34000000 or rgb
        for(k in 0..2){
            val r=84f+36*k
            drawOval(161-r,250-r*.62f,161+r,250+r*.62f,orbitInk)
        }
        planet(161f,250f,if(g.stage==3)52f else 40f,0x66000000 or rgb)
        for(k in 0..2){
            val phase=(g.stage*1.4+k*2.1)
            val r=84+36*k
            val x=161f+r*cos(phase).toFloat()
            val y=250f+r*.62f*sin(phase).toFloat()
            dot(x,y,6f,0x66000000 or rgb)
            dot(x+1,y+1,4.5f,navy)
        }
        restore()
        // Inlaid progress lamps repeat the three bumper numbers above the drain.
        for(k in 0..2){
            val x=163+(k-1)*32
            val lit=(g.lit and (1 shl k))!=0
            val lamp=if(lit)gold else 0x55000000 or rgb
            val y=409-abs(1-k)*6
            panel(x-12,y-8,24,16,lamp,6f)
            label(names[k],x,y+5,13,if(lit)night else silver,heavy)
        }
        for(side in -1..1 step 2){
            for(k in 0..2){
                val x=163f+side*(62+k*13)
                val y=398f-k*4
                line(x+side*3,y-6f,x,y,2f,0x66000000 or rgb)
                line(x+side*6,y+3f,x,y,2f,0x66000000 or rgb)
            }
        }
    }
    private fun Canvas.playfield(){
        val tint=accent[g.stage]
        backglass(tint)
        for(i in 0..3){
            val x=table.x[i].toFloat()
            val y=table.y[i].toFloat()
            if(i==3){
                dot(x,y,18f,if(g.gold)indigo else gold)
                dot(x,y,14.5f,night)
                label(if(g.gold)"OK" else "500",x.toInt(),y.toInt()+4,12,if(g.gold)silver else gold)
            }else{
                val lit=(g.lit and (1 shl i))!=0
                val c=if(lit)gold else tint
                if(!lit && g.state==Pin.LOCK){
                    val r=24+2*sin(clock*5+i)
                    for(k in -1..1 step 2){
                        line(x+k*r,y-4f,x+k*r,y+4f,2f,c)
                        line(x-4f,y+k*r,x+4f,y+k*r,2f,c)
                    }
                }
                if(g.flash[i]>0)dot(x,y,18f+g.flash[i]*.37f,0x55fff3ba)
                dot(x,y,18f,c)
                dot(x,y,15f,night)
                dot(x,y,12f,if(lit)gold else indigo)
                dot(x-10f,y-10f,2f,white)
                label(if(lit)"+" else names[i],x.toInt(),y.toInt()+6,17,if(lit)night else white,heavy)
            }
        }
        for(w in table.rails){
            val a=w[0].toFloat()
            val b=w[1].toFloat()
            val c=w[2].toFloat()
            val d=w[3].toFloat()
            line(a,b,c,d,10f,(tint and 0xffffff) or 0x26000000)
            line(a,b,c,d,6f,tint)
            line(a,b,c,d,2f,white)
            dot(a,b,2f,night)
        }
        for(i in 0..7){
            val y=224f+i*35f
            val color=if(g.state==Pin.READY&&i==7-(clock*7).toInt()%8)tint else indigo
            line(318f,y+4,323.5f,y-1,3f,color)
            line(329f,y+4,323.5f,y-1,3f,color)
        }
        for(i in 0..1){
            val a=Pin.PIVOT[i].toFloat()
            val b=Pin.BASE.toFloat()
            val c=g.endX(i).toFloat()
            val d=g.endY(i).toFloat()
            val color=if(g.magnet==i||g.held[i])mint else pink
            line(a,b,c,d,12f,color)
            line(a,b,c,d,5f,indigo)
            dot(a,b,5f,white)
            dot(a,b,3f,night)
            dot(c,d,3f,color)
        }
        if(g.state==Pin.LIVE)for(n in 1..min(8,trail)){
            val i=(trail-n)%8
            dot(trailX[i],trailY[i],6f-.65f*n,0x5594fafa)
        }
        if(g.state==Pin.LOCK){
            dot(g.x.toFloat(),g.y.toFloat(),14f+2*sin(clock*6),0x9963fffa.toInt())
            if(aim>=0 && preview.size>0){
                for(i in 0 until preview.size)
                    dot(preview.x[i].toFloat(),preview.y[i].toFloat(),2f,mint)
                val i=preview.size-1
                val x=preview.x[i].toFloat()
                val y=preview.y[i].toFloat()
                dot(x,y,7f,if(preview.bounced)gold else mint)
                dot(x,y,4f,night)
            }
        }
        if(bonus>0){
            val y=bonusY-21-((.6f-bonus)*33).toInt()
            label(bonusLabel,bonusX+1,y+2,17,night,heavy)
            label(bonusLabel,bonusX,y,17,gold,heavy)
        }
        marble(g.x.toFloat(),g.y.toFloat(),7f)
        label(table.name,82,29,19,tint,heavy,145)
        label(points,212,29,18,white,heavy,112)
        label(hud,138,55,17,silver)
        button(1,"Pause",276,11,73,50,indigo,white)
        label(info,163,533,16,white,body,284)
        when(g.state){
            Pin.READY->button(6,"Launch",14,558,332,65,tint,night,24)
            Pin.LOCK->{
                panel(14,558,332,65,indigo)
                label(when{
                    aim<0->"Lift your thumbs. Aim on the table."
                    preview.size==0->"Drag higher to aim"
                    preview.bounced->"Gold dot marks the first bounce"
                    else->"Release to shoot"
                },180,587,17,mint)
                label("Slide down to the flippers to cancel.",180,609,15,white)
            }
            else->for(i in 0..1){
                val held=g.held[i]
                panel(14+170*i,558,162,65,if(held)mint else indigo)
                label(if(i==0)"LEFT" else "RIGHT",95+170*i,598,23,if(held)night else white,slant)
            }
        }
    }
    private fun Canvas.overlay(){
        val paused=page==Page.PAUSE
        val won=g.state==Pin.WON
        val next=!paused&&won&&g.stage<4
        planet(180f,87f,51f,accent[g.stage])
        marble(232f,70f,16f)
        label(table.name,180,182,21,silver)
        label(if(paused)"Paused" else info,180,233,33,white,slant)
        label(if(g.practice)"Practice   /   $points" else "$points   /   Best ${best[g.stage]}",180,267,18,gold)
        label(when{
            paused->"Hold one flipper to catch the ball."
            !won->"Try a catch, then tap an unlit number."
            g.gold->"Gold ring collected!"
            else->"Aim through gold for 500 bonus points."
        },180,303,16,silver)
        if(paused||next)button(if(paused)2 else 7,if(paused)"Resume" else "Next table",24,343,312,55,mint,night,20)
        button(3,if(paused)"Restart" else "Play again",24,410,312,55,indigo,white)
        button(4,"Table select",24,477,312,55,indigo,white)
        settings()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        clock=(clock+dt.toFloat())%210
        if(page==Page.TABLE)bonus=maxOf(0f,bonus-dt.toFloat())
        if(page==Page.TABLE&&g.state==Pin.LIVE)advance(dt)
        c.space()
        when(page){
            Page.MENU->c.menu()
            Page.TABLE->c.playfield()
            else->c.overlay()
        }
        return measuring
    }
    init{show(if(page==Page.TABLE)Page.PAUSE else page)}
}
