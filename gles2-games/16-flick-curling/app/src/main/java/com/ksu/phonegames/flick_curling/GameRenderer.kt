package com.ksu.phonegames.flick_curling

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                           private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { CLUB, PLAY, PAUSED }
    private val navy=0xff092035.toInt()
    private val steel=0xff214562.toInt()
    private val mist=0xffadcde1.toInt()
    private val ice=0xffe8f7ff.toInt()
    private val mint=0xff57edc9.toInt()
    private val gold=0xffffcf66.toInt()
    private val red=0xffec3d51.toInt()
    private val blue=0xff196dcd.toInt()
    private val teams=arrayOf("Red","Blue")
    private val bends=arrayOf("Bend left","Straight","Bend right")
    private val numbers=Array(6){(it+1).toString()}
    @Suppress("DEPRECATION")
    private var s=saved?.getSerializable("sheet") as? Sheet ?: Sheet(0)
    private var selection=saved?.getInt("selection")?:0
    private var page=if(saved?.getBoolean("started")==true)Page.PAUSED else Page.CLUB
    private var frames=0
    private var began=0L
    private var previous=0L
    private var slow=0
    private var worst=0L
    private var finger=-1
    private var startX=0f
    private var startY=0f
    private var heading=""
    private var caption=""
    private var detail=""
    private var tally=""
    private var banner=""
    private var action=""
    private val records=IntArray(6){prefs.getInt("best$it",-1)}
    private var best=""
    override val measuring get()=page==Page.PLAY && (s.state==Sheet.MOVING || finger>=0)

    init { show(page) }

    private fun distance(d:Double)=if(d.isFinite())d.roundToInt().toString() else "out"
    private fun show(next:Page){
        clearButtons()
        finger=-1
        s.valid=false
        page=next
        frames=0
        val team=teams[s.actor]
        val solo=s.solo()
        heading=if(solo)"Drill ${s.lesson+1}   /   6" else "End ${s.end+1}   /   3"
        tally=if(solo)Sheet.TITLES[s.lesson] else "Red  ${s.score[0]}      Blue  ${s.score[1]}"
        best=if(records[selection]<0)"No clear yet" else "Best distance   ${records[selection]}"
        when(s.state){
            Sheet.AIM -> {
                banner="$team ready"
                caption=if(solo)Sheet.TASKS[s.lesson] else "Closest center inside the rings earns one point."
                detail=when {
                    solo -> Sheet.TIPS[s.lesson]
                    s.shortShot -> "Last shot short. Clear the red line."
                    s.off -> "Last shot out. Stay inside the rails."
                    else -> "Stone ${s.throwsUsed+1} of 6   •   Pull down and release."
                }
            }
            Sheet.MOVING -> {
                banner="$team sliding"
                caption=if(solo)Sheet.TASKS[s.lesson] else "Stone ${s.throwsUsed+1} of 6"
                detail="Wait for the stones to settle"
            }
            Sheet.RESULT -> if(solo){
                banner=if(s.passed)"Passed" else "Try again"
                caption=when {
                    s.passed -> "Distance  ${distance(s.precision)}   •   $best"
                    s.shortShot -> "Too short. Clear the red line."
                    s.off -> "Out of play. Stay inside the rails."
                    s.contactCount>0 && (s.lesson==1 || s.lesson==4) -> "Contact! Try a wider route."
                    else -> Sheet.TASKS[s.lesson]
                }
                detail=if(s.passed)Sheet.TITLES[s.lesson] else Sheet.TIPS[s.lesson]
                action=if(!s.passed)"Retry" else if(s.lesson==5)"Drills" else "Next drill"
            }else{
                val end=if(s.winner<0)"Blank end" else "${teams[s.winner]} +1"
                banner=when{
                    s.end<2 -> end
                    s.score[0]==s.score[1] -> "Match tied"
                    s.score[0]>s.score[1] -> "Red wins"
                    else -> "Blue wins"
                }
                caption="Nearest   •   Red ${distance(s.nearest[0])}    Blue ${distance(s.nearest[1])}"
                detail=if(s.end<2)"${teams[1-s.end]} opens next. Ring limit 86." else "Final end   •   $end"
                action=if(s.end<2)"Next end" else "Rematch"
            }
        }
        contentDescription=when(page){
            Page.CLUB -> "Flick Curling. ${Sheet.TITLES[selection]}. $best"
            Page.PAUSED -> "Paused. $heading. $tally"
            Page.PLAY -> "$heading. $tally. $banner. $caption. $detail"
        }
        invalidate()
    }

    override fun save(out:Bundle){
        out.putSerializable("sheet",s)
        out.putInt("selection",selection)
        out.putBoolean("started",page!=Page.CLUB)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSED)}
    override fun back():Boolean{
        if(page==Page.CLUB)return false
        if(page==Page.PAUSED || s.state==Sheet.RESULT)show(Page.CLUB) else pause()
        return true
    }
    private fun begin(lesson:Int){
        if(lesson>=0)selection=lesson
        s=Sheet(lesson)
        show(Page.PLAY)
    }
    override fun activate(id:Int){
        audio.play(Cue.PICK)
        when(id){
            in 1..6 -> { selection=id-1;show(Page.CLUB) }
            7 -> begin(selection)
            8 -> begin(-1)
            9 -> audio.effects=!audio.effects
            10 -> audio.music=!audio.music
            11 -> pause()
            12 -> show(Page.PLAY)
            13 -> show(Page.CLUB)
            14 -> begin(s.lesson)
            15 -> when{
                s.solo() && !s.passed -> begin(selection)
                s.solo() && selection==5 -> show(Page.CLUB)
                s.solo() -> begin(selection+1)
                s.end==2 -> begin(-1)
                else -> { s.nextEnd();show(Page.PLAY) }
            }
            in 16..18 -> if(finger<0 && s.state==Sheet.AIM)s.curve=17-id
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || s.state!=Sheet.AIM)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN -> if(x in 16f..344f && y in 330f..488f){
                finger=e.getPointerId(0)
                startX=x
                startY=y
            }
            MotionEvent.ACTION_CANCEL -> {finger=-1;s.valid=false}
            MotionEvent.ACTION_MOVE -> {
                val i=e.findPointerIndex(finger)
                if(i>=0)s.aim((e.getX(i)*360/width-startX).toDouble(),(e.getY(i)*640/height-startY).toDouble())
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> if(e.getPointerId(e.actionIndex)==finger){
                finger=-1
                s.aim((x-startX).toDouble(),(y-startY).toDouble())
                if(s.deliver()){
                    audio.play(Cue.SLIDE)
                    show(Page.PLAY)
                }
            }
        }
    }

    private fun tick(dt:Double){
        val now=System.nanoTime()
        if(frames==0){
            began=now
            slow=0
            worst=0
        }else{
            worst=maxOf(worst,now-previous)
            if(now-previous>34_000_000)slow++
        }
        previous=now
        frames++
        s.step(dt)
        if(s.soundHit){audio.play(Cue.STONE);s.soundHit=false}
        if(s.state==Sheet.MOVING)return
        if(frames>1)Log.i("Curl","fps=${(frames-1)*1000000000L/(now-began)} frames=$frames over34ms=$slow maxMs=${worst/1000000} hw=$isHardwareAccelerated")
        if(s.state==Sheet.RESULT){
            if(s.passed && (records[selection]<0 || records[selection]>s.precision.roundToInt())){
                records[selection]=s.precision.roundToInt()
                prefs.edit().putInt("best$selection",records[selection]).apply()
            }
            audio.play(if(s.passed || s.winner>=0)Cue.WIN else Cue.MISS)
            Log.i("Curl","stage=${if(s.solo())s.lesson+1 else s.end+1} solo=${s.solo()} pass=${s.passed} hits=${s.contactCount} winner=${s.winner} score=${s.score[0]}-${s.score[1]}")
        }
        show(Page.PLAY)
    }

    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.PLAY && s.state==Sheet.MOVING)tick(dt)
        c.drawColor(navy)
        when(page){
            Page.CLUB -> c.club()
            Page.PAUSED -> c.breakRoom()
            Page.PLAY -> c.rink()
        }
        return page==Page.PLAY && s.state==Sheet.MOVING
    }

    private fun Canvas.soundControls(){
        button(9,if(audio.effects)"Sound on" else "Sound off",16,567,158,52,steel,ice)
        button(10,if(audio.music)"Music on" else "Music off",186,567,158,52,steel,ice)
    }
    private fun Canvas.stone(x:Float,y:Float,team:Int,scale:Float=1f){
        save()
        translate(x,y)
        scale(scale,scale)
        dot(0f,2f,14f,0x46102c4a)
        dot(0f,0f,14f,navy)
        dot(0f,-.6f,12.7f,0xff708598.toInt())
        dot(0f,-1.7f,11.7f,mist)
        dot(0f,-1f,10.4f,navy)
        dot(0f,-1f,9.4f,if(team==0)red else blue)
        rotate(if(team==0)-32f else 32f)
        panel(-7,-3,14,6,navy,3f)
        panel(-7,-5,14,5,ice,3f)
        panel(-5,-4,10,3,if(team==0)red else blue,2f)
        restore()
    }
    private fun Canvas.club(){
        panel(16,19,328,149,steel,18f)
        dot(180f,91f,66f,blue)
        dot(180f,91f,48f,ice)
        dot(180f,91f,29f,red)
        dot(180f,91f,11f,ice)
        stone(95f,107f,0,3.2f)
        stone(250f,78f,1,3.2f)
        label("FLICK CURLING",180,210,36,ice,slant)
        label("SOLO   /   SELECT A DRILL",180,243,15,mint,heavy)
        for(i in 0..5)button(i+1,numbers[i],18+55*i,258,49,48,
            if(i==selection)mint else steel,if(i==selection)navy else if(records[i]>=0)gold else ice,19)
        label(Sheet.TITLES[selection],180,338,22,ice,heavy)
        label(Sheet.TASKS[selection],180,362,16,mist,body,324)
        button(7,"Practice",16,379,158,55,mint,navy,18)
        label(best,265,412,16,gold,body,153)
        button(8,"Two players   /   3 ends",16,458,328,55,ice,navy,18)
        label("Share the phone. Three stones each per end.",180,539,15,mist)
        soundControls()
    }
    private fun Canvas.breakRoom(){
        stone(180f,93f,s.actor,3.7f)
        label("Paused",180,200,32,ice,heavy)
        label(heading,180,234,17,mint)
        label(tally,180,262,20,ice)
        button(12,"Resume",36,296,288,58,mint,navy,20)
        button(14,if(s.solo())"Restart drill" else "Restart match",36,368,288,58,steel,ice)
        button(13,"Club menu",36,440,288,58,steel,ice)
        soundControls()
    }
    private fun Canvas.guide(){
        var x=180f
        var y=456f
        val pieces=(s.travel/4).toInt()
        for(i in 1..pieces){
            val f=i.toDouble()/pieces
            val px=s.pointX(f)
            val py=s.pointY(f)
            if(px<=30 || px>=330 || py<=94)break
            if(s.stones.any{it.active && hypot(it.x-px,it.y-py)<28})break
            x=px.toFloat()
            y=py.toFloat()
            if(i%3==0){
                dot(x,y,3f,navy)
                dot(x,y,1.5f,gold)
            }
        }
        // The line stops at first contact. The lower gauge shows the
        // full pull, with a notch for the distance to the center line.
        val reach=(-s.sy/386.0).coerceIn(0.0,1.0)
        val center=((Sheet.START-Sheet.Y)/386.0*304).roundToInt()
        panel(28,476,304,6,mist)
        panel(28,476,(304*reach).roundToInt(),6,if(y+Sheet.R<=Sheet.HOG)blue else red)
        panel(27+center,472,3,14,navy)
        brush.style=Paint.Style.STROKE
        brush.strokeWidth=2.5f
        dot(x,y,14f,navy)
        brush.style=Paint.Style.FILL
        dot(x,y,4f,gold)
    }
    private fun Canvas.rink(){
        label(heading,81,28,17,mint,heavy,145)
        label(tally,81,55,17,ice,body,145)
        panel(160,13,111,49,if(s.state==Sheet.RESULT)steel else if(s.actor==0)0xffbc233c.toInt() else blue)
        label(banner,215,43,16,ice,heavy,101)
        button(11,"Pause",278,13,73,49,steel,ice)
        panel(10,74,340,420,steel,7f)
        panel(16,80,328,408,ice,0f)
        for(i in 0..35){
            brush.color=0x125073a9
            brush.strokeWidth=1f
            drawLine(20f+i*8,88f,53f+i*8,483f,brush)
        }
        dot(180f,189f,86f,blue)
        dot(180f,189f,63f,ice)
        dot(180f,189f,40f,red)
        dot(180f,189f,17f,ice)
        panel(16,188,328,2,0x703d526e,0f)
        panel(179,80,2,375,0x703d526e,0f)
        dot(180f,189f,3f,navy)
        val goal=when(s.lesson){0->42f;1->36f;3->35f;4->29f;else->0f}
        if(goal>0){
            val at=if(s.lesson==4)124f else 180f
            for(j in 0..23){
                val a=j*PI/12
                val x=at+goal*cos(a).toFloat()
                val y=189f+goal*sin(a).toFloat()
                dot(x,y,2.2f,navy)
                dot(x,y,1.2f,gold)
            }
        }
        if(s.lesson==4){
            dot(124f,189f,13f,navy)
            dot(124f,189f,11f,gold)
            dot(124f,189f,3f,navy)
        }
        panel(16,403,328,3,red,0f)
        if(s.state==Sheet.AIM){
            panel(16,407,328,81,0xffc4e8f9.toInt(),0f)
            label(if(s.valid)"POWER" else "PULL",92,451,19,steel,heavy)
            label(if(s.valid)"${(-s.sy*100/386).roundToInt()}%" else "DOWN",268,451,19,steel,heavy)
            if(!s.valid)label(if(finger<0)"Start here" else "Pull farther",180,428,14,steel)
            if(s.valid)guide()
            stone(180f,456f,s.actor)
        }
        for(a in s.stones)if(a.active){
            if(s.state==Sheet.MOVING){
                // Ice dust follows the moving stone and struck guards.
                for(i in 1..4)dot((a.x-a.vx*i*.029).toFloat(),(a.y-a.vy*i*.029).toFloat(),
                    (9-i*1.6f),if(a.team==0)0x42ec3d51 else 0x42196dcd)
            }
            stone(a.x.toFloat(),a.y.toFloat(),a.team)
        }
        label(caption,180,519,17,ice,body,330)
        val tip=when{
            s.state!=Sheet.AIM || !s.valid->detail
            Sheet.START+s.sy+Sheet.R>Sheet.HOG->"Too short • pull past the red line"
            else->"Center notch marks a straight draw • lift to throw"
        }
        label(tip,180,544,16,if(s.state==Sheet.RESULT)gold else mist,body,330)
        when(s.state){
            Sheet.AIM -> for(i in 0..2){
                val on=s.curve==1-i
                button(16+i,bends[i],16+i*112,564,104,55,if(on)mint else steel,if(on)navy else ice)
            }
            Sheet.MOVING -> label("ON THE ICE",180,600,20,mint,slant)
            Sheet.RESULT -> {
                button(13,"Menu",16,564,87,55,steel,ice)
                if(s.passed)button(14,"Retry",111,564,87,55,steel,ice)
                val x=if(s.passed)206 else 111
                button(15,action,x,564,344-x,55,mint,navy,18)
            }
        }
    }
}
