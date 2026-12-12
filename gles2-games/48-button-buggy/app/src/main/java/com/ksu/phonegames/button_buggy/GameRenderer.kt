package com.ksu.phonegames.button_buggy

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private val art=Patchwork()
    private val g=saved?.getSerializable("trail") as? Trail ?: Trail().also{
        it.build(prefs.getInt("course",0))
        it.paint=prefs.getInt("paint",0).coerceIn(0,4)
        for(i in 0..2)it.fit(i,prefs.getInt("part$i",0))
    }
    private var rest=saved!=null
    private val best=IntArray(6){prefs.getInt("badge$it",-1)}
    private var hints=false
    private var time=.6f
    private var bounce=0f
    private var sparkle=0f
    private val values=Array(11){it.toString()}
    private val trail=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val oil=0xff20364c.toInt()
    private val cocoa=0xff935343.toInt()
    private val aqua=0xff35a6c3.toInt()
    private val shelf=0xffb8d8d0.toInt()
    private var result=""
    override val measuring get()=!rest&&g.state==Trail.DRIVE
    init{status()}
    private fun status(){
        contentDescription=when{
            rest->"Paused ${g.course+1} ${g.stage+1}"
            g.state==Trail.BUILD->"Workshop ${g.course+1} ${g.parts.joinToString("")} paint ${g.paint}"
            g.state==Trail.PIT->"Pit ${g.stage+1} ${Trail.TESTS[g.trial()]}"
            g.state==Trail.HOME->"Arrived ${g.course+1} stars ${Integer.bitCount(g.medals)} repairs ${g.repairs}"
            else->"Driving ${g.stage+1} ${Trail.TESTS[g.trial()]} stars ${Integer.bitCount(g.medals)}"
        }
        result=if(g.repairs==0)"First build!" else if(g.repairs==1)"One clever change!" else "${g.repairs} changes • You made it!"
        clearButtons();invalidate()
    }
    private fun remember(){
        val e=prefs.edit().putInt("course",g.course).putInt("paint",g.paint)
        for(i in 0..2)e.putInt("part$i",g.parts[i])
        e.apply()
    }
    private fun garage(n:Int){
        rest=false;hints=false;g.build(n);remember();status()
    }
    override fun save(out:Bundle){out.putSerializable("trail",g)}
    override fun pause(){rest=true;status()}
    override fun back():Boolean{
        when{
            rest->{rest=false;status()}
            g.state==Trail.BUILD->return false
            g.state==Trail.HOME->garage(g.course)
            else->pause()
        }
        return true
    }
    override fun activate(id:Int){
        var cue=Cue.SNAP
        when(id){
            0->{rest=!rest}
            1->garage(g.course)
            2->{rest=false;g.start();sparkle=0f;cue=Cue.START}
            3->garage((g.course+1)%6)
            4->audio.effects=!audio.effects
            5->audio.music=!audio.music
            6->{g.paint=(g.paint+1)%art.shades.size;bounce=.34f;remember()}
            7->hints=!hints
            in 10..18->if(g.fit((id-10)/3,(id-10)%3)){remember();bounce=.34f}
            in 20..25->garage(id-20)
        }
        status();audio.play(cue)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(rest||e.actionMasked!=MotionEvent.ACTION_DOWN)return
        if(g.state==Trail.DRIVE && y>77 && g.jump())audio.play(Cue.HOP)
        if(g.state==Trail.BUILD && y in 100f..267f)activate(6)
    }
    private fun update(dt:Double){
        time=(time+dt.toFloat())%2000
        sparkle=max(0f,sparkle-dt.toFloat());bounce=max(0f,bounce-dt.toFloat())
        if(g.state!=Trail.DRIVE)return
        val prior=g.stage
        val cleared=g.cleared
        val medals=g.medals
        g.advance(dt)
        when{
            g.state==Trail.HOME->{
                val score=Integer.bitCount(g.medals)
                best[g.course]=max(best[g.course],score)
                prefs.edit().putInt("badge${g.course}",best[g.course]).apply()
                Log.i("Button","stage=${g.course+1} stars=$score repairs=${g.repairs}")
                audio.play(Cue.HOME);status()
            }
            g.state==Trail.PIT->{audio.play(Cue.PIT);status()}
            prior!=g.stage->status()
            !cleared&&g.cleared->audio.play(Cue.PASS)
            medals!=g.medals->{sparkle=.55f;audio.play(Cue.GOLD);status()}
        }
    }
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,color:Int){
        trail.strokeWidth=w;trail.color=color;drawLine(x,y,u,v,trail)
    }
    private fun Canvas.stars(mask:Int,x:Int,y:Int,r:Float,spacing:Int){
        for(i in 0..2)art.run{
            star((x+spacing*i).toFloat(),y.toFloat(),r,if(mask and (1 shl i)!=0)gold else blue)
        }
    }
    private fun Canvas.pauseKey(){
        button(0,"",295,12,53,49,ink,blue)
        panel(312,26,6,20,paper,2f);panel(325,26,6,20,paper,2f)
    }
    private fun Canvas.rack(row:Int,y:Int,h:Int,pit:Boolean){
        for(j in 0..2){
            val part=row*3+j
            val x=11+j*115
            val selected=g.parts[row]==j
            val help=(hints||pit) && part==Trail.ROUTES[g.course][row]
            if(help)panel(x-3,y-3,114,h+6,if(sin(6*time)>0)gold else paper,16f)
            button(10+part,"",x,y,108,h,if(selected)gold else paper,shelf,15,13f)
            val size=if(pit)1.07f else .86f
            art.part(this,part,x+(if(pit)54f else 25f),y+(if(pit)37f else 26f),size,if(selected)time else 0f)
            label(Trail.PARTS[part],x+if(pit)54 else 73,y+if(pit)82 else 31,if(pit)16 else 14,ink,heavy,if(pit)90 else 61)
            if(help)with(art){star(x+98f,y+9f,10f,rose)}
            if(selected){
                line(x+7f,y+8f,x+10f,y+11f,2f,ink);line(x+10f,y+11f,x+15f,y+5f,2f,ink)
            }
        }
    }
    private fun Canvas.parked(){
        panel(-10,238,380,49,0xff598765.toInt(),0f)
        panel(-10,239,380,7,mint,0f)
        for(j in 0..19)line(j*19f,254f,j*19f+9,254f,2f,shelf)
        with(art){oval(180f,243f,114f,8f,0x5a18253e)}
        val scale=1.75f
        val y=240f-g.radius().toFloat()*scale
        art.car(this,g,180f,y-10*sin(bounce/.34f*PI).toFloat(),scale,time)
    }
    private fun Canvas.workshop(){
        parked()
        panel(0,268,360,380,ink,0f)
        label("Button Buggy",150,49,32,if(g.course==5)paper else ink,slant,253)
        pauseKey()
        for(i in 0..5){
            val x=10+i*57
            button(20+i,"",x,278,54,51,if(i==g.course)gold else blue,ink)
            dot(x+27f,302f,17f,art.skies[i])
            label(values[i+1],x+27,308,18,if(i==5)paper else ink,heavy)
            if(best[i]>=0)with(art){star(x+42f,312f,10f,if(best[i]==3)gold else mint)}
        }
        label(Trail.NAMES[g.course],112,355,18,paper,heavy,195)
        for(i in 0..2){
            val part=Trail.ROUTES[g.course][i]
            val x=222f+43*i
            dot(x,349f,15f,if(hints)gold else shelf)
            if(hints)art.part(this,part,x,349f,.58f) else art.obstacle(this,part,x,349f)
        }
        for(i in 0..2)rack(i,371+i*59,52,false)
        button(6,"",11,558,67,67,blue,ink,16,21f)
        for(i in 0..4)dot(45f+14*cos(i*1.2566f),591f+14*sin(i*1.2566f),8f,art.shades[i])
        button(2,"Ride!     ▶",86,558,192,67,mint,fir,24,27f)
        button(7,"?",286,558,63,67,if(hints)gold else blue,if(hints)ink else paper,29,21f)
    }
    private fun Canvas.scenery(cx:Float){
        val id=g.trial()
        val base=328f
        if(id==3){
            panel((cx+144).toInt(),118,302,240,blue,95f)
            panel((cx+168).toInt(),140,268,208,ink,80f)
            for(k in 0..4){
                val x=cx+217+k*39
                line(x,160f,x,177f,2f,blue)
                dot(x,180f,5f,if(g.light>.15*k)gold else blue)
            }
        }
        if(id==5)for(j in 0..10){
            val u=360-(j*81+time*154)%401
            val y=162f+(j*59)%160
            line(u,y,u+21,y,3f,paper)
        }
        panel(0,330,360,108,cocoa,0f)
        for(k in -1..48){
            val u=k*8f-(g.x%8).toFloat()
            val z=u-cx
            val v=base-g.road(z.toDouble()).toFloat()
            val y=base-g.road(z+8.0).toFloat()
            if(id==7&&z in 278f..372f){
                line(u,323f,u,400f,10f,blue)
                continue
            }
            if(id==2&&z in 72f..420f){
                line(u,328f,u,376f,10f,aqua)
                line(u,327f+sin(time*4+k)*2,u+6,327f+sin(time*4+k+1)*2,3f,mint)
                continue
            }
            line(u,v+6,u,390f,10f,cocoa)
            line(u,v,u+9,y,11f,if(id==1)ink else fir)
            line(u,v-3,u+9,y-3,5f,if(id==1)shelf else mint)
            if(k%2==0)line(u,v+10,u+6,y+10,2f,0xffeca469.toInt())
        }
        if(id==6){
            val x=cx+326f
            for(j in -1..1){
                panel((x+j*12).toInt(),249+abs(j)*8,10,84,0xffbd513c.toInt(),4f)
                dot(x+j*12+5,254f+abs(j)*8,3f,paper)
            }
            for(i in 0..3)line(x-13,278f+i*14,x+22,278f+i*14,5f,gold)
        }
        if(id==8 && !g.cleared){
            val reach=(g.field/137).toFloat()
            val x=cx+342-60*reach
            val y=180f+90*reach
            line(cx+342,145f,cx+342,175f,3f,ink)
            dot(x,y,12f,ink);dot(x,y,9f,gold);dot(x,y,4f,ink)
        }
        if(!g.coin){
            val x=cx+Trail.COIN
            val y=244f-g.axle(Trail.COIN.toDouble()).toFloat()+4*sin(6*time)
            with(art){star(x,y,22f,ink);star(x,y,18f,gold);star(x-3,y-3,5f,paper)}
        }
        val at=97f
        val u=g.x
        val wheelY=base-g.axle(u).toFloat()-g.radius().toFloat()
        val y=wheelY-g.lift().toFloat()
        with(art){oval(at,326f-g.axle(u).toFloat(),48f,7f,0x5512232a)}
        if(g.light>0){
            for(i in -4..4)line(at+50,y-13,at+50+g.light.toFloat()*123,y-23+i*8,6f,0x58ffe28b)
        }
        if(g.state==Trail.DRIVE&&g.hop<5&&g.speed>0)for(j in 0..5){
            val t=(j*.19f+time*1.5f)%1
            dot(at-45-51*t,y+8-17*sin(t*PI).toFloat(),5-3*t,if(id==2)mint else 0x7effddb0)
        }
        art.car(this,g,at,y,1f,time,(-g.pitch()*57.3).toFloat())
        if(sparkle>0)for(j in 0..7)with(art){
            val a=j*PI/4
            val d=30+50*(1-sparkle/.55f)
            star(at+cos(a).toFloat()*d,y-37+sin(a).toFloat()*d,10f*sparkle,gold)
        }
    }
    private fun Canvas.ride(){
        scenery(97-g.x.toFloat())
        panel(0,0,360,76,ink,0f)
        label(Trail.TESTS[g.trial()],94,32,21,paper,heavy,174)
        stars(g.medals,201,31,14f,33)
        for(i in 0..2){
            val x=14+i*89
            panel(x,52,84,9,blue,5f)
            val w=if(i<g.stage)84 else if(i==g.stage)(g.x*84/Trail.LENGTH).toInt() else 0
            if(w>0)panel(x,52,w,9,mint,5f)
        }
        pauseKey()
        panel(0,389,360,260,ink,0f)
        val pit=g.state==Trail.PIT
        val part=g.part(g.stage)
        dot(37f,419f,20f,paper)
        art.part(this,part,37f,419f,.86f,time)
        panel(68,410,270,18,blue,9f)
        val fill=if(g.cleared)270 else (g.gauge()*224/g.need()).toInt().coerceIn(1,270)
        panel(68,410,fill,18,if(fill>=224)mint else gold,9f)
        line(292f,403f,292f,434f,4f,paper)
        if(pit){
            label(Trail.TIPS[g.trial()],180,464,22,gold,heavy)
            rack(g.stage,478,96,true)
            button(1,"Workshop",63,583,234,48,blue,paper)
        }else{
            val ready=g.suggestedJump()
            label(if(g.coin)"Star caught!" else if(ready)"Tap to hop for the star" else Trail.TIPS[g.trial()],180,472,18,paper)
            panel(28,500,304,112,if(ready)gold else if(g.coin)mint else shelf,39f)
            val y=554f+if(ready)5*sin(time*6) else 0f
            for(j in -1..1 step 2)line(140f,y-20,140+j*20f,y+3,10f,ink)
            line(140f,y-15,140f,y+21,10f,ink)
            label("Hop",207,563,28,ink,heavy)
        }
    }
    private fun Canvas.done(){
        parked()
        panel(0,268,360,380,ink,0f)
        label("Home again!",180,52,30,if(g.course==5)paper else ink,slant)
        stars(g.medals,117,318,29f,63)
        label(result,180,378,22,paper,heavy)
        button(3,"Next trail   ▶",26,404,308,63,mint,ink,21)
        button(2,"Ride again",26,480,308,60,gold,ink,18)
        button(1,"Workshop",26,554,308,60,blue,paper,18)
        for(j in 0..20)with(art){
            val x=10f+(j*53%343)
            val y=(j*87+time*63)%255
            star(x,y,5f+j%5,shades[j%5])
        }
    }
    private fun Canvas.paused(){
        drawColor(0xc5222033.toInt())
        panel(19,99,322,446,ink,28f)
        label("Pit stop",180,158,31,gold,slant)
        label(Trail.NAMES[g.course],180,192,19,paper)
        button(0,"▶    Resume",36,223,288,64,mint,ink,20)
        button(1,"Workshop",36,302,288,61,blue,paper,18)
        button(4,if(audio.effects)"Sound on" else "Sound off",36,386,139,62,paper,ink)
        button(5,if(audio.music)"Music on" else "Music off",185,386,139,62,paper,ink)
        button(2,"Ride from the start",36,467,288,53,blue,paper)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(!rest)update(dt)
        art.sky(c,g.course,if(g.state==Trail.DRIVE||g.state==Trail.PIT)g.x.toFloat() else 0f,time)
        if(rest){c.paused();return false}
        when(g.state){
            Trail.BUILD->c.workshop()
            Trail.HOME->c.done()
            else->c.ride()
        }
        return true
    }
}
