package com.ksu.phonegames.mini_golf_3d

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                           private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSED}
    private val ink=0xff0d2942.toInt()
    private val lake=0xff204c63.toInt()
    private val cream=0xfffff3cb.toInt()
    private val mist=0xffa2ccdb.toInt()
    private val mint=0xff64edb9.toInt()
    private val gold=0xffffca52.toInt()
    private val coral=0xffff7974.toInt()
    private val art=Fairway()
    @Suppress("DEPRECATION")
    private var game=saved?.getSerializable("green") as? Green ?: Green(0,false)
    private var page=if(saved?.getBoolean("playing")==true)Page.PAUSED else Page.MENU
    private val best=IntArray(3){prefs.getInt("course$it",0)}
    private var finger=-1
    private var x0=0f
    private var y0=0f
    private var header=""
    private var tally=""
    private var hole=""
    private var count=""
    private var status=""
    private var note=""
    private val power=Array(101){"Power   $it%"}
    override val measuring get()=page==Page.PLAY && (game.state==Green.ROLL || finger>=0)
    private var first=0L
    private var previous=0L
    private var frames=0
    private var worst=0L
    private var slow=0

    init {show(page)}
    private fun bestTitle()=if(best[game.course]>0)"Best   ${best[game.course]}" else "No card yet"
    private fun show(target:Page,message:String=""){
        page=target
        clearButtons()
        finger=-1
        game.valid=false
        frames=0
        art.clearTrail()
        header=Green.NAMES[game.course]
        hole="Hole ${game.number%3+1}   •   Par ${game.hole().par}"
        tally=when{
            game.practice -> "Practice"
            game.state==Green.HOLED -> "Total ${game.total()}"
            else -> "Total ${game.total()+game.strokes}"
        }
        val strokes=if(game.strokes==1)"1 stroke" else "${game.strokes} strokes"
        count=if(game.practice)strokes else "Shots ${game.strokes} / 8"
        status=when(game.state){
            Green.ROLL -> "Rolling"
            Green.OVER -> "Shot limit"
            Green.HOLED -> if(game.card())"Scorecard" else if(game.strokes==1)"Ace!" else "Holed"
            else -> "Ready"
        }
        note=when{
            message.isNotEmpty() -> message
            game.state==Green.OVER -> "Re-tee here. Earlier scores stay."
            game.state==Green.HOLED -> "$strokes   •   Par ${game.hole().par}"
            game.ball.fast -> "Too fast at the cup. Use less power."
            else -> Green.TIPS[game.number]
        }
        contentDescription=when(page){
            Page.MENU -> "Mini Golf. $header. ${bestTitle()}"
            Page.PAUSED -> "Paused. $header. $hole"
            Page.PLAY -> "$status. $header. $hole. $count. $tally. $note"
        }
        invalidate()
    }
    override fun save(out:Bundle){
        out.putSerializable("green",game)
        out.putBoolean("playing",page!=Page.MENU)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSED)}
    override fun back():Boolean{
        if(page==Page.MENU)return false
        if(page==Page.PAUSED || game.card())show(Page.MENU) else pause()
        return true
    }
    private fun start(number:Int,practice:Boolean){
        game=Green(number,practice)
        show(Page.PLAY)
    }
    override fun activate(id:Int){
        audio.play(Cue.PICK)
        when(id){
            in 1..3 -> {game=Green((id-1)*3,false);show(Page.MENU)}
            in 4..6 -> start(game.course*3+id-4,true)
            7 -> start(game.course*3,false)
            8 -> audio.effects=!audio.effects
            9 -> audio.music=!audio.music
            10 -> pause()
            11 -> show(Page.PLAY)
            12 -> show(Page.MENU)
            13 -> {game.reset();show(Page.PLAY)}
            14 -> {game.next();show(Page.PLAY)}
            15 -> start((game.course+1)%3*3,false)
            16 -> start(if(game.practice)game.number else game.course*3,game.practice)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || game.state!=Green.AIM)return
        when(e.actionMasked){
            MotionEvent.ACTION_CANCEL -> {finger=-1;game.valid=false}
            MotionEvent.ACTION_DOWN -> {
                if(game.canPull(x.toDouble(),y.toDouble())){
                    finger=e.getPointerId(0)
                    x0=x;y0=y
                }else show(Page.PLAY,"Start on the ball or the gold pad.")
            }
            MotionEvent.ACTION_MOVE -> {
                val i=e.findPointerIndex(finger)
                if(i>=0)game.aim(x0.toDouble(),y0.toDouble(),e.getX(i)*360.0/width,e.getY(i)*640.0/height)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> if(e.getPointerId(e.actionIndex)==finger){
                finger=-1
                game.aim(x0.toDouble(),y0.toDouble(),x.toDouble(),y.toDouble())
                if(game.putt()){
                    audio.play(Cue.PUTT)
                    show(Page.PLAY)
                }else show(Page.PLAY,"Pull farther to putt. Return to start to cancel.")
            }
        }
    }

    private fun roll(dt:Double){
        val now=System.nanoTime()
        if(frames==0){
            first=now;worst=0;slow=0
        }else{
            worst=max(worst,now-previous)
            if(now-previous>34_000_000)slow++
        }
        previous=now;frames++
        val hits=game.ball.rebounds
        game.advance(dt)
        if(game.ball.rebounds>hits)audio.play(Cue.RAIL)
        if(game.state==Green.ROLL)return
        if(frames>1)Log.i("Golf","fps=${(frames-1)*1000000000L/(now-first)} frames=$frames over34ms=$slow maxMs=${worst/1000000} hw=$isHardwareAccelerated")
        if(game.state==Green.HOLED || game.state==Green.OVER){
            val n=game.course
            if(game.card() && (best[n]==0 || game.total()<best[n])){
                best[n]=game.total()
                prefs.edit().putInt("course$n",best[n]).apply()
            }
            audio.play(if(game.card())Cue.WIN else if(game.state==Green.OVER)Cue.MISS else Cue.CUP)
            Log.i("Golf","stage=${game.number+1} practice=${game.practice} hole=${game.state==Green.HOLED} shots=${game.strokes} total=${game.total()} rebounds=${game.ball.rebounds}")
        }
        show(Page.PLAY)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.PLAY && game.state==Green.ROLL)roll(dt)
        c.drawColor(ink)
        when(page){
            Page.MENU->c.menu()
            Page.PAUSED->c.breakTime()
            Page.PLAY->if(game.card())c.card() else c.course()
        }
        return page==Page.PLAY && game.state==Green.ROLL
    }
    private fun Canvas.settings(){
        button(8,if(audio.effects)"Sound on" else "Sound off",15,569,160,52,lake,cream)
        button(9,if(audio.music)"Music on" else "Music off",185,569,160,52,lake,cream)
    }
    private fun Canvas.menu(){
        panel(15,19,330,148,lake,21f)
        dot(98f,91f,52f,0xff36a86c.toInt())
        dot(120f,109f,19f,ink)
        panel(119,39,4,72,cream)
        panel(122,40,41,21,coral,3f)
        art.sphere(this,71f,110f,27f)
        label("MINI",238,86,38,cream,slant)
        label("GOLF 3D",238,128,31,mint,slant)
        label("CHOOSE A COURSE",180,205,16,mist,heavy)
        for(i in 0..2)button(i+1,Green.NAMES[i],13+113*i,222,108,53,if(i==game.course)mint else lake,if(i==game.course)ink else cream)
        label("3 holes   •   Par ${game.par()}   •   ${bestTitle()}",180,313,17,gold,heavy)
        button(7,"Play round",21,338,318,58,mint,ink,20)
        label("PRACTICE   /   UNLIMITED PUTTS",180,441,15,mist,heavy)
        for(i in 0..2)button(4+i,"Hole ${i+1}",13+113*i,459,108,52,lake,cream)
        label("Pull back and release. Sink it at low speed.",180,544,16,cream)
        settings()
    }
    private fun Canvas.breakTime(){
        label("Paused",180,100,33,cream,heavy)
        label(header,180,136,21,mint)
        label(hole,180,164,17,gold)
        label("Arrows point downhill. Gold dots show rebounds.",180,205,15,cream)
        label("Return your finger to the start to cancel.",180,229,16,mist)
        button(11,"Resume",25,261,310,57,mint,ink,19)
        button(16,if(game.practice)"Restart practice" else "Restart round",25,335,310,57,lake,cream)
        button(12,"Courses",25,409,310,57,lake,cream)
        settings()
    }
    private fun Canvas.card(){
        label(header,180,70,29,mint,heavy)
        label("SCORECARD",180,106,18,cream,heavy)
        label("Hole",91,163,15,mist)
        label("Par",217,163,15,mist)
        label("Strokes",298,163,15,mist)
        for(i in 0..2){
            val index=game.course*3+i
            val g=Green.HOLES[index]
            val y=206+57*i
            panel(19,y-30,322,46,lake)
            label(Green.TITLES[index],97,y,16,cream,heavy,140)
            label(g.par.toString(),217,y,17,cream)
            label(game.scores[i].toString(),298,y,18,if(game.scores[i]<=g.par)mint else gold,heavy)
        }
        label("$tally   •   Par ${game.par()}",180,389,23,cream,heavy)
        label(bestTitle(),180,423,18,gold)
        button(15,if(game.course==2)"Play Lagoon" else "Next course",19,470,322,59,mint,ink,19)
        button(12,"Menu",19,549,154,58,lake,cream)
        button(7,"Replay",186,549,155,58,lake,cream)
    }
    private fun Canvas.course(){
        label(header,77,32,19,mint,heavy,144)
        label(hole,77,64,16,cream)
        label(count,208,32,17,cream,heavy,122)
        label(tally,208,64,16,gold)
        button(10,"Pause",276,14,75,56,lake,cream)
        art.draw(this,game)
        if(game.state==Green.AIM){
            panel(113,463,134,62,gold,30f)
            label(if(game.valid)power[(game.power*6.25).roundToInt().coerceIn(0,100)] else "PULL",180,501,19,ink,heavy)
            if(game.valid){
                panel(22,544,316,10,lake,5f)
                panel(22,544,(game.power*19.75).roundToInt(),10,if(art.previewHot)coral else mint,5f)
                for(i in 1..3)panel(21+i*79,543,2,12,ink,0f)
                label(art.previewText,180,584,17,if(art.previewHot)coral else gold,heavy)
                label("Return to start to cancel",180,615,16,cream)
            }else{
                label("Drag back from the ball or gold pad.",180,558,17,cream)
                label(note,180,590,16,gold,body,334)
                label("Arrows point downhill.",180,618,14,mist)
            }
        }else if(game.state==Green.ROLL){
            val b=game.ball
            label(when{
                b.fast->"Too fast at the cup"
                b.rebounds>0->"Bank shot"
                else->"Rolling"
            },180,525,24,if(b.fast)coral else mint,heavy)
            label("Wait for the ball to stop.",180,568,17,cream)
            panel(53,594,254,8,lake,4f)
            val speed=hypot(b.vx,b.vz)
            panel(53,594,(speed*22).roundToInt().coerceIn(1,254),8,if(speed>3.2)gold else mint,4f)
            panel(122,589,3,18,cream,1f)
            label("Below the mark to sink",180,626,14,mist)
        }else{
            label(status,180,493,26,if(game.state==Green.OVER)coral else mint,heavy)
            label(note,180,527,17,cream)
            button(12,"Courses",15,554,121,61,lake,cream)
            if(game.state==Green.OVER)button(13,"Retry hole",146,554,199,61,mint,ink,19)
            else button(14,"Next hole",146,554,199,61,mint,ink,19)
        }
    }
}
