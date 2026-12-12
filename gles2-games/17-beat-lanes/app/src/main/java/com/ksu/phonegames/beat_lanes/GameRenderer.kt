package com.ksu.phonegames.beat_lanes

import android.content.*
import android.graphics.*
import android.os.*
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MENU, PLAY, PAUSE, RESULT }
    private val song=Backing()
    @Suppress("DEPRECATION")
    private var chart=saved?.getSerializable("chart") as? Chart ?: Chart(0,0,0)
    private var selected=saved?.getInt("selected")?:prefs.getInt("last",0)
    private var pos=saved?.getInt("ms")?:0
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private var trackOn=prefs.getBoolean("backing",true)
    private var offset=prefs.getInt("delay",0)
    private val ink=0xff100e27.toInt()
    private val violet=0xff383064.toInt()
    private val white=0xfff5f3ff.toInt()
    private val dim=0xffd1c9f9.toInt()
    private val colors=intArrayOf(0xffff728d.toInt(),0xff5df4da.toInt(),0xffffd269.toInt(),0xff84baff.toInt())
    private val cues=arrayOf(Cue.KICK,Cue.BELL,Cue.HAT,Cue.LEAD)
    private val names=arrayOf("1","2","3","4")
    private val lit=IntArray(4){-999}
    private val success=BooleanArray(4)
    private val bg=LinearGradient(0f,0f,0f,640f,0xff292151.toInt(),ink,Shader.TileMode.CLAMP)
    private var feedback=""
    private var until=0
    private var header=""
    private var status=""
    private var lastCount=-1
    private val mode get()=chart.mode
    private val stage get()=chart.stage
    private val lesson get()=mode==Chart.LESSON
    private val sync get()=mode==Chart.SYNC
    private val practice get()=mode==Chart.SLOW
    override val measuring get()=page==Page.PLAY
    private fun refresh(){
        header=when(mode){
            Chart.LESSON->"Four easy taps"
            Chart.SYNC->"Timing check"
            Chart.SLOW->"Practice   •   "+Chart.TITLES[stage]
            else->"${stage+1}   "+Chart.TITLES[stage]
        }
        status=if(sync)"${chart.sampleCount} taps recorded" else
            "${chart.hits} / ${chart.times.size} hits     ×${chart.combo}     ${chart.points} pts"
        lastCount=-1
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        refresh()
        invalidate()
    }
    private fun start(m:Int,l:Int=selected){
        selected=l
        if(m==Chart.TOUR)prefs.edit().putInt("last",l).apply()
        chart=Chart(l,m,offset)
        pos=0
        lit.fill(-999)
        feedback=""
        until=0
        song.prepare(chart,0)
        resume()
    }
    private fun resume(){
        if(!song.available && pos>0)song.prepare(chart,pos)
        song.volume(trackOn || sync)
        song.play()
        show(Page.PLAY)
    }
    override fun pause(){
        if(page==Page.PLAY){
            pos=song.pause()
            show(Page.PAUSE)
        }
    }
    private fun menu(){
        song.release()
        show(Page.MENU)
    }
    override fun onDetachedFromWindow(){
        song.release()
        super.onDetachedFromWindow()
    }
    override fun save(out:Bundle){
        out.putSerializable("chart",chart)
        out.putString("page",page.name)
        out.putInt("ms",pos)
        out.putInt("selected",selected)
    }
    override fun back():Boolean {
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->resume()
            Page.RESULT->menu()
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            0->start(Chart.LESSON)
            1->start(Chart.TOUR)
            2->start(Chart.SLOW)
            3->start(Chart.SYNC)
            4->{trackOn=!trackOn;prefs.edit().putBoolean("backing",trackOn).apply()}
            5->{audio.effects=!audio.effects;audio.play(Cue.BELL)}
            6->pause()
            7->resume()
            8->start(mode)
            9->menu()
            10->start(Chart.TOUR,stage+1)
            11->{offset=0;prefs.edit().remove("delay").apply()}
            in 16..23->{selected=id-16;audio.play(Cue.HAT)}
        }
    }
    private fun finish(){
        song.release()
        if(mode==Chart.TOUR){
            val key="best_$stage"
            val best=max(chart.accuracy(),prefs.getInt(key,0))
            prefs.edit().putInt(key,best).apply()
        }
        if(sync && chart.sampleCount>=4){
            offset=chart.calibration()
            prefs.edit().putInt("delay",offset).apply()
        }
        if(chart.passed() || chart.hits==chart.times.size)audio.play(Cue.CLEAR)
        Log.i("Beat","stage=${stage+1} mode=$mode hits=${chart.hits}/${chart.times.size} wrong=${chart.wrong} acc=${chart.accuracy()} passed=${chart.passed()} offset=$offset")
        show(Page.RESULT)
    }
    private fun flash(lane:Int,good:Boolean,text:String){
        lit[lane]=pos
        success[lane]=good
        feedback=text
        until=pos+480
        if(!sync)audio.play(if(good)cues[lane] else Cue.SLIP)
        refresh()
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || y<112f || (e.actionMasked!=MotionEvent.ACTION_DOWN &&
            e.actionMasked!=MotionEvent.ACTION_POINTER_DOWN))return
        val lane=(x/90).toInt().coerceIn(0,3)
        val age=(SystemClock.uptimeMillis()-e.eventTime).coerceIn(0,500).toInt()
        pos=song.time()
        val time=pos-age
        val i=chart.tap(lane,time)
        when(i){
            -2->flash(lane,true,"Wait for the line")
            -1->flash(lane,false,"Off beat")
            else->{
                val dt=time-chart.times[i]-chart.offset
                flash(lane,true,when{
                    sync->"Recorded"
                    abs(dt)<=85->"Perfect"
                    dt<0->"Early"
                    else->"Late"
                })
            }
        }
    }
    private fun Canvas.settings(){
        button(4,if(trackOn)"Music on" else "Music off",16,567,105,49,violet,white,14)
        button(5,if(audio.effects)"Hits on" else "Hits off",128,567,104,49,violet,white,14)
        button(3,"Sync ${offset}ms",239,567,105,49,violet,white,14)
    }
    private fun Canvas.home(){
        contentDescription="Beat Lanes. "+Chart.TITLES[selected]
        for(i in 0..41){
            val h=(6+20*abs(sin(i*1.7)*cos(i*.22))).toInt()
            panel(14+i*8,51-h,4,h*2,colors[i/11],2f)
        }
        panel(50,20,260,61,ink,21f)
        label("BEAT LANES",180,63,36,white,slant)
        label("Tap a lane when its note meets the line.",180,108,17,dim)
        button(0,"Learn   •   Four slow taps",16,129,328,54,colors[1],ink,19)
        label("SELECT A TRACK",180,216,14,dim,heavy)
        for(i in 0..7){
            val x=16+i%4*83
            val y=230+i/4*55
            val high=prefs.getInt("best_$i",0)
            button(16+i,if(high>=70)"${i+1}  ✓" else (i+1).toString(),x,y,78,49,
                if(i==selected)colors[2] else violet,if(i==selected)ink else white,19)
        }
        label(Chart.TITLES[selected],180,369,24,white,heavy)
        label(Chart.TIPS[selected],180,395,16,colors[3])
        label("Best ${prefs.getInt("best_$selected",0)}%    •    Reach 70% to clear",180,420,15,dim)
        button(1,"Play track ${selected+1}",16,439,328,53,colors[2],ink,19)
        button(2,"Practice   •   ⅔ speed   •   No score saved",16,501,328,48,violet,white,16)
        settings()
    }
    private fun Canvas.play(){
        pos=song.time()
        val lost=chart.advance(pos)
        if(lost>=0)flash(chart.lanes[lost],false,"Miss")
        if(pos>=chart.end){finish();return}
        val count=max(0,4-pos/chart.beat)
        val pulse=1f-pos%chart.beat/chart.beat.toFloat()
        if(count!=lastCount){
            contentDescription="$header|$count|$status"
            lastCount=count
        }
        label(header,142,32,21,white,heavy,266)
        label(status,140,57,15,dim)
        button(6,"Pause",278,10,75,48,violet,white)
        val message=when{
            count>0->"Ready   "+count
            pos<until->feedback
            sync->"Tap with each click"
            lesson->"Tap as the rings meet"
            practice->"Practice   •   No score saved"
            else->"Link = two thumbs"
        }
        label(message,180,96,23,colors[2],heavy)
        val fly=if(lesson)2450 else if(practice || stage==0)2200 else 1750
        save()
        clipRect(0,110,360,628)
        for(i in 0..3){
            val x=i*90+45
            panel(x-43,112,86,505,if(i%2==0)0xff19163a.toInt() else 0xff211c42.toInt())
            panel(x-38,558,76,53,colors[i])
            label(names[i],x,593,23,ink,heavy)
            val age=pos-lit[i]
            dot(x.toFloat(),495f,29f+4*pulse,colors[i])
            dot(x.toFloat(),495f,26f+4*pulse,ink)
            if(age in 0..280){
                val color=if(success[i])colors[i] else colors[0]
                dot(x.toFloat(),495f,23f*(1-age/280f),color)
                for(k in 0..7){
                    val angle=k*PI/4
                    val r=30+age*.085
                    dot(x+(cos(angle)*r).toFloat(),495+(sin(angle)*r).toFloat(),3-age*.01f,color)
                }
            }
        }
        panel(0,494,360,2,white,0f)
        for(i in chart.times.indices){
            if(chart.grades[i].toInt()!=0)continue
            val y=495+(pos-chart.times[i])*380f/fly
            if(y<85 || y>553)continue
            val lane=chart.lanes[i]
            val x=45+lane*90f
            if(i+1<chart.times.size && chart.times[i+1]==chart.times[i] && chart.grades[i+1].toInt()==0)
                panel(x.toInt(),y.toInt()-3,180,6,white)
            dot(x,y,25f,ink)
            dot(x,y,22f,colors[lane])
            dot(x,y,15f,ink)
            dot(x,y,10f,colors[lane])
            dot(x-4,y-4,3f,white)
        }
        restore()
        panel(0,630,360*pos/chart.end,5,colors[1],1f)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        val title=when{
            paused->"Paused"
            sync->if(chart.sampleCount>=4)"Timing saved" else "Need four taps"
            lesson->"Lesson recap"
            practice->"Practice recap"
            !chart.passed()->"Try again"
            stage==7 && (0..7).all{prefs.getInt("best_$it",0)>=70}->"All tracks clear"
            else->"Track cleared"
        }
        contentDescription="$title|$status"
        label(header,180,58,21,dim)
        label(title,180,119,34,colors[1],heavy)
        label(if(sync)"$offset ms" else "${chart.accuracy()}%",180,202,56,white,slant)
        label(status,180,246,19,white)
        label(if(sync)"Tap on the click to adjust timing" else
            "Missed ${chart.misses}    •    Extra ${chart.wrong}    •    Best streak ${chart.longest}",180,278,16,dim)
        label(when{
            paused->"Resume at the same beat"
            lesson || practice->"Scores stay separate from the tour"
            sync->"Timing applies to your next song"
            chart.passed()->"Personal best ${prefs.getInt("best_$stage",0)}%"
            else->"Aim for 70%. Try the slower practice track."
        },180,313,16,colors[2])
        when{
            paused->button(7,"Resume",30,346,300,52,colors[1],ink)
            sync->button(11,"Reset timing",30,346,300,52,violet,white)
            lesson || practice->button(1,"Play track ${selected+1}",30,346,300,52,colors[2],ink)
            chart.passed() && stage<7->button(10,"Next   •   "+Chart.TITLES[stage+1],30,346,300,52,colors[2],ink)
            else->button(2,"Slow practice",30,346,300,52,colors[1],ink)
        }
        button(8,if(paused)"Restart" else "Replay",30,412,300,52,violet,white)
        button(9,"Choose track",30,477,300,52,violet,white)
        if(paused && !sync){
            button(4,if(trackOn)"Music on" else "Music off",30,551,145,50,violet,white)
            button(5,if(audio.effects)"Hits on" else "Hits off",185,551,145,50,violet,white)
        }
    }
    init{refresh()}
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        brush.shader=bg
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        when(page){
            Page.MENU->home()
            Page.PLAY->play()
            else->report()
        }
        page==Page.PLAY
    }
}
