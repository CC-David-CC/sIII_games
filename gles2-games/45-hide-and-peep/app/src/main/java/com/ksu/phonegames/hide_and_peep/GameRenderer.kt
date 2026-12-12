package com.ksu.phonegames.hide_and_peep

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,private val saved:Bundle?):ArcadeView(context,audio){
    private fun read(key:String)=if(saved?.containsKey(key)==true)saved.getInt(key)else prefs.getInt(key,0)
    private val m=Meadow(read("stage"),read("visit"),read("found"),read("answer"),read("book"))
    private val art=Habitat()
    private val cream=art.milk
    private val ink=art.ink
    private val gold=art.gold
    private val green=art.mint
    private val blue=0xff425981.toInt()
    private val voices=Cue.values()
    private var page=if(saved!=null || prefs.contains("stage"))1 else 0
    private var t=0f
    private var idle=0f
    private val rising=FloatArray(4){if(m.visible(it))1f else 0f}
    private val singing=FloatArray(4)
    private var finger=-1
    private var from=-1
    private var help=false
    private var cursor=-1
    private var stop=0
    private var wait=0f
    private var nowPlaying=-1
    private var burst=-1
    private var cheers=0f
    private var cadence=0f
    private val listening get()=cursor>=0
    private val visual get()=help || !audio.effects
    private val modes=arrayOf("Find the friends","Whose call?","Copy two calls")
    override val measuring get()=page==0

    init{describe()}
    private fun describe(){
        contentDescription=when{
            page==1->"Paused"
            page==2->"Field book"
            m.done()->"Finished "+(m.stage+1)
            else->buildString{
                append("Habitat ").append(m.stage+1).append(" | ")
                for(i in 0..3){
                    if(i>0)append(' ')
                    append(if(m.visible(i))Meadow.NAMES[m.animals[i]] else "hidden")
                }
                append(" | ").append(m.count()).append(" | ")
                append(when{
                    m.mode()==Meadow.PEEK->"Explore"
                    listening->"Listen"
                    visual->Meadow.NAMES[m.need()]
                    else->"Your turn"
                })
            }
        }
    }
    private fun persist(){
        prefs.edit().putInt("stage",m.stage).putInt("visit",m.visit).putInt("found",m.found)
            .putInt("answer",m.answer).putInt("book",m.book).apply()
    }
    override fun save(out:Bundle){
        out.putInt("stage",m.stage);out.putInt("visit",m.visit);out.putInt("found",m.found)
        out.putInt("answer",m.answer);out.putInt("book",m.book)
    }
    private fun show(next:Int){
        page=next;clearButtons()
        finger=-1;from=-1;help=false
        cursor=-1;nowPlaying=-1;idle=0f
        singing.fill(0f);cheers=0f;cadence=0f
        if(next==0 && !m.done() && m.mode()!=Meadow.PEEK)listen(.28f)
        describe();invalidate()
    }
    private fun open(level:Int){
        m.open(level);persist()
        for(i in 0..3)rising[i]=if(m.visible(i))1f else 0f
        show(0)
    }
    override fun pause(){if(page==0)show(1)}
    override fun back():Boolean{
        if(page==1)return false
        show(1)
        return true
    }
    private fun listen(delay:Float){
        if(m.done() || m.mode()==Meadow.PEEK)return
        cursor=m.answer;stop=m.phraseEnd()
        wait=delay;nowPlaying=-1;idle=0f;describe()
    }
    private fun nextHidden():Int{
        for(i in 0..3)if(!m.visible(i))return i
        return -1
    }
    private fun highlighted():Int{
        if(m.done())return -1
        if(m.mode()==Meadow.PEEK)return if(help)nextHidden() else -1
        if(!visual)return -1
        val who=if(listening && nowPlaying>=0)m.tune[nowPlaying] else m.need()
        return m.animals.indexOf(who)
    }
    private fun press(i:Int){
        if(i !in 0..3 || listening)return
        idle=0f;singing[i]=.84f
        audio.play(voices[m.animals[i]])
        when(m.press(i)){
            Meadow.RIGHT->{
                help=false;persist()
                if(m.mode()==Meadow.CALL || (m.mode()==Meadow.DUET && m.answer%2==0))listen(.92f)
            }
            Meadow.WRONG->help=true
            Meadow.COMPLETE->{
                persist();help=false
                burst=i;cheers=1.8f;cadence=.70f
            }
        }
        describe()
    }
    override fun activate(id:Int){
        if(finger!=-1)return
        when(id){
            0->pause()
            1->show(0)
            2->show(2)
            3->open(m.stage)
            4->if(m.done())open((m.stage+1)%Meadow.STAGES)
            5->{audio.effects=!audio.effects;audio.play(Cue.LEAF)}
            6->audio.music=!audio.music
            7->show(1)
            8->if(!listening)listen(.1f)
            9->{help=true;describe()}
            in 10..21->open(id-10)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=0)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(finger<0 && !listening){
                finger=e.getPointerId(0);from=Meadow.hit(x,y)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                if(from==Meadow.hit(x,y))press(from)
                finger=-1;from=-1
            }
            MotionEvent.ACTION_CANCEL->{finger=-1;from=-1}
        }
    }
    private fun animate(dt:Float){
        t+=dt;idle+=dt
        for(i in 0..3){
            if(m.visible(i))rising[i]=min(1f,rising[i]+dt*3.8f)
            singing[i]=max(0f,singing[i]-dt)
        }
        if(cadence>0){
            cadence-=dt
            if(cadence<=0)audio.play(Cue.CHORD)
        }
        cheers=max(0f,cheers-dt)
        if(listening){
            wait-=dt
            if(wait<=0){
                if(cursor<stop){
                    nowPlaying=cursor++
                    audio.play(voices[m.tune[nowPlaying]])
                    wait=if(audio.effects).89f else .64f
                }else{
                    cursor=-1;nowPlaying=-1;idle=0f
                }
                describe()
            }
        }else if(idle>4f && !help && !m.done()){
            help=true;describe()
        }
    }
    private fun Canvas.check(x:Int,y:Int){
        dot(x.toFloat(),y.toFloat(),14f,ink)
        dot(x.toFloat(),y.toFloat(),11f,green)
        brush.strokeCap=Paint.Cap.ROUND;brush.strokeWidth=3f;brush.color=ink
        drawLine(x-6f,y.toFloat(),x-1f,y+5f,brush)
        drawLine(x-1f,y+5f,x+6f,y-5f,brush)
    }
    private fun Canvas.scene(){
        art.world(this,m.place(),t)
        val active=highlighted()
        for(i in 0..3){
            val r=rising[i]
            val lift=1-(1-r)*(1-r)
            art.puppet(m.place(),i,m.animals[i],lift,singing[i],i==active || i==from)
            if(m.mode()==Meadow.PEEK && m.visible(i))check(46+i%2*180,290+i/2*188)
        }
        if(cheers>0 && burst>=0){
            val u=1-cheers/1.8f
            for(i in 0..32){
                val a=i*2.399f
                val d=46f+u*(86+i%5*38)
                val x=90+180*(burst%2)+cos(a)*d
                val y=236+188*(burst/2)+sin(a)*d+u*u*114
                dot(x,y,5*(1-u),when(i%3){0->cream;1->gold;else->art.blush})
            }
        }
    }
    private fun Canvas.header(){
        button(2,"",11,10,54,52,ink,cream)
        panel(22,24,15,23,gold,3f);panel(39,24,15,23,cream,3f)
        panel(73,10,214,52,ink,25f)
        label(Meadow.PLACES[m.place()],180,34,19,cream,heavy,198)
        val start=180f-10f*(m.length()-1)
        for(i in 0 until m.length()){
            val x=start+20*i
            dot(x,48f,5f,if(i<m.count())gold else blue)
            if(i==m.count())dot(x,48f,3f,cream)
        }
        button(0,"",295,10,54,52,ink,cream)
        for(i in 0..1)panel(311+i*14,23,8,24,cream,3f)
    }
    private fun Canvas.call(){
        val duet=m.mode()==Meadow.DUET
        val first=if(duet)m.answer/2*2 else m.answer
        for(i in first until m.phraseEnd()){
            val x=if(!duet)180 else if(i==first)137 else 223
            val playing=nowPlaying==i
            val color=when{playing->gold;i==m.answer && !listening->green;else->cream}
            val size=if(playing)36f+sin(13*t)*2 else 34f
            dot(x.toFloat(),108f,size+4,ink)
            dot(x.toFloat(),106f,size,color)
            when{
                i<m.answer->check(x,106)
                visual->art.portrait(m.tune[i],x.toFloat(),107f,.48f)
                playing->for(j in -2..2){
                    val h=(7+10*abs(sin(t*8+j))).toInt()
                    panel(x+8*j-2,106-h,5,2*h,ink,3f)
                }
                else->label(if(listening)"♪" else "?",x,117,31,ink,heavy)
            }
        }
    }
    private fun Canvas.hint(x:Int,y:Int){
        button(9,"",x-72,y-39,144,78,gold,ink,20,25f)
        brush.color=ink
        drawOval(x-33f,y-22f,x+33f,y+22f,brush)
        brush.color=cream
        drawOval(x-27f,y-17f,x+27f,y+17f,brush)
        dot(x.toFloat(),y.toFloat(),14f,blue)
        dot(x.toFloat(),y.toFloat(),9f,ink)
        dot(x-4f,y-4f,3f,cream)
    }
    private fun Canvas.controls(){
        when{
            m.done()->{
                button(3,"↻",20,532,117,81,cream,ink,51,27f)
                button(4,"",148,532,192,81,gold,ink,20,27f)
                brush.strokeCap=Paint.Cap.ROUND;brush.strokeWidth=13f;brush.color=ink
                drawLine(211f,571f,271f,571f,brush)
                drawLine(253f,552f,272f,571f,brush);drawLine(272f,571f,253f,590f,brush)
                if(m.stage==11){
                    panel(41,614,278,25,ink,12f)
                    label(if(m.book==4095)"All 12 pages complete!" else "Back to Clover Farm",180,632,15,gold,heavy)
                }
            }
            m.mode()==Meadow.PEEK->{
                panel(14,535,168,74,ink,19f)
                label("Tap to find",98,565,21,cream,heavy)
                label("four friends",98,590,19,green,heavy)
                hint(264,572)
            }
            else->{
                button(8,"",21,533,151,78,if(listening)blue else cream,ink,20,25f)
                val tint=if(listening)cream else ink
                label("♫",87,583,42,tint,heavy)
                brush.style=Paint.Style.STROKE
                brush.strokeWidth=4f;brush.color=tint
                for(j in 0..1)drawArc(81f-j*9,555f-j*8,127f+j*9,585f+j*8,-57f,114f,false,brush)
                brush.style=Paint.Style.FILL
                hint(264,572)
            }
        }
    }
    private fun Canvas.pauseMenu(){
        panel(0,0,360,640,0x9e101f33.toInt(),0f)
        panel(15,86,330,456,ink,26f)
        label("Hide and Peep",180,139,33,gold,heavy)
        label(modes[m.mode()],180,171,19,cream)
        button(1,"▶    Resume",34,195,292,72,green,ink,22,20f)
        button(2,"Field book",34,280,292,62,cream,ink,21)
        button(3,"↻    Again",34,356,292,58,gold,ink,19)
        button(5,if(audio.effects)"Sound on" else "Sound off",34,434,140,61,blue,cream)
        button(6,if(audio.music)"Music on" else "Music off",186,434,140,61,blue,cream)
        label("Tap the eye to see who sang.",180,524,16,cream)
    }
    private fun Canvas.book(){
        panel(0,0,360,640,ink,0f)
        label("FIELD BOOK",130,48,29,cream,heavy)
        button(7,"‹",282,11,60,54,blue,cream,30)
        for(i in 0..3){
            val y=81+i*131
            label(Meadow.PLACES[i],180,y+21,21,gold,heavy)
            for(j in 0..2){
                val s=i*3+j
                val bg=when{m.stage==s->gold;m.solved(s)->green;else->cream}
                button(10+s,"",15+112*j,y+32,105,85,bg,ink,15,17f)
                label(when(j){0->"Peek";1->"♫";else->"♫  ♫"},67+112*j,y+76,22,ink,heavy)
                label(when(j){0->"Discover";1->"One call";else->"Two calls"},67+112*j,y+103,15,ink)
                if(m.solved(s))check(109+j*112,y+41)
            }
        }
        label("Pick a habitat and a game",180,623,17,cream)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==0)animate(dt.toFloat())
        if(page==2)book() else{
            scene()
            if(page==0){
                header()
                if(m.mode()!=Meadow.PEEK && !m.done())call()
                controls()
            }else pauseMenu()
        }
        page==0
    }
}
