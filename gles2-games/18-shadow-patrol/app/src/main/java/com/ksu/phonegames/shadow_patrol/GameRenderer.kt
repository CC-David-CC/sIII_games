package com.ksu.phonegames.shadow_patrol

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val ink=0xff11162c.toInt()
private const val plum=0xff342f59.toInt()
private const val slate=0xff444975.toInt()
private const val ice=0xffcad6f8.toInt()
private const val snow=0xfffff5dd.toInt()
private const val mint=0xff73ffe0.toInt()
private const val gold=0xffffcf69.toInt()
private const val coral=0xffff7377.toInt()
private const val teal=0xff207577.toInt()
private enum class Page { MENU, PLAY, PAUSE, ALARM, RESULT }

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private var g=saved?.getSerializable("gallery") as? Gallery ?: Gallery(0,false)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private var preview=false
    private var clock=0f
    private var step=0f
    private var prev=g.position
    private var finger=-1
    private var down=-1
    private var note=""
    private var noteTime=0f
    private var status=""
    private var record=""
    private val room get()=g.room()
    private val fans=Array(3){Path()}
    private val alarmRay=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        strokeWidth=3f
        strokeCap=Paint.Cap.ROUND
        color=gold
    }
    private val sky=LinearGradient(0f,0f,0f,640f,ink,plum,Shader.TileMode.CLAMP)
    private val best=IntArray(6){prefs.getInt("turns$it",0)}
    private val stamps=IntArray(6){prefs.getInt("stamp$it",0)}
    private val rows=Array(6){""}
    private val index=Array(6){(it+1).toString()}
    override val measuring get()=page==Page.PLAY
    private var facing=saved?.getInt("facing",2)?:2
    override fun save(out:Bundle){
        out.putInt("facing",facing)
        out.putSerializable("gallery",g)
        out.putInt("page",page.ordinal)
    }
    override fun pause(){
        finger=-1
        if(page==Page.PLAY)show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            else->show(Page.MENU)
        }
        return true
    }
    private fun start(level:Int,practice:Boolean){
        facing=2
        g=Gallery(level,practice)
        show(Page.PLAY)
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        finger=-1
        step=0f
        noteTime=0f
        preview=false
        if(p==Page.MENU)for(i in rows.indices){
            rows[i]=if(best[i]==0)"Uncharted" else "Best "+best[i]+if(stamps[i]==0)"  ·  No seal" else "  ·  Seal "+stamps[i]
        }
        refresh()
        invalidate()
    }
    private val phase get()=when{
        preview->g.turn+1
        g.state==Gallery.LIT->g.turn-1
        else->g.turn
    }
    private fun x(i:Int)=42+46*(i%7)
    private fun y(i:Int)=149+46*(i/7)
    private fun refresh(){
        contentDescription=when(page){
            Page.MENU->"Shadow Patrol"
            Page.PAUSE->"Paused"
            Page.PLAY->if(preview)"Forecast" else "Room ${g.stage+1}|${g.turn}|${g.seal}"
            Page.ALARM->if(g.state==Gallery.LIT)"Lit" else "Swept"
            Page.RESULT->"Escaped|${g.turn}|${g.seal}"
        }
        status=(if(g.practice)"Practice" else "Room ${g.stage+1}")+"   /   Turn ${g.turn}"
        record=if(g.practice)"Practice run" else "Best "+best[g.stage]+if(stamps[g.stage]>0)"   /   Seal "+stamps[g.stage] else ""
        // Reuse the clipped fan between moves. The preview uses the next phase
        // of the same patrol, without changing the board or advancing time.
        for((i,s) in room.guards.withIndex()){
            val origin=s.pos(phase)
            val dir=s.face(phase)
            val angle=atan2((dir/7).toDouble(),(dir%7).toDouble())
            val cx=x(origin).toFloat()
            val cy=y(origin).toFloat()
            val fan=fans[i]
            fan.rewind()
            fan.moveTo(cx,cy)
            for(k in -70..70){
                val a=angle+Math.toRadians(.5*k)
                val dx=cos(a)
                val dy=sin(a)
                val length=46*room.cast(origin,dx,dy)
                fan.lineTo(cx+(dx*length).toFloat(),cy+(dy*length).toFloat())
            }
            fan.close()
        }
    }
    private fun hint(text:String){
        note=text
        noteTime=1.35f
    }
    private fun turn(delta:Int){
        facing=when(delta){1->1;-1->3;7->2;-7->0;else->facing}
    }
    private fun move(tile:Int){
        if(page!=Page.PLAY || preview)return
        prev=g.position
        val had=g.seal
        if(!g.move(tile)){
            hint(if(tile in 0..48 && room.solid[tile])"Solid cover. Go around." else "Move one square, up, down or sideways.")
            return
        }
        noteTime=0f
        turn(g.position-prev)
        if(g.state!=Gallery.LIVE)Log.i("Patrol","stage=${g.stage+1} turns=${g.turn} seal=${g.seal} state=${g.state} practice=${g.practice}")
        when(g.state){
            Gallery.ESCAPED->{
                if(!g.practice){
                    val i=g.stage
                    if(best[i]==0 || best[i]>g.turn)best[i]=g.turn
                    if(g.seal && (stamps[i]==0 || stamps[i]>g.turn))stamps[i]=g.turn
                    prefs.edit().putInt("turns$i",best[i]).putInt("stamp$i",stamps[i]).apply()
                }
                audio.play(Cue.ESCAPE)
                show(Page.RESULT)
            }
            Gallery.LIVE->{
                step=.14f
                if(!had && g.seal){
                    audio.play(Cue.SEAL)
                    hint("Seal collected! Reach the arch.")
                }else if(prev==tile){
                    audio.play(Cue.WAIT)
                    hint("Waited one turn.")
                }else audio.play(Cue.FOOT)
                refresh()
            }
            else->{
                audio.play(Cue.DANGER)
                show(Page.ALARM)
            }
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        val t=if(x>=19 && x<341 && y>=126 && y<448)((x-19)/46).toInt()+7*((y-126)/46).toInt() else -1
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                down=t
                finger=e.getPointerId(0)
            }
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL->finger=-1
            MotionEvent.ACTION_UP->{
                if(finger==e.getPointerId(0) && t>=0 && t==down)move(t)
                finger=-1
            }
        }
    }
    override fun activate(id:Int){
        finger=-1
        when(id){
            in 10..15->start(id-10,false)
            1->show(Page.PAUSE)
            2->show(Page.PLAY)
            3->start(g.stage,g.practice)
            4->show(Page.MENU)
            5->start(g.stage,!g.practice)
            6->move(g.position)
            7->{preview=!preview;step=0f;noteTime=0f;refresh()}
            8->{
                val old=g.position
                if(g.undo()){turn(g.position-old);show(Page.PLAY)} else hint("No earlier turn.")
            }
            9->start(g.stage+1,g.practice)
            20->{audio.effects=!audio.effects;audio.play(Cue.SEAL)}
            21->audio.music=!audio.music
        }
    }

    // Painted sprites share a 46-unit tile with the board and hit tests.
    private fun Canvas.owl(dir:Int){
        dot(0f,1f,17f,ink)
        panel(-15,-12,30,27,0xff864875.toInt(),12f)
        for(side in -1..1 step 2){
            val sx=side*9
            dot(sx.toFloat(),-11f,6f,ink)
            dot(sx.toFloat(),-11f,4f,coral)
            dot(side*6f,-2f,7f,plum)
            dot(side*6f,-2f,4.5f,gold)
            dot(side*6f+dir%7*1.5f,-2f+dir/7*1.5f,2f,ink)
            dot(side*14f,7f,4.5f,0xffb5698f.toInt())
        }
        dot(0f,5f,2.6f,gold)
        save()
        rotate(atan2((dir/7).toFloat(),(dir%7).toFloat())*57.29578f)
        brush.strokeWidth=3.4f
        brush.color=snow
        drawLine(16f,-5f,21f,0f,brush)
        drawLine(16f,5f,21f,0f,brush)
        restore()
    }
    private fun Canvas.courier(dir:Int=2){
        save()
        if(dir==3)scale(-1f,1f)
        panel(-11,1,22,17,ink,6f)
        panel(-9,0,18,15,teal,5f)
        dot(0f,-4f,15f,ink)
        dot(0f,-4f,13f,mint)
        dot(0f,-2f,11f,teal)
        if(dir==0){
            panel(-7,0,14,14,ink,4f)
            panel(-5,2,10,6,mint,2f)
        }else{
            panel(if(dir==2)-10 else -5,-7,20,13,ink,7f)
            if(dir==2)dot(-3f,-1f,1.7f,snow)
            dot(if(dir==2)4f else 9f,-1f,1.7f,snow)
        }
        panel(-11,7,21,4,gold)
        dot(14f,9f,9f,0x44ffcd66)
        panel(10,2,9,14,ink,3f)
        panel(11,5,7,9,gold,2f)
        dot(14f,9f,2.3f,snow)
        restore()
    }
    private fun Canvas.seal(){
        dot(0f,0f,17f,0x44ffb547)
        dot(0f,0f,12f,ink)
        dot(0f,0f,10f,gold)
        dot(0f,0f,7f,0xffb46936.toInt())
        save()
        rotate(45f)
        panel(-4,-4,8,8,gold,1f)
        restore()
    }
    private fun Canvas.scene(){
        brush.shader=sky
        brush.alpha=255
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 1..43)dot(i*157%360f,i*i*7%640f,if(i%3==0)1.25f else .7f,0x739dbffa)
    }
    private fun Canvas.audioButtons(){
        button(20,if(audio.effects)"Sound on" else "Sound off",16,569,159,52,slate,snow)
        button(21,if(audio.music)"Music on" else "Music off",185,569,159,52,slate,snow)
    }
    private fun Canvas.menu(){
        dot(180f,46f,30f,gold)
        dot(190f,39f,27f,ink)
        save()
        translate(176f,53f)
        scale(1.55f,1.55f)
        owl(1)
        restore()
        label("SHADOW PATROL",180,113,32,snow,heavy)
        label("Slip past the owls. Reach the mint arch.",180,138,16,ice)
        for(i in rows.indices){
            val cy=182+i*60
            button(10+i,"",16,cy-26,328,52,if(best[i]>0)teal else slate,ice)
            dot(43f,cy.toFloat(),17f,ink)
            label(index[i],43,cy+6,18,gold,heavy)
            label(Gallery.ROOMS[i].name,128,cy+6,18,snow,heavy,128)
            label(rows[i],266,cy+5,15,if(stamps[i]>0)gold else ice,body,137)
        }
        label("Take a gold seal for an extra challenge.",180,537,16,gold)
        audioButtons()
    }
    private fun Canvas.block(pillar:Boolean){
        panel(-23,-23,46,46,ink,1f)
        if(pillar){
            panel(-21,-20,42,41,0xff815a5f.toInt(),4f)
            panel(-20,-17,40,35,0xffecac77.toInt(),4f)
            dot(0f,0f,17f,0xffb67060.toInt())
            dot(0f,-3f,16f,gold)
            dot(0f,-3f,12f,0xffa95652.toInt())
            dot(0f,-3f,9f,0xffe99064.toInt())
            dot(-3f,-6f,4f,snow)
        }else{
            panel(-21,-21,42,41,0xff524774.toInt(),3f)
            panel(-21,-21,42,34,0xff9887bd.toInt(),3f)
            panel(-18,-18,36,28,0xff746898.toInt(),3f)
            panel(-17,-18,32,2,ice)
            for(i in -1..1)panel(i*9-2,-10,4,14,plum)
        }
    }
    private fun Canvas.board(){
        val pulse=sin(clock*4f)
        panel(12,119,336,336,slate)
        panel(15,122,330,330,ink)
        for(i in 0..48){
            val a=x(i)
            val b=y(i)
            panel(a-22,b-22,44,44,if(i%2==0)0xff30375e.toInt() else 0xff282f51.toInt(),3f)
            if(room.solid[i]){
                save()
                translate(a.toFloat(),b.toFloat())
                block(room.tiles[i]=='P')
                restore()
            }
        }
        val gate=x(room.exit)
        val base=y(room.exit)
        panel(gate-15,base-20,30,40,mint,14f)
        panel(gate-11,base-16,22,36,teal,10f)
        panel(gate-16,base+14,32,5,mint)
        label("OUT",gate,base+5,12,snow)
        if(!g.seal){
            save()
            translate(x(room.seal).toFloat(),y(room.seal)+pulse*2f)
            seal()
            restore()
        }
        brush.color=if(preview)0x66ffb540 else 0x77ff4f5a
        for(i in room.guards.indices)drawPath(fans[i],brush)
        for(i in 0..48){
            if(room.solid[i])continue
            val a=x(i)
            val b=y(i)
            if(room.dangerous(i,phase)){
                dot(a+14f,b-14f,5f,ink)
                dot(a+14f,b-14f,3.5f,if(preview)gold else coral)
            }else if(!preview && page==Page.PLAY){
                if(room.dangerous(i,phase+1)){
                    dot(a+13f,b-12f,8f,ink)
                    label("!",a+13,b-7,15,gold,heavy)
                }else if(g.valid(i) && i!=g.position){
                    panel(a-11,b+16,22,4,mint)
                }
            }
        }
        for(s in room.guards){
            // Explain a catch by tracing only guards that actually sighted
            // this square in the phase responsible for the alarm.
            val owl=s.pos(phase)
            if(page==Page.ALARM && room.lit(owl,s.face(phase),g.position)){
                drawLine(x(owl).toFloat(),y(owl).toFloat(),
                    x(g.position).toFloat(),y(g.position).toFloat(),alarmRay)
                dot(x(owl).toFloat(),y(owl).toFloat(),21f,0x80ffcb62.toInt())
            }
            val i=owl
            save()
            translate(x(i).toFloat(),y(i)+pulse)
            owl(s.face(phase))
            restore()
        }
        val pos=g.position
        val progress=(step/.14f).coerceIn(0f,1f)
        save()
        translate(x(pos)+(x(prev)-x(pos))*progress,y(pos)+(y(prev)-y(pos))*progress)
        if(page==Page.ALARM){
            dot(0f,0f,18f,coral)
            label("X",0,9,27,ink,heavy)
        }else if(preview) {
            // A mint underline marks position. Its end caps warn that
            // staying here will bring down the next patrol.
            panel(-19,16,38,5,mint)
            if(room.dangerous(pos,phase))for(k in -1..1 step 2)
                dot(k*16f,18f,4f,coral)
        }else{
            dot(0f,10f,14f+2f*pulse,0x2973ffe0)
            translate(0f,-5f*sin(progress*3.14159f))
            courier(facing)
        }
        restore()
    }
    private fun Canvas.play(){
        label(room.name,138,39,25,snow,heavy,248)
        label(status,135,65,16,ice)
        if(page==Page.PLAY)button(1,"Pause",272,17,74,50,slate,snow)
        save()
        translate(31f,94f)
        scale(.78f,.78f)
        seal()
        restore()
        label(if(g.seal)"Taken" else "Optional",78,100,15,gold)
        label(if(page==Page.ALARM)"Caught!" else if(preview)"Next patrol positions" else "Reach the mint arch",235,100,17,if(page==Page.ALARM)coral else mint)
        board()
        if(page==Page.ALARM){
            label(if(g.state==Gallery.LIT)"You entered the light." else "An owl swept onto your tile.",180,492,21,coral,heavy)
            label("Check the next turn with Preview.",180,525,16,ice)
            button(3,"Retry",14,557,103,56,mint,ink)
            button(if(g.practice)8 else 5,if(g.practice)"Undo" else "Practice",126,557,108,56,gold,ink)
            button(4,"Rooms",243,557,103,56,slate,snow)
            return
        }
        if(preview){
            label("Preview   /   Your tile has a mint line",180,485,17,gold)
            val danger=room.dangerous(g.position,phase)
            label(if(danger)"Waiting here would trigger the alarm!" else "Safe to wait here for one turn.",
                180,516,16,if(danger)coral else ice)
            button(7,"Back to this turn",32,551,296,54,gold,ink)
            return
        }
        label("Red  ·  Lit now",61,479,15,coral)
        label("!   Lit next",180,479,15,gold)
        label("Line  ·  Safe",294,479,15,mint)
        label(if(noteTime>0)note else "Tap an adjacent tile or wait one turn.",180,505,17,snow)
        label(if(g.practice)"Practice   /   Undo a turn, even after an alarm." else room.hint,180,529,15,ice)
        val exposed=room.dangerous(g.position,g.turn+1)
        button(6,if(exposed)"Wait !" else "Wait",14,552,102,55,if(exposed)gold else mint,ink)
        button(7,"Preview",125,552,110,55,gold,ink)
        button(if(g.practice)8 else 5,if(g.practice)"Undo" else "Practice",244,552,102,55,slate,snow)
        label(if(g.practice)"Records off" else "Practice starts a fresh room with undo.",180,629,14,ice)
    }
    private fun Canvas.overlay(){
        val won=page==Page.RESULT
        label(room.name,180,91,25,ice)
        save()
        translate(180f,156f)
        scale(2.1f,2.1f)
        if(won && g.seal)seal() else courier()
        restore()
        label(if(!won)"Paused" else if(g.seal)"Seal secured!" else "Escaped!",180,246,32,gold,heavy)
        label(if(won)"${g.turn} turns   /   $record" else status,180,279,18,ice)
        val next=won && g.stage<5
        button(if(!won)2 else if(next)9 else 4,if(!won)"Resume" else if(next)"Next room" else "All rooms",38,310,284,54,mint,ink,20)
        button(3,"Restart",38,373,284,54,slate,snow)
        button(5,if(g.practice)"Start ranked run" else "Start practice",38,436,284,54,slate,snow)
        if(!won || next)button(4,"Rooms",38,499,284,54,slate,snow)
        audioButtons()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        clock=(clock+dt.toFloat())%314.15927f
        step=max(0f,step-dt.toFloat())
        noteTime=max(0f,noteTime-dt.toFloat())
        c.scene()
        when(page){
            Page.MENU->c.menu()
            Page.PLAY,Page.ALARM->c.play()
            else->c.overlay()
        }
        return measuring
    }
    init{show(if(page==Page.PLAY)Page.PAUSE else page)}
}
