package com.ksu.phonegames.lantern_dungeon

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private val ink=0xff101224.toInt()
    private val wall=0xff414163.toInt()
    private val night=0xff232342.toInt()
    private val gold=0xffffc353.toInt()
    private val rose=0xffff7884.toInt()
    private val ice=0xff83f4ea.toInt()
    private val milk=0xfffff6da.toInt()
    private val names=arrayOf("Ember gate","Quiet bell","Salt cellar","Glass garden","Cinder hall","Last light")
    private var level=saved?.getInt("level")?:prefs.getInt("level",0)
    private var g=saved?.getSerializable("crypt") as? Crypt?:Crypt(level,false)
    private val trail=saved?.getBooleanArray("trail")?.takeIf{it.size==121} ?: BooleanArray(121)
    private val steps=arrayOf("↑","→","↓","←","Wait")
    private var page=when(saved?.getInt("page")){1,2->2;3->3;else->0}
    private var time=0.0
    private var flash=0.0
    private var finger=-1
    private var sx=0f
    private var sy=0f
    private var result=0
    private var description=""
    override val measuring get()=page==1
    private fun show(p:Int){
        page=p
        finger=-1
        clearButtons()
        description=when(page){
            0->"Lantern Dungeon"
            2->"Paused"
            3->if(g.won)"Escaped" else "Lost"
            else->"Turn "+g.turns+" "+g.hint
        }
        contentDescription=description
    }
    init {show(page)}
    private fun start(practice:Boolean){
        g=Crypt(level,practice)
        trail.fill(false)
        flash=0.0
        prefs.edit().putInt("level",level).apply()
        show(1)
    }
    private fun move(d:Int){
        val old=g.player
        result=g.move(d)
        if(g.player!=old)trail[old]=true
        flash=.3
        audio.play(when(result){0->Cue.BUMP;2->Cue.GLOW;3->Cue.STING;4->Cue.GATE;else->Cue.FOOT})
        if(g.won || g.lives==0){
            if(g.won && !g.practice){
                val best=minOf(g.turns,prefs.getInt("best"+level,999999))
                prefs.edit().putInt("best"+level,best)
                    .putBoolean("gem"+level,g.treasure || prefs.getBoolean("gem"+level,false)).apply()
            }
            Log.i("Crypt","stage="+g.seed+" turns="+g.turns+" lives="+g.lives+" crystal="+g.treasure+" practice="+g.practice+" won="+g.won)
            show(3)
        }else show(1)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=1)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{sx=x;sy=y;finger=e.getPointerId(0)}
            MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->finger=-1
            MotionEvent.ACTION_UP->if(finger==e.getPointerId(0)){
                finger=-1
                val dx=x-sx
                val dy=y-sy
                if(max(abs(dx),abs(dy))>=22)move(if(abs(dx)>abs(dy))if(dx>0)1 else 3 else if(dy>0)2 else 0)
            }
        }
    }
    override fun activate(id:Int){
        when(id){
            in 0..4->if(page==1)move(id)
            5->pause()
            6->show(1)
            7->start(g.practice)
            8->show(0)
            9->start(false)
            10->start(true)
            11->audio.effects=!audio.effects
            12->audio.music=!audio.music
            13->{level=(level+1)%6;start(g.practice)}
            in 20..25->{level=id-20;g=Crypt(level,false)}
        }
    }
    override fun save(out:Bundle){
        out.putSerializable("crypt",g)
        out.putBooleanArray("trail",trail.clone())
        out.putInt("page",page)
        out.putInt("level",level)
    }
    override fun pause(){if(page==1)show(2)}
    override fun back():Boolean{
        if(page==0)return false
        if(page==1)pause() else show(0)
        invalidate()
        return true
    }
    private fun Canvas.explorer(x:Int,y:Int){
        val flick=(sin(time*7)*2).toFloat()
        val direction=if(page==0)2 else g.facing
        val side=when(direction){1->1;3->-1;else->0}
        val lampX=x+if(side<0)-10 else 10
        dot(lampX.toFloat(),y-3f,19f+flick,0x22ffca58)
        panel(x-9,y+6,7,8,ink,2f)
        panel(x+1,y+6,7,8,ink,2f)
        panel(x-9,y,17,11,0xffcb6639.toInt(),3f)
        dot(x.toFloat(),y-4f,11f,gold)
        if(direction==0){
            panel(x-5,y+1,11,9,ink,2f)
            panel(x-3,y+2,7,5,0xffb9653b.toInt(),2f)
        }else{
            val face=x+side*5
            panel(face-8,y-8,16,11,ink,6f)
            if(side==0)dot(face-4f,y-3f,1.6f,milk)
            dot(face+(if(side==0)4f else side*3f),y-3f,1.6f,milk)
        }
        panel(lampX-4,y,9,12,ink,3f)
        panel(lampX-2,y+2,5,7,gold,2f)
    }
    private fun Canvas.ghost(x:Int,y:Int){
        val h=y+(sin(time*5)*1.8).toInt()
        dot(x.toFloat(),h.toFloat(),15f,0x4483f4ea)
        panel(x-10,h-10,20,18,ice)
        for(j in -1..1)dot(x+6f*j,h+6f,4f,ice)
        for(j in -1..1 step 2)panel(x+j*4-2,h-4,4,7,ink)
    }
    private fun Canvas.board(){
        for(i in 0..120){
            if(!g.seen[i])continue
            val x=i%11*31+25
            val y=i/11*31+104
            val lit=g.lit(i)
            if(g.floor[i]){
                panel(x-15,y-15,30,30,if(lit)0xff705044.toInt() else 0xff56434a.toInt(),4f)
                panel(x-12,y-12,13,2,0x17ffffff)
                // Keep a visible breadcrumb after the lamp has moved on.
                if(trail[i] && i!=g.player){
                    dot(x-9f,y+10f,2.5f,if(lit)gold else 0xffb28a62.toInt())
                    dot(x-5f,y+7f,1.6f,if(lit)gold else 0xffb28a62.toInt())
                }
                if(lit){
                    val d=abs(i%11-g.player%11)+abs(i/11-g.player/11)
                    if(d<=2)panel(x-15,y-15,30,30,((3-d)*14 shl 24) or 0xffc353,4f)
                }
                when(i){
                    g.exit->{
                        for(j in 0..2)panel(x-11,y+6-j*8,22-j*4,6,milk,1f)
                        if(!g.hasKey)panel(x+3,y-11,10,12,gold,2f)
                    }
                    g.key->if(!g.hasKey){
                        dot(x-5f,y-4f,7f,gold)
                        dot(x-5f,y-4f,3f,ink)
                        panel(x-1,y-6,14,5,gold)
                        panel(x+8,y-4,5,9,gold)
                    }
                    g.heart->if(!g.healed)label("♥",x,y+8,23,rose)
                    g.relic->if(!g.treasure){
                        save()
                        rotate(45f,x.toFloat(),y.toFloat())
                        panel(x-8,y-8,16,16,ice,3f)
                        panel(x-5,y-5,6,6,milk,2f)
                        restore()
                    }
                }
                if(lit && g.danger(i,g.turns))ghost(x,y)
                if(g.player==i)explorer(x,y)
                if(lit && g.danger(i,g.turns+1)){
                    panel(x-13,y+9,26,5,rose)
                    dot(x+9f,y-9f,7f,rose)
                    label("!",x+9,y-5,13,ink,heavy)
                }
            }else{
                panel(x-15,y-15,30,30,if(lit)wall else night,3f)
                panel(x-14,y-14,28,7,0x24ffffff,2f)
                panel(x-15,y,30,3,ink,0f)
                panel(x+3,y,3,15,ink,0f)
            }
            if(!lit)panel(x-15,y-15,30,30,0x66101224,3f)
        }
    }
    private fun Canvas.menu(){
        explorer(40,43)
        label("Lantern Dungeon",187,53,28,milk,heavy,246)
        ghost(321,44)
        label("Swipe or use arrows to explore",180,91,18,gold)
        label("Find the key, then the stairs. Collect crystals.",180,115,16,milk)
        for(i in 0..5){
            val best=prefs.getInt("best"+i,0)
            val badge=if(prefs.getBoolean("gem"+i,false))"  ◆" else ""
            val record=if(best==0)"—" else "$best turns"
            val text="#"+Crypt.SEEDS[i]+"    "+names[i]+"     "+record+badge
            button(i+20,text,16,135+52*i,328,46,if(level==i)gold else night,if(level==i)ink else milk,17)
        }
        label("Practice protects you from ghost damage",180,473,16,ice)
        button(9,"Explore",16,491,158,60,ice,ink,20)
        button(10,"Practice",186,491,158,60,wall,milk,19)
        button(11,"Sound "+if(audio.effects)"on" else "off",16,569,158,52,night,milk)
        button(12,"Music "+if(audio.music)"on" else "off",186,569,158,52,night,milk)
    }
    private fun Canvas.play(){
        label((if(g.practice)"Practice " else "")+"#"+g.seed+"    Turn "+g.turns,132,32,20,milk,heavy,244)
        label("♥  "+g.lives+"      Key "+if(g.hasKey)"✓" else "—",85,65,18,gold)
        label(if(g.treasure)"◆ Yes" else "◆ —",209,65,18,ice)
        button(5,"Pause",266,13,83,54,wall,milk)
        board()
        label(g.hint,180,459,17,if(flash>0 && result==3)rose else gold)
        label("!  Ghost lands here next turn",180,485,16,rose)
        for(i in steps.indices){
            val x=when(i){0,2->137;3->44;else->230}
            val y=if(i==0 || i==4)501 else 566
            val next=g.next(g.player,i)
            val danger=next>=0 && g.danger(next,g.turns+1)
            val bg=when{danger->rose;next<0 || i==4->night;else->wall}
            val fg=when{danger->ink;next<0->0xff9092ae.toInt();i==4->ice;else->milk}
            button(i,steps[i],x,y,86,55,bg,fg,if(i==4)17 else 28)
            if(danger)label("!",x+74,y+18,15,ink,heavy)
        }
    }
    private fun Canvas.report(){
        board()
        panel(0,0,360,640,0xbd101224.toInt(),0f)
        panel(15,117,330,411,night,28f)
        val paused=page==2
        label(if(paused)"Paused" else if(g.won)"Escaped!" else "Out of hearts",180,184,30,gold,heavy)
        label(names[level]+"   •   "+g.turns+" turns",180,222,20,milk)
        label(when{
            paused->"Wait to let a ghost pass"
            !g.won->"Avoid the marked tile, even when waiting"
            g.practice->"Practice • no record saved"
            g.treasure->"Crystal recovered"
            else->"Try again for the crystal"
        },180,265,16,ice,body,310)
        val next=g.won && level<5
        button(if(paused)6 else if(next)13 else 7,if(paused)"Resume" else if(next)"Next floor" else "Retry",36,302,288,60,ice,ink,20)
        if(paused || next)button(7,"Restart floor",36,375,288,55,wall,milk)
        button(8,"Floor menu",36,444,288,55,wall,milk)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        time+=dt
        flash-=dt
        c.drawColor(ink)
        when(page){
            0->c.menu()
            1->c.play()
            else->c.report()
        }
        return page<=1
    }
}
