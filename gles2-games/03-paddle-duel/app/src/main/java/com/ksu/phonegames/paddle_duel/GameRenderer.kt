package com.ksu.phonegames.paddle_duel

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                            private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { CLUB, COURT, BREAK, RESULT }
    private var m=saved?.getSerializable("match") as? Match ?: Match(0,false,0)
    private var page=when {
        saved?.containsKey("match")!=true ->Page.CLUB
        m.over() ->Page.RESULT
        else ->Page.BREAK
    }
    private var selected=(saved?.getInt("rival")?:prefs.getInt("rival",0)).coerceIn(0,2)
    private var series=saved?.getBoolean("series")?:false
    private var home=saved?.getInt("home")?:0
    private var away=saved?.getInt("away")?:0
    private var pointer=-1
    private var accum=0.0
    private var countdown=.0
    private var splash=.0
    private var sx=.0f
    private var sy=.0f
    private val navy=0xff142c44.toInt()
    private val water=0xff286d82.toInt()
    private val fern=0xff248578.toInt()
    private val mint=0xff81ffce.toInt()
    private val coral=0xffff855c.toInt()
    private val sand=0xffffedca.toInt()
    private val lemon=0xffffe948.toInt()
    private val names=arrayOf("RIO","NICO","CLEO")
    private val courts=intArrayOf(fern,water,0xff4b528f.toInt())
    private val digits=Array(10){it.toString()}
    private val labels=Array(361){ "Landing $it" }
    private val rally=Array(401){"RALLY  $it"}
    private val trailX=FloatArray(10)
    private val trailY=FloatArray(10)
    private var lastScore=when(m.lastPoint){
        Match.WIN->"YOUR POINT"
        Match.LOSS->"POINT TO ${names[m.style]}"
        else->"FIRST TO FIVE"
    }
    private var record=prefs.getInt("rally",0)
    override val measuring get()=page==Page.COURT && countdown<=0
    private fun change(next:Page){
        clearButtons()
        page=next
        pointer=-1
        trailY.fill(-100f)
        invalidate()
    }
    override fun save(out:Bundle){
        out.putInt("rival",selected)
        if(page==Page.CLUB)return
        out.putSerializable("match",m)
        out.putBoolean("series",series)
        out.putInt("home",home)
        out.putInt("away",away)
    }
    override fun back():Boolean{
        when(page){
            Page.CLUB->return false
            Page.COURT->pause()
            else->change(Page.CLUB)
        }
        return true
    }
    override fun pause(){
        if(page==Page.COURT)change(Page.BREAK)
    }
    private fun start(style:Int,practice:Boolean){
        m=Match(style,practice,System.nanoTime())
        countdown=0.0
        splash=.0
        accum=.0
        lastScore="FIRST TO FIVE"
        change(Page.COURT)
    }
    private fun fresh(cup:Boolean,practice:Boolean){
        series=cup
        home=0
        away=0
        start(if(cup)0 else selected,practice)
    }
    override fun activate(id:Int){
        when(id){
            0,1->{selected=(selected+if(id==0)2 else 1)%3;prefs.edit().putInt("rival",selected).apply()}
            2->fresh(false,false)
            3->fresh(false,true)
            4->fresh(true,false)
            5->audio.effects=!audio.effects
            6->audio.music=!audio.music
            7->pause()
            8->{countdown=1.2;change(Page.COURT)}
            9->change(Page.CLUB)
            10->start(m.style,m.practice)
            11->start(home+away,false)
        }
        audio.play(Cue.WALL)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float) {
        if(page!=Page.COURT)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN ->if(pointer<0) {
                pointer=e.getPointerId(e.actionIndex)
                m.drag(x.toDouble())
            }
            MotionEvent.ACTION_MOVE ->{
                val p=e.findPointerIndex(pointer)
                if(p>=0)m.drag(e.getX(p)*360.0/width)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP ->if(e.getPointerId(e.actionIndex)==pointer)pointer=-1
            MotionEvent.ACTION_CANCEL->pointer=-1
        }
    }

    private fun update(dt:Double){
        if(countdown>0){countdown-=dt;return}
        accum+=dt
        splash-=dt
        while(accum>=Match.STEP && !m.over()){
            accum-=Match.STEP
            val x=m.x
            val y=m.y
            val event=m.tick()
            if(event==Match.NONE)continue
            audio.play(when(event){
                Match.WALL -> Cue.WALL
                Match.PLAYER -> Cue.HOME
                Match.CPU -> Cue.AWAY
                Match.WIN -> Cue.POINT
                Match.LOSS -> Cue.MISS
                else -> Cue.SERVE
            })
            if(event<=Match.CPU){
                sx=x.toFloat()
                sy=y.toFloat()
                splash=.18
            }
            if(event==Match.WIN || event==Match.LOSS){
                lastScore=if(event==Match.WIN)"YOUR POINT" else "POINT TO ${names[m.style]}"
                trailY.fill(-100f)
                if(m.over()){
                    if(m.won())home++ else away++
                    if(!m.practice){
                        val key=if(m.won())"wins" else "losses"
                        record=maxOf(record,m.longest)
                        val edit=prefs.edit().putInt(key,prefs.getInt(key,0)+1).putInt("rally",record)
                        if(m.won())edit.putBoolean("beat${m.style}",true)
                        if(series && home==2)edit.putInt("cups",prefs.getInt("cups",0)+1)
                        edit.apply()
                    }
                    Log.i("Duel","rival=${m.style} score=${m.points}-${m.against} practice=${m.practice} longest=${m.longest} hits=${m.hitCount}")
                    change(Page.RESULT)
                }
            }
        }
        if(m.delay<=0){
            for(i in 9 downTo 1){
                trailX[i]=trailX[i-1]
                trailY[i]=trailY[i-1]
            }
            trailX[0]=m.x.toFloat()
            trailY[0]=m.y.toFloat()
        }
    }
    private fun Canvas.paddle(x:Double,y:Double,half:Double,color:Int){
        val left=(x-half).toInt()
        val top=(y-7).toInt()
        val width=(half*2).toInt()
        panel(left,top+4,width,14,navy,7f)
        panel(left,top,width,14,color,7f)
        panel(left+13,top,4,14,navy,0f)
        panel(left+width-17,top,4,14,navy,0f)
        panel(left+21,top+2,width-42,3,sand,2f)
    }
    private fun Canvas.ball(x:Float,y:Float,r:Float){
        dot(x+2,y+3,r,0x55112644)
        dot(x,y,r,lemon)
        dot(x-r*.33f,y-r*.37f,r*.24f,Color.WHITE)
    }
    private fun Canvas.settings(){
        button(5,if(audio.effects)"SOUND ON" else "SOUND OFF",14,580,159,46,navy,sand,14)
        button(6,if(audio.music)"MUSIC ON" else "MUSIC OFF",187,580,159,46,navy,sand,14)
    }
    private fun Canvas.club(){
        drawColor(sand)
        panel(0,0,360,203,courts[selected],0f)
        for(i in 0..20)panel(i*18,103,10,2,sand,0f)
        label("PADDLE",149,85,54,sand,slant)
        label("DUEL",205,160,58,mint,slant)
        save()
        rotate(-26f,66f,161f)
        paddle(66.0,161.0,39.0,mint)
        ball(96f,140f,10f)
        restore()
        save()
        rotate(-20f,294f,44f)
        paddle(294.0,44.0,39.0,coral)
        restore()
        label("${prefs.getInt("wins",0)} W    ${prefs.getInt("losses",0)} L      /      RALLY  $record      /      CUPS  ${prefs.getInt("cups",0)}",180,235,15,navy,heavy)
        button(0,"‹",14,253,52,57,navy,sand,30)
        button(1,"›",294,253,52,57,navy,sand,30)
        label(names[selected],180,280,25,navy,heavy)
        label(if(prefs.getBoolean("beat$selected",false))"BEATEN  ✓" else "RIVAL  0${selected+1}  /  03",180,301,13,water)
        label(Match.TIPS[selected],180,338,16,navy)
        label("Drag below your paddle. First to 5 wins.",180,363,16,navy)
        button(2,"PLAY  ${names[selected]}",14,388,332,56,courts[selected],sand,21)
        button(4,"CUP   /   BEST OF THREE",14,455,332,51,navy,sand)
        button(3,"PRACTICE   /   80% SPEED",14,517,332,48,coral,navy)
        settings()
        contentDescription=names[selected]
    }
    private fun Canvas.courtPaint(){
        // Let each club keep its own surface. Leave the sightline down the net open.
        when(m.style){
            0->for(i in 0..5)panel(20,84+i*76,320,38,0x0effffff,0f)
            1->{
                brush.color=0x1193ecff
                brush.strokeWidth=3f
                for(y in 184..444 step 52){
                    for(i in 0..7){
                        val x=20f+40*i
                        drawLine(x,y-4f,x+20,y+4f,brush)
                        drawLine(x+20,y+4f,x+40,y-4f,brush)
                    }
                }
            }
            2->{
                brush.style=Paint.Style.STROKE
                brush.strokeWidth=3f
                for(i in 0..4)dot(180f,314f,34f+i*28,0x17ffd6ef)
                brush.style=Paint.Style.FILL
            }
        }
        for(i in 0..4){
            panel(17+13*i,67,9,4,if(i<m.points)mint else water,2f)
            panel(204+13*i,67,9,4,if(i<m.against)coral else water,2f)
        }
        if(series)for(i in 0..1){
            dot(113f+i*10,63f,3.5f,if(home>i)mint else water)
            dot(153f+i*10,63f,3.5f,if(away>i)coral else water)
        }
    }
    private fun Canvas.court(){
        drawColor(navy)
        panel(16,80,328,468,sand,5f)
        panel(20,84,320,460,courts[m.style],1f)
        courtPaint()
        panel(179,154,2,320,0x66ffedca,0f)
        for(i in 0..1)panel(20,154+i*320,320,2,0x66ffedca,0f)
        panel(20,307,320,14,0x55233944,0f)
        for(i in 0..39)panel(20+8*i,308,2,12,0x66ffffff,0f)
        panel(16,312,328,3,0xc0ffedca.toInt(),0f)
        label("YOU",47,27,15,mint,heavy)
        label(digits[m.points],47,62,32,mint,heavy)
        label(names[m.style],234,27,15,coral,heavy)
        label(digits[m.against],234,62,32,coral,heavy)
        label(rally[minOf(m.rally,400)],138,48,16,sand)
        button(7,"Ⅱ",286,12,57,55,water,sand,23)
        if(m.delay>0){
            label(lastScore,180,245,20,sand,heavy)
            for(i in 1..9){
                val row=Match.NET+i*18
                dot(m.project(row).toFloat(),row.toFloat(),3f,lemon)
            }
        }
        if(m.vy>0 && !m.past){
            val end=m.landing().toInt()
            val aligned=kotlin.math.abs(m.landing()-m.player)<=Match.HALF-Match.END
            if(m.practice){
                // Keep the incoming path up to date, including wall reflections.
                for(i in 1..12){
                    val row=m.y+(Match.HOME-Match.END-Match.R-m.y)*i/13
                    if(row>m.y && (m.delay<=0 || row>Match.NET+162))
                        dot(m.project(row).toFloat(),row.toFloat(),2f,0xaaffffbd.toInt())
                }
            }
            if(aligned){
                panel(end-8,491,16,5,mint,2f)
                // Target only a face return. The rounded paddle ends can
                // deflect differently, so hide the prediction on a graze.
                val aim=m.returnTarget().toInt()
                panel(aim.coerceIn(40,320)-18,84,36,15,navy,3f)
                label("AIM",aim.coerceIn(40,320),96,12,sand,heavy)
                panel(aim-6,100,12,3,mint,1f)
            }else{
                panel(end-7,491,14,5,lemon,2f)
                panel(end-2,485,4,4,lemon,2f)
            }
            contentDescription=labels[end]
        }else contentDescription="Returning"
        paddle(m.cpu,Match.AWAY,m.halfCPU(),coral)
        paddle(m.player,Match.HOME,Match.HALF,mint)
        if(splash>0){
            brush.strokeWidth=2.5f
            brush.style=Paint.Style.STROKE
            dot(sx,sy,((.18-splash)*139+8).toFloat(),sand)
            brush.style=Paint.Style.FILL
        }
        for(i in 9 downTo 1)dot(trailX[i],trailY[i],(10-i)*.9f,0x44ffff83)
        ball(m.x.toFloat(),m.y.toFloat(),9f)
        val prompt=when{
            m.vy>0 && !m.past && m.player+Match.HALF<m.landing()->"DRAG RIGHT   ››"
            m.vy>0 && !m.past && m.player-Match.HALF>m.landing()->"‹‹   DRAG LEFT"
            m.rally>=4->Match.TIPS[m.style]
            m.practice->"TRACK THE DOTS   •   AIM WITH EDGES"
            else->"DRAG HERE   •   AIM WITH THE EDGES"
        }
        label(prompt,180,589,15,mint,heavy)
        panel(54,609,252,4,water)
        panel(m.player.toInt()-14,603,28,16,mint,8f)
        if(countdown>0){
            panel(104,269,152,85,navy)
            label("READY",180,322,25,sand,heavy)
        }
    }
    private fun Canvas.menu(){
        drawColor(sand)
        val paused=page==Page.BREAK
        label(if(paused)"TIME OUT" else if(m.won())"YOU WIN" else "MATCH LOST",180,97,34,navy,slant)
        label("${m.points}   –   ${m.against}",180,166,52,water,heavy)
        label("YOU      /      ${names[m.style]}",180,201,16,navy)
        label("Longest rally   ${m.longest}",180,237,18,navy)
        if(series)label(when{
            home==2->"CHAMPION    $home – $away"
            home==1 && away==1 && !paused->"CUP    1 – 1    •    DECIDING MATCH NEXT"
            else->"CUP    $home – $away"
        },180,268,18,water,heavy,320)
        else label(if(m.practice)"Practice   •   Unranked" else Match.TIPS[m.style],180,271,16,navy)
        if(paused)button(8,"RESUME",20,314,320,56,water,sand)
        else if(series && home<2 && away<2)button(11,"NEXT RIVAL",20,314,320,56,water,sand)
        else if(series)button(4,if(home==2)"CUP WON   /   PLAY AGAIN" else "RETRY CUP",20,314,320,56,water,sand)
        if(paused || !series)button(10,if(paused)"RESTART MATCH" else "REMATCH",20,388,320,56,navy,sand)
        button(9,"CLUBHOUSE",20,462,320,56,coral,navy)
        settings()
        contentDescription=if(paused)"Paused" else if(m.won())"Won" else "Lost"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.COURT)update(dt)
        when(page){
            Page.CLUB ->c.club()
            Page.COURT ->c.court()
            else ->c.menu()
        }
        return page==Page.COURT
    }
}
