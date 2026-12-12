package com.ksu.phonegames.moon_bounce

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{POSTER,SHOW,REST,FINISH}
    private val art=Stage()
    private val night=0xff251838.toInt()
    private val plum=0xff55336b.toInt()
    private val cream=0xffffedc7.toInt()
    private val lemon=0xffffcf58.toInt()
    private val mint=0xff7deac0.toInt()
    private val rose=0xffff8b9c.toInt()
    private val haze=0xffd9c7ed.toInt()
    private val counts=Array(11){it.toString()}
    private var level=saved?.getInt("act")?:0
    @Suppress("DEPRECATION")
    private var game=saved?.getSerializable("circus") as? Circus ?: Circus(0,true)
    private var page=when(saved?.getString("page")){
        "SHOW","REST"->Page.REST
        "FINISH"->Page.FINISH
        else->Page.POSTER
    }
    private var elapsed=0.0
    private val records=IntArray(12){prefs.getInt("act$it",-1)}
    private var finger=-1
    private var score=""
    private val triangle=Path()
    private val preview=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=3f}
    override val measuring get()=page==Page.SHOW && game.state==Circus.FLY
    init{refresh()}
    private fun refresh(){
        score="${game.stars} / ${game.totalStars()}"
        contentDescription=when(page){
            Page.POSTER->"Moon Bounce. ${Circus.NAMES[level]}"
            Page.REST->"Paused"
            Page.FINISH->if(game.state==Circus.BOW)"Bravo. $score stars. ${game.sweets} treats." else "Retry."
            Page.SHOW->if(game.state==Circus.READY)"Ready. ${Circus.NAMES[level]}" else "Flying. $score stars. ${game.sweets} treats."
        }
    }
    private fun show(next:Page){
        clearButtons()
        finger=-1
        page=next
        refresh()
        invalidate()
    }
    override fun save(out:Bundle){
        out.putSerializable("circus",game)
        out.putInt("act",level)
        out.putString("page",page.name)
    }
    override fun pause(){
        if(page==Page.SHOW){
            if(finger>=0)game.cancel()
            show(Page.REST)
        }
    }
    override fun back():Boolean{
        if(page==Page.POSTER)return false
        if(page==Page.SHOW)pause() else show(Page.POSTER)
        return true
    }
    private fun play(gentle:Boolean){
        game=Circus(level,gentle)
        show(Page.SHOW)
    }
    override fun activate(id:Int){
        audio.play(Cue.PICK)
        when(id){
            in 1..6->{level=id-1;refresh()}
            7->play(true)
            8->play(false)
            9->audio.effects=!audio.effects
            10->audio.music=!audio.music
            11->pause()
            12->show(Page.SHOW)
            13->show(Page.POSTER)
            14->play(game.gentle)
            15->{level=(level+1)%6;play(game.gentle)}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.SHOW)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(y>=75f){
                if(game.state==Circus.READY)audio.play(Cue.BOUNCE)
                finger=e.getPointerId(0)
                game.steer(x.toDouble())
                refresh()
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(finger)
                if(i>=0)game.steer(e.getX(i)*360.0/width)
            }
            MotionEvent.ACTION_CANCEL->{finger=-1;game.cancel()}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                game.release(x.toDouble())
                finger=-1
            }
        }
    }
    private fun tick(dt:Double){
        val missed=game.misses
        val last=game.index
        val sweets=game.sweets
        game.advance(dt)
        when{
            game.state>=Circus.BOW->{
                if(game.state==Circus.BOW){
                    val k=level+if(game.gentle)0 else 6
                    records[k]=max(records[k],game.sweets)
                    prefs.edit().putInt("act$k",records[k]).apply()
                    audio.play(Cue.WIN)
                }else audio.play(Cue.MISS)
                Log.i("Moon","stage=${level+1} gentle=${game.gentle} win=${game.state==Circus.BOW} stars=${game.stars} treats=${game.sweets} misses=${game.misses}")
                show(Page.FINISH)
            }
            game.misses!=missed->{refresh();audio.play(Cue.MISS)}
            game.index!=last->{
                refresh()
                audio.play(when{game.sweets!=sweets->Cue.PAL;game.star()->Cue.BOUNCE;else->Cue.STAR})
            }
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page!=Page.REST)elapsed+=dt
        if(page==Page.SHOW)tick(dt)
        c.drawColor(night)
        when(page){
            Page.POSTER->c.poster()
            Page.SHOW->c.act()
            Page.REST->c.rest()
            Page.FINISH->c.finish()
        }
        return page!=Page.REST
    }
    private fun Canvas.arrow(x:Float,y:Float,dir:Int,size:Float,color:Int){
        triangle.rewind()
        triangle.moveTo(x-dir*size*.68f,y-size)
        triangle.lineTo(x+dir*size,y)
        triangle.lineTo(x-dir*size*.68f,y+size)
        triangle.close()
        brush.color=color;drawPath(triangle,brush)
    }
    private fun Canvas.action(id:Int,name:String,y:Int,color:Int){
        button(id,"",26,y,308,62,color,night,18,23f)
        arrow(64f,y+31f,1,15f,night)
        label(name,196,y+37,19,night,heavy,212)
    }
    private fun Canvas.sound(){
        button(9,if(audio.effects)"Sound on" else "Sound off",14,573,160,50,plum,cream,16)
        button(10,if(audio.music)"Music on" else "Music off",186,573,160,50,plum,cream,16)
    }
    private fun Canvas.headline(){
        save();clipRect(0,0,360,228)
        translate(0f,-70f)
        art.stage(this,level)
        val wave=sin(elapsed*2.4).toFloat()
        art.mouse(this,-1,87f,223f+26*wave,20*wave,112f)
        art.mouse(this,1,273f,216f-26*wave,-24*wave,112f)
        art.stamp(this,art.star,179f,196f+8*wave,80f)
        restore()
    }
    private fun Canvas.poster(){
        headline()
        label("MOON BOUNCE",180,47,33,night,slant)
        label("MOON BOUNCE",180,44,33,lemon,slant)
        label(Circus.NAMES[level],180,264,23,cream,heavy)
        for(i in 0..5){
            val x=15+56*i
            button(i+1,counts[i+1],x,282,50,50,if(level==i)lemon else plum,if(level==i)night else cream,19,21f)
            if(max(records[i],records[i+6])>=0)art.stamp(this,art.star,x+39f,327f,24f)
        }
        action(7,"Gentle",358,mint)
        action(8,"Three hearts",434,lemon)
        art.stamp(this,art.star,292f,390f,40f)
        art.stamp(this,art.heart,292f,465f,37f)
        val best=max(records[level],records[level+6])
        label(if(best<0)"Catch the mouse in the glowing ring." else "Best treats   $best / ${Circus.ROUTES[level].length/2}",
            180,536,17,haze)
        sound()
    }
    private fun Canvas.act(){
        val g=game
        val x=g.center.toFloat()
        val goal=g.target().toFloat()
        val seat=g.seat().toFloat()
        val tilt=g.tilt().toFloat()
        val side=g.side
        val u=g.u()
        val color=if(g.aligned())mint else lemon
        art.stage(this,level)
        art.stamp(this,art.star,28f,35f,40f)
        label(score,79,42,18,cream,heavy)
        if(g.gentle)label("Gentle",166,42,18,mint,heavy)
        else for(i in 0 until g.hearts)art.stamp(this,art.heart,133f+31*i,34f,30f)
        art.stamp(this,art.treats[level%3],232f,35f,34f)
        label(counts[g.sweets],262,42,18,cream,heavy)
        button(11,"",281,9,66,52,plum,cream)
        panel(302,24,7,23,cream,2f);panel(318,24,7,23,cream,2f)
        for(i in 1..17){
            val f=i/18.0
            if(f>u)dot(g.x(f).toFloat(),g.y(f).toFloat()-25f,2.1f,0x99fff5c9.toInt())
        }
        // Glitter trails behind the real path, including the short safety bounce.
        for(i in 1..6){
            val f=u-i*.024
            if(f<=0)break
            val px=g.x(f).toFloat()+side*(if(i%2==0)7 else -7)
            val py=g.y(f).toFloat()-22
            dot(px,py,4.2f-.48f*i,if(i%2==0)lemon else rose)
        }
        if(u<.54)art.stamp(this,if(g.star())art.star else art.treats[(level+g.index/2)%3],
            g.x(.5).toFloat(),g.y(.5).toFloat()-22f,48f)
        if(g.rescue){
            for(i in -2..2)dot(goal+i*13,426f+abs(i)*3,14f,cream)
            label("Bounce!",180,124,19,cream,heavy)
        }
        art.seesaw(this,x,tilt)
        art.mouse(this,-side,x-side*Circus.ARM,416f+side*tilt*Circus.RISE,0f)
        val radius=if(g.gentle)36f else 30f
        preview.color=color
        drawCircle(goal,403f,radius,preview)
        if(g.state==Circus.FLY){
            // Countdown ends at touchdown, including on retries.
            val r=radius+6f
            preview.color=cream
            drawArc(goal-r,403f-r,goal+r,403f+r,-90f,360f*(1f-u.toFloat()),false,preview)
            preview.color=color
        }
        if(g.aligned())dot(goal,403f,radius,0x338effc1)
        if(g.glow>0){
            for(i in 0..9){
                val a=i*PI/5
                val r=30+80*(.44-g.glow)
                dot(x-side*58+(cos(a)*r).toFloat(),419+(sin(a)*r).toFloat(),3f,lemon)
            }
        }
        val spin=if(level>=2 && !g.rescue)360f*u.toFloat()*side else 21f*sin(2*PI*u).toFloat()*side
        art.mouse(this,side,g.airX().toFloat(),g.feet().toFloat()-25,spin)
        panel(10,538,340,82,plum,28f)
        panel(24,577,312,5,night,2f)
        // Full catch interval and optional narrower treat target use model limits.
        val outer=g.reach().toInt()
        val left=max(21,goal.toInt()-outer)
        val right=min(339,goal.toInt()+outer)
        panel(left,573,right-left,12,if(g.aligned())mint else lemon,6f)
        dot(goal,579f,24f,night)
        drawCircle(goal,579f,24f,preview)
        if(!g.star() && !g.gentle){
            preview.color=rose
            drawCircle(goal,579f,g.sweetReach().toFloat(),preview)
        }
        dot(seat,579f,14f,if(!g.star() && g.perfect())rose else if(g.aligned())mint else cream)
        if(!g.star() && g.perfect())art.stamp(this,art.treats[(level+g.index/2)%3],seat,579f,22f)
        if(!g.aligned())arrow((goal+seat)*.5f,579f,if(goal>seat)1 else -1,10f,lemon)
        if(g.state==Circus.READY){
            panel(33,264,294,73,night,18f)
            arrow(60f,298f,-1,13f,lemon)
            arrow(300f,298f,1,13f,lemon)
            label("Slide to catch",180,294,20,cream,heavy)
            label("Line up the two circles",180,318,16,haze)
            val hand=(goal+44*sin(elapsed*2).toFloat()).coerceIn(26f,334f)
            dot(hand,579f,14f,lemon)
            panel(hand.toInt()-7,581,14,31,lemon,7f)
        }else label(if(g.rescue)"Try the same ring again" else if(g.star())"Rescue the star!" else "Catch the center for a treat",
            180,520,16,cream)
    }
    private fun Canvas.rest(){
        art.mouse(this,-1,180f,112f,0f,137f)
        label("Paused",180,237,32,cream,heavy)
        action(12,"Resume",274,mint)
        button(14,"Restart",26,356,308,59,plum,cream)
        button(13,"Acts",26,434,308,59,plum,cream)
        sound()
    }
    private fun Canvas.finish(){
        headline()
        val won=game.state==Circus.BOW
        label(if(won)"Bravo!" else "Encore?",180,277,34,lemon,heavy)
        label("$score stars    •    ${game.sweets} treats",180,311,19,cream)
        label(if(won)"Best streak   ${game.bestChain}" else "Slide the dot inside the ring.",180,344,16,haze)
        if(won)action(15,"Next act",385,mint)else action(14,"Try again",385,lemon)
        button(13,"Acts",26,464,149,59,plum,cream)
        if(won)button(14,"Replay",185,464,149,59,plum,cream)
        else button(7,"Gentle",185,464,149,59,mint,night)
        sound()
    }
}
