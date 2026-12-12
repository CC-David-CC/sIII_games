package com.ksu.phonegames.shape_harbor

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context, private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>, private val saved:Bundle?):ArcadeView(context,audio) {
    private val art=Seaside()
    private fun load(key:String)=if(saved?.containsKey(key)==true)saved.getInt(key)else prefs.getInt(key,0)
    private val h=Harbor(load("stage"),load("trip"),load("mask"),load("chart"))
    private var page=if(saved!=null || prefs.contains("stage"))1 else 0
    private var time=0f
    private var idle=0f
    private var flight=0f
    private var placed=-1
    private var bounce=0f
    private var sail=0f
    private var pick=-1
    private var requested=-1
    private var finger=-1
    private var source=-1
    private var fx=0f
    private var fy=0f
    private var dragging=false
    private var miss=0f
    private val navy=art.navy
    private val ivory=art.ivory
    private val sun=art.sun

    init{announce()}
    override val measuring get()=page==0
    private fun announce(){
        contentDescription=when(page){
            1->"Paused"
            2->"Islands"
            else->when{
                sail>0->"Sailing"
                h.done()->"Delivered "+(h.stage+1)
                else->buildString{
                    append("Harbor ").append(h.stage+1).append(" | ")
                    for(i in 0 until h.count()){
                        if(i>0)append(' ')
                        append(if(h.filled(i))"full" else Harbor.WORDS[h.piece(i)])
                    }
                    append(" | ")
                    for(i in 0 until h.count()){
                        if(i>0)append(' ')
                        val slot=h.socket(i)
                        append(if(h.filled(slot))"empty" else Harbor.WORDS[h.piece(slot)])
                    }
                    if(miss>0)append(" | Try again")
                }
            }
        }
    }
    private fun persist(){
        prefs.edit().putInt("stage",h.stage).putInt("trip",h.trip).putInt("mask",h.mask)
            .putInt("chart",h.chart).apply()
    }
    override fun save(out:Bundle){
        out.putInt("stage",h.stage);out.putInt("trip",h.trip)
        out.putInt("mask",h.mask);out.putInt("chart",h.chart)
    }
    private fun release(){
        finger=-1;source=-1;dragging=false
    }
    private fun show(next:Int){
        release();pick=-1;requested=-1
        page=next;idle=0f;miss=0f;flight=0f;bounce=0f;sail=0f
        clearButtons();announce();invalidate()
    }
    override fun pause(){if(page==0)show(1)}
    override fun back():Boolean{
        if(page==1)return false
        show(1);return true
    }
    private fun board(level:Int){
        h.open(level);persist()
        show(0);sail=.85f;announce()
        audio.play(Cue.SAIL)
    }
    override fun activate(id:Int){
        if(finger!=-1)return
        when(id){
            0->pause()
            1->show(0)
            2->show(2)
            3->board(h.stage)
            4->if(h.done())board((h.stage+1)%Harbor.JOBS.size)
            5->{audio.effects=!audio.effects;audio.play(Cue.FIT)}
            6->audio.music=!audio.music
            7->show(1)
            in 10..27->board(id-10)
        }
    }
    private fun fit(cargo:Int,slot:Int){
        if(h.fit(cargo,slot)){
            pick=-1;requested=-1;idle=0f;miss=0f;placed=slot
            flight=.32f;bounce=if(h.done())2.2f else .7f
            audio.play(if(h.done())Cue.WIN else Cue.FIT)
            persist()
        }else{
            pick=cargo;requested=-1;miss=1.3f;idle=3f
            audio.play(Cue.SOFT)
        }
        announce()
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=0 || h.done() || sail>0)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(finger!=-1)return
                source=h.atDeck(x,y);finger=e.getPointerId(0)
                fx=x;fy=y;dragging=false
                if(source>=0){pick=source;audio.play(Cue.PICK)}
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(finger)
                if(i>=0 && source>=0){
                    fx=e.getX(i)*360/width;fy=e.getY(i)*640/height
                    if(abs(fx-h.deckX(source))>39 || abs(fy-512)>33)dragging=true
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                if(finger!=e.getPointerId(e.actionIndex))return
                val slot=h.atIsland(x,y)
                val cargo=source
                val moved=dragging
                release();idle=0f
                when{
                    slot>=0 && pick>=0->fit(pick,slot)
                    slot>=0->{
                        requested=slot;miss=0f;audio.play(Cue.PICK);announce()
                    }
                    cargo>=0 && !moved && requested>=0->fit(cargo,requested)
                    cargo>=0 && moved->{pick=cargo;idle=3f;audio.play(Cue.SOFT)}
                    cargo<0 && y in 355f..443f->{idle=3f;audio.play(Cue.SAIL)}
                }
            }
            MotionEvent.ACTION_CANCEL->{release();pick=-1;requested=-1}
        }
    }
    private fun advance(dt:Float){
        time+=dt;idle+=dt
        flight=max(0f,flight-dt)
        bounce=max(0f,bounce-dt)
        if(miss>0){miss-=dt;if(miss<=0)announce()}
        if(sail>0){sail-=dt;if(sail<=0)announce()}
    }
    private fun Canvas.scene(){
        art.world(this,h,time)
        val cargo=when{
            h.done() || dragging || sail>0->-1
            pick>=0->pick
            requested>=0->h.cargoFor(requested)
            idle>2.7f->(0 until h.count()).first{!h.filled(h.socket(it))}
            else->-1
        }
        val target=when{
            dragging && source>=0->h.socket(source)
            cargo>=0->h.socket(cargo)
            else->-1
        }
        for(i in 0 until h.count()){
            val x=h.x(i).toFloat()
            val y=h.y(i).toFloat()
            if(!h.filled(i) || i==placed && flight>0){
                val hint=i==target && (pick>=0 || requested>=0 || idle>2.7f)
                art.block(h.piece(i),x,y,if(hint)1.02f+sin(time*4)*.045f else 1f,true,hint)
            }else{
                val pop=if(placed==i && bounce>0)abs(sin(bounce*12))*.07f else 0f
                art.block(h.piece(i),x,y,1f+pop,false)
            }
        }
        val shift=-410f*(max(0f,sail)/.85f).pow(2)
        art.tug(h,time,shift,if(dragging)source else -1,pick,if(requested>=0 || idle>2.7f)cargo else -1)
        if(cargo>=0 && (idle>2.7f || requested>=0 || miss>0)){
            // A line of travelling glints joins two visible matching silhouettes.
            for(i in 0..6){
                val f=(time*.48f+i*.055f)%1
                // Route around the captain's face as the dots rise off the deck.
                val start=h.deckX(cargo)
                val end=h.x(target)
                val side=if(start<145)73f else 213f
                val x=if(f<.27f)start+(side-start)*f/.27f
                    else side+(end-side)*(f-.27f)/.73f
                val y=if(f<.27f)456f-100*f/.27f
                    else 356f+(h.y(target)+50-356)*(f-.27f)/.73f
                dot(x,y,4f,navy);dot(x,y-1,3f,if(i==6)sun else ivory)
            }
        }
        if(dragging && source>=0)art.block(h.piece(h.socket(source)),fx,fy-17f,1.1f,false,true)
        if(flight>0 && placed>=0){
            val f=flight/.32f
            val x=h.deckX(h.cargoFor(placed))*f+h.x(placed)*(1-f)
            val y=510*f+h.y(placed)*(1-f)-sin(f*PI.toFloat())*46
            art.block(h.piece(placed),x,y,1f,false,true)
        }
        if(bounce>0 && placed>=0){
            for(i in 0..17){
                val a=i*2.399f
                val f=(1f-bounce/(if(h.done())2.2f else .7f)).coerceIn(0f,1f)
                val r=44+f*(37+18*(i%6))
                val x=h.x(placed)+cos(a)*r
                val y=h.y(placed)+sin(a)*r+f*f*49
                dot(x,y,5f*(1f-f),when(i%3){0->sun;1->ivory;else->art.pink})
            }
        }
    }
    private fun Canvas.top(){
        button(2,"",10,10,54,51,navy,ivory)
        for(i in 0..2){
            panel(20+12*i,25-i%2*4,11,23,if(i==1)sun else ivory,2f)
        }
        panel(72,11,216,50,navy,23f)
        label(Harbor.NAMES[h.island()],180,33,19,ivory,heavy,195)
        for(i in 0..2){
            val x=155f+25*i
            val level=3*h.island()+i
            dot(x,47f,6f,if(h.cleared(level))sun else if(h.stage==level)ivory else art.sea)
            if(level==h.stage)dot(x,47f,2f,navy)
        }
        button(0,"",296,10,54,51,navy,ivory)
        for(i in 0..1)panel(312+i*14,23,8,24,ivory,3f)
    }
    private fun Canvas.reward(){
        button(3,"↻",37,469,100,80,navy,ivory,48,28f)
        button(4,"",151,469,172,80,sun,navy,36,28f)
        brush.strokeWidth=13f;brush.color=navy;brush.strokeCap=android.graphics.Paint.Cap.ROUND
        drawLine(206f,507f,262f,507f,brush)
        drawLine(245f,488f,264f,507f,brush);drawLine(264f,507f,245f,526f,brush)
        if(h.stage==17){
            panel(25,611,310,26,navy,13f)
            label(if(h.chart==(1 shl 18)-1)"All 18 delivered!" else "Back to Beacon Bay",180,629,15,sun,heavy)
        }
    }
    private fun Canvas.menu(){
        panel(0,0,360,640,0x960c3048.toInt(),0f)
        panel(18,106,324,422,navy,31f)
        label("Shape Harbor",180,156,32,sun,heavy)
        label("Fit the pieces into the island",180,185,17,ivory)
        button(1,"▶    Resume",36,205,288,70,art.mint,navy,23,18f)
        button(2,"Island map",36,290,288,61,ivory,navy,19)
        button(3,"↻    Again",36,365,288,57,sun,navy,19)
        button(5,if(audio.effects)"Sound on" else "Sound off",35,443,140,55,art.sea,ivory)
        button(6,if(audio.music)"Music on" else "Music off",185,443,140,55,art.sea,ivory)
    }
    private fun Canvas.map(){
        drawColor(navy)
        label("ISLAND MAP",128,44,26,ivory,heavy)
        button(7,"‹",279,11,62,53,art.sea,ivory,30)
        for(k in Harbor.NAMES.indices){
            val y=77+k*92
            label(Harbor.NAMES[k],68,y+35,17,ivory,heavy,120)
            label(if(k==h.island())"You are here" else "Island "+(k+1),68,y+57,13,art.mint)
            for(j in 0..2){
                val s=3*k+j
                button(10+s,if(h.cleared(s))"✓" else (j+1).toString(),136+72*j,y,64,73,
                    if(s==h.stage)sun else if(h.cleared(s))art.mint else ivory,navy,23,19f)
            }
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==0)advance(dt.toFloat())
        if(page==2)map() else {
            scene()
            if(page==0){
                top()
                if(h.done() && flight<=0)reward()
            }else menu()
        }
        page==0
    }
}
