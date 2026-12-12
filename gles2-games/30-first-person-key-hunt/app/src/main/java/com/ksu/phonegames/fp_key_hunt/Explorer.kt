package com.ksu.phonegames.fp_key_hunt

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val deep=0xff152943.toInt()
private const val navy=0xff244362.toInt()
private const val marine=0xff2c5e72.toInt()
private const val ice=0xffbbeaf4.toInt()
private const val white=0xfffff5df.toInt()
private const val gold=0xffffce64.toInt()
private const val cyan=0xff4ed5ff.toInt()
private const val jade=0xff69edba.toInt()
private const val scarlet=0xffe55152.toInt()
private enum class Page { MAP, WALK, PAUSE, RESULT }

internal class Explorer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,private val renderer:GameRenderer,
    private val surface:GLSurfaceView,saved:Bundle?):ArcadeView(context,audio){
    private var g=saved?.getSerializable("vault") as? Vault?:Vault(0,false)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private var guide=saved?.getBoolean("guide")?:false
    private var assist=prefs.getBoolean("faceTravel",true)
    private var opening=saved?.getFloat("opening")?:0f
    private var debt=0.0
    private var clock=0f
    private var queued=-1
    private var left=-1
    private var right=-1
    private var lx=0f
    private var ly=0f
    private var rx=0f
    private var ry=0f
    private var dx=0f
    private var dy=0f
    private var flash=0f
    private var prompt=""
    private var timer=""
    private var second=-1
    private var both=0
    private val room get()=g.room()
    private val best=IntArray(6){prefs.getInt("time$it",0)}
    private val crystals=IntArray(6){prefs.getInt("gem$it",0)}
    private val arrows=arrayOf("↑","→","↓","←")
    private val compass=arrayOf("N","E","S","W")
    private val hint=arrayOf("Step forward","Step right","Step back","Step left")
    private val rows=Array(6){""}
    private val numbers=Array(6){(it+1).toString()}
    override val measuring get()=page==Page.WALK
    override fun save(out:Bundle){
        out.putSerializable("vault",g)
        out.putInt("page",page.ordinal)
        out.putBoolean("guide",guide)
        out.putFloat("opening",opening)
    }
    private fun clearInput(){
        left=-1;right=-1
        dx=0f;dy=0f
        queued=-1
    }
    override fun pause(){
        clearInput()
        if(page==Page.WALK)show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.WALK->pause()
            Page.MAP->return false
            Page.PAUSE->show(Page.WALK)
            Page.RESULT->show(Page.MAP)
        }
        return true
    }
    private fun time(t:Int)="${t/10}.${t%10}s"
    private fun show(p:Page){
        page=p
        clearButtons()
        clearInput()
        flash=0f
        second=-1
        debt=0.0
        if(page==Page.MAP)for(i in rows.indices){
            rows[i]=if(best[i]==0)"Explore" else time(best[i])+if(crystals[i]>0)"   ◆" else ""
        }
        refresh()
        renderer.update(g,opening,clock,measuring)
        surface.requestRender()
        invalidate()
    }
    private fun refresh(){
        contentDescription=when(page){
            Page.MAP->if(guide)"Guided map" else "Key Hunt"
            Page.PAUSE->"Paused|"+(if(assist)"Auto" else "Free")+"|"+compass[g.heading()]
            Page.RESULT->"Escaped ${g.stage+1}|${g.gem}"
            Page.WALK->"Room ${g.stage+1}|${g.key}|${g.gem}|${g.locked}"
        }
    }
    private fun start(stage:Int){
        g=Vault(stage,guide)
        g.assisted=assist
        opening=0f
        both=0
        show(Page.WALK)
    }
    private fun action(id:Int){
        if(g.won)return
        if(g.busy()){queued=id;return}
        when(id){
            in 10..13->g.stride(id-10)
            14->g.turn(-1)
            15->g.turn(1)
        }
    }
    override fun activate(id:Int){
        when(id){
            in 20..25->start(id-20)
            1->pause()
            2->show(Page.WALK)
            3->start(g.stage)
            4->show(Page.MAP)
            5->{guide=!guide;show(Page.MAP)}
            6->start(g.stage+1)
            7->{audio.effects=!audio.effects;audio.play(Cue.KEY)}
            8->audio.music=!audio.music
            9->{
                assist=!assist
                g.assisted=assist
                prefs.edit().putBoolean("faceTravel",assist).apply()
                refresh()
                audio.play(Cue.STEP)
            }
            in 10..15->action(id)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.WALK || g.won)return
        val id=e.getPointerId(e.actionIndex)
        when(e.actionMasked){
            MotionEvent.ACTION_CANCEL->clearInput()
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(y<100||y>=554)return
                if(x<180&&left<0){
                    left=id;lx=x;ly=y
                    g.beginStick()
                    dx=0f;dy=0f
                }else if(x>=180&&right<0){
                    right=id;rx=x;ry=y
                }
            }
            MotionEvent.ACTION_MOVE->for(i in 0 until e.pointerCount){
                val a=e.getX(i)*360/width
                val b=e.getY(i)*640/height
                when(e.getPointerId(i)){
                    left->{
                        val scale=max(39f,hypot(a-lx,b-ly))
                        dx=(a-lx)/scale
                        dy=(ly-b)/scale
                    }
                    right->{g.look((a-rx)*.013);rx=a;ry=b}
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->when(id){
                left->{left=-1;dx=0f;dy=0f}
                right->right=-1
            }
        }
    }
    private fun notify(text:String,cue:Cue){
        audio.play(cue)
        prompt=text
        flash=1.6f
    }
    private fun advance(dt:Double){
        clock=(clock+dt.toFloat())%360f
        flash=max(0f,flash-dt.toFloat())
        if(g.won){
            opening=min(1f,opening+dt.toFloat())
            if(opening>=1f)show(Page.RESULT)
            return
        }
        debt+=dt
        if(left>=0&&right>=0)both++
        while(debt>=Vault.DT&&!g.won){
            if(queued>=0&&!g.busy()){
                val next=queued
                queued=-1
                action(next)
            }
            g.tick(dx.toDouble(),dy.toDouble(),right>=0)
            debt-=Vault.DT
        }
        if(second!=g.elapsed.toInt()){
            second=g.elapsed.toInt()
            timer=if(guide)"Guided" else "${second}s"
        }
        val event=g.events
        if(event==0)return
        g.events=0
        when{
            g.won->{
                clearInput()
                notify("Door open!",Cue.ESCAPE)
                val t=ceil(g.elapsed*10).toInt()
                if(!guide){
                    val i=g.stage
                    if(best[i]==0||t<best[i])best[i]=t
                    if(g.gem&&(crystals[i]==0||t<crystals[i]))crystals[i]=t
                    prefs.edit().putInt("time$i",best[i]).putInt("gem$i",crystals[i]).apply()
                }
                Log.i("KeyHunt","stage=${g.stage+1} seconds=${time(t)} crystal=${g.gem} guide=$guide dualFrames=$both faceTravel=$assist")
            }
            event and Vault.KEY!=0->notify("Brass key found! Go to the red gate.",Cue.KEY)
            event and Vault.CRYSTAL!=0->notify("Blue crystal collected!",Cue.CRYSTAL)
            event and Vault.LOCKED!=0->notify("Locked. Find the gold key.",Cue.LOCK)
            event and Vault.BLOCK!=0->notify("Solid wall. Try a side step.",Cue.LOCK)
            event and Vault.STEP!=0->audio.play(Cue.STEP)
        }
        if(event!=Vault.STEP)refresh()
    }
    private fun Canvas.steering(top:Int){
        button(9,if(assist)"Auto turn   /   Face each move" else "Free look   /   Walk and strafe",
            15,top,330,50,if(assist)jade else navy,if(assist)deep else white,17)
    }
    private fun Canvas.settings(){
        button(7,if(audio.effects)"Sound on" else "Sound off",14,570,159,52,marine,white)
        button(8,if(audio.music)"Music on" else "Music off",185,570,159,52,marine,white)
    }
    private fun Canvas.key(){
        panel(-2,-5,7,40,gold,2f)
        panel(0,16,11,5,gold)
        panel(0,28,16,7,gold)
        dot(0f,-13f,19f,gold)
        dot(0f,-13f,12f,deep)
        dot(-10f,-24f,2.7f,white)
    }
    private fun Canvas.logo(){
        dot(180f,50f,41f,navy)
        save()
        translate(180f,50f)
        rotate(35f)
        key()
        restore()
    }
    private fun Canvas.menu(){
        drawColor(deep)
        logo()
        label("KEY HUNT",180,123,32,gold,heavy)
        label("Find the key. Reach the red gate.",180,147,16,white)
        for(i in rows.indices){
            val a=15+i%2*170
            val b=164+i/2*72
            button(20+i,"",a,b,160,64,navy,white)
            panel(a+8,b+9,5,46,Vault.ROOMS[i].color or -0x1000000)
            label(Vault.ROOMS[i].name,a+85,b+26,17,white,heavy,139)
            label(rows[i],a+85,b+48,16,if(crystals[i]>0)cyan else ice)
        }
        label("Blue crystals reward side trips.",180,392,16,cyan)
        steering(400)
        button(5,if(guide)"Guide on   /   Practice" else "Guide off   /   Timed",15,458,330,60,if(guide)jade else marine,if(guide)deep else white,19)
        label("Guide mode lights your route and next step.",180,545,15,ice)
        settings()
    }
    private fun Canvas.minimap(){
        panel(245,7,108,108,deep)
        for(i in 0..143){
            val a=251+i%12*8
            val b=13+i/12*8
            when(room.cells[i]){
                '#'->panel(a,b,8,8,0xff927568.toInt(),.5f)
                'L'->panel(a,b,8,8,room.color or -0x1000000,1f)
                'D'->panel(a,b,8,8,if(g.won)jade else scarlet,1f)
                'K'->if(!g.key)dot(a+4f,b+4f,3.8f,gold)
                '*'->if(!g.gem)dot(a+4f,b+4f,3.8f,cyan)
            }
        }
        if(guide){
            // Draw the same shortest path the highlighted step button follows.
            val cost=if(g.key)room.toDoor else room.toKey
            var tile=g.tile()
            while(cost[tile]>1 && cost[tile]<999){
                var next=tile
                for(delta in Vault.DIR)if(cost[tile+delta]<cost[tile]){
                    next=tile+delta
                    break
                }
                if(next==tile)break
                tile=next
                dot(255f+(tile%12)*8,17f+(tile/12)*8,1.6f,jade)
            }
        }
        val a=251+g.x.toFloat()*8
        val b=13+g.z.toFloat()*8
        dot(a,b,4.8f,deep)
        dot(a,b,3.7f,white)
        save()
        translate(a,b)
        rotate(Math.toDegrees(g.angle).toFloat())
        brush.strokeWidth=2f
        brush.color=white
        drawLine(0f,0f,0f,-10f,brush)
        drawLine(0f,-10f,-3f,-6f,brush)
        drawLine(0f,-10f,3f,-6f,brush)
        restore()
    }
    private fun Canvas.walk(){
        panel(0,0,360,100,deep,0f)
        panel(0,505,360,135,deep,0f)
        label(room.name,121,28,22,white,heavy,237)
        label(if(g.key)"Reach the red gate" else "Find the gold key",121,53,16,gold)
        label(timer,41,82,15,ice)
        label(if(g.gem)"Crystal ✓" else "Crystal ◆",121,82,15,cyan)
        label(compass[g.heading()],205,82,17,jade,heavy)
        minimap()
        button(1,"Pause",10,110,76,46,navy,white,15)
        if(left>=0){
            dot(lx,ly,40f,0x88233850.toInt())
            dot(lx+dx*34,ly-dy*34,14f,white)
        }
        if(right>=0)dot(rx,ry,15f,0x99ffce64.toInt())
        panel(13,458,155,34,0xa1152943.toInt())
        panel(192,458,155,34,0xa1152943.toInt())
        label(if(assist)"Move + turn" else "Walk + strafe",90,480,16,white)
        label("Drag to look",270,480,16,white)
        val direction=if(guide)g.hint() else -1
        label(when{
            flash>0->prompt
            g.locked->"Locked. Find the gold key."
            direction>=0->hint[direction]
            guide&&!g.key&&g.tile()==room.key->"Move to the middle of the key tile."
            else->if(assist)"Left side walks and turns. Arrows step." else "Left side walks. Right side turns."
        },180,536,16,if(flash>0)gold else white)
        button(14,"Turn L",8,555,62,62,marine,white,15)
        button(15,"Turn R",290,555,62,62,marine,white,15)
        for(i in 0..3){
            val column=when(i){0->1;1->3;2->2;else->0}
            button(10+i,arrows[i],75+column*54,555,49,62,if(direction==i)gold else ice,deep,24)
        }
    }
    private fun Canvas.overlay(){
        drawColor(deep)
        logo()
        val result=page==Page.RESULT
        label(room.name,180,141,23,white)
        label(if(result)"Gate opened!" else "Paused",180,194,33,gold,heavy)
        label(if(guide)"Guided practice" else time(ceil(g.elapsed*10).toInt())+"   /   Best "+if(best[g.stage]>0)time(best[g.stage]) else "—",180,232,19,white)
        if(result)label(if(g.gem)"Crystal secured" else "Find the optional blue crystal",180,270,17,cyan)
        else steering(252)
        if(!result)button(2,"Resume",20,318,320,58,jade,deep,20)
        else if(g.stage<5)button(6,"Next room",20,318,320,58,jade,deep,20)
        button(3,"Restart",20,389,320,58,navy,white)
        button(4,"Room map",20,460,320,58,navy,white)
        settings()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(measuring)advance(dt)
        when(page){
            Page.MAP->c.menu()
            Page.WALK->{
                renderer.update(g,opening,clock,true)
                surface.requestRender()
                c.walk()
            }
            else->c.overlay()
        }
        return measuring
    }
    init{g.assisted=assist;show(if(page==Page.WALK)Page.PAUSE else page)}
}
