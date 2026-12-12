package com.ksu.phonegames.word_trail

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSE,RESULT}
    private var level=(saved?.getInt("level")?:prefs.getInt("last",0)).coerceIn(0,Trail.NAMES.lastIndex)
    @Suppress("DEPRECATION")
    private var t=saved?.getSerializable("trail") as? Trail ?: Trail(level,false)
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val ink=0xff122e32.toInt()
    private val fern=0xff296359.toInt()
    private val moss=0xff6cc79b.toInt()
    private val pine=0xff164441.toInt()
    private val gold=0xffffc554.toInt()
    private val cream=0xffffefce.toInt()
    private val bark=0xff875139.toInt()
    private val sky=LinearGradient(0f,0f,0f,200f,0xff80cfbe.toInt(),cream,Shader.TileMode.CLAMP)
    private val glyph=Array(26){('A'+it).toString()}
    private val digits=Array(12){(it+1).toString()}
    private val path=Path()
    private var hint=IntArray(0)
    private var finger=-1
    private var elapsed=0.0
    private var tick=-1L
    private var status=""
    private var typed=""
    private var notice=""
    private var linger=0f
    private var wave=0f
    private val amber=0xffffb87f.toInt()
    private val correctPrefix=BooleanArray(3)
    private var valid=false
    private fun checkPath(){
        valid=false
        for(i in 0..2){
            correctPrefix[i]=!t.found[i] && t.length>0 && t.error==0 && t.targets[i].startsWith(typed)
            if(correctPrefix[i])valid=true
        }
    }
    private fun best(i:Int)=prefs.getLong("best_$i",0)
    private fun format(v:Long)="${v/60000}:"+((v/1000)%60).toString().padStart(2,'0')
    private fun refresh(){
        contentDescription=when(page){
            Page.MENU->"Word Trail "+Trail.NAMES[level]
            Page.PLAY->"${t.count} / 3|$notice|$typed"
            Page.PAUSE->"Paused"
            Page.RESULT->"Trail clear|"+t.count
        }
    }
    private fun cancel(){
        finger=-1
        t.clear()
        typed=""
        refresh()
    }
    private fun show(p:Page){
        page=p
        clearButtons();cancel();invalidate()
    }
    private fun start(i:Int,practice:Boolean){
        level=i
        t=Trail(i,practice)
        tick=-1
        notice=""
        linger=0f
        elapsed=0.0
        if(!practice)prefs.edit().putInt("last",i).apply()
        hint=if(practice)t.hint() else IntArray(0)
        show(Page.PLAY)
    }
    override fun save(out:Bundle){
        cancel()
        out.putSerializable("trail",t)
        out.putInt("level",level)
        out.putString("page",page.name)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            in 0..11->{level=id;audio.play(Cue.LEAF);refresh()}
            12,13->start(level,id==13)
            14->pause()
            15->show(Page.PLAY)
            16->start(level,t.practice)
            17->show(Page.MENU)
            18->start(level+1,t.practice)
            19->{audio.effects=!audio.effects;audio.play(Cue.LEAF)}
            20->audio.music=!audio.music
            21->{
                cancel()
                hint=t.hint()
                t.assisted=true
                wave=0f
                audio.play(Cue.HINT)
            }
        }
    }
    private fun finish(){
        if(!t.assisted && !t.practice && (best(level)==0L || best(level)>t.elapsed))
            prefs.edit().putLong("best_$level",max(1L,t.elapsed)).apply()
        Log.i("Trail","stage=${level+1} practice=${t.practice} words=${t.count} errors=${t.misses} aided=${t.assisted}")
        audio.play(Cue.FINISH)
        show(Page.RESULT)
    }
    private fun feedback(code:Int)=when(code){
        Trail.FOUND->"Found!"
        Trail.DUPLICATE->"Already found"
        Trail.REUSE->"Use each tile once"
        Trail.JUMP->"Connect neighbors only"
        Trail.OUTSIDE->"Stay on the board"
        else->"Try a listed word"
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(t.begin(x,y)){
                finger=e.getPointerId(0)
                linger=0f;notice="";typed=t.text();checkPath()
                audio.play(Cue.LEAF)
                refresh()
            }
            MotionEvent.ACTION_MOVE->{
                val index=e.findPointerIndex(finger)
                if(index<0)return
                var changed=false
                for(j in 0 until e.historySize){
                    if(t.move(e.getHistoricalX(index,j)*360/width,e.getHistoricalY(index,j)*640/height))changed=true
                }
                if(t.move(e.getX(index)*360/width,e.getY(index)*640/height) || changed || t.error!=0){
                    typed=if(t.error==0)t.text() else feedback(t.error)
                    checkPath()
                    if(t.error==0)audio.play(Cue.LEAF)
                    refresh()
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                finger=-1
                val code=t.release(x,y)
                typed=""
                notice=feedback(code)
                linger=1f
                audio.play(if(code==Trail.FOUND)Cue.GOOD else Cue.ERROR)
                if(t.count==3){finish();return}
                if(code==Trail.FOUND)hint=if(t.practice)t.hint() else IntArray(0)
                refresh()
            }
            MotionEvent.ACTION_CANCEL->cancel()
        }
    }
    private fun Canvas.peak(x:Int,y:Int,w:Int,h:Int,color:Int){
        path.reset()
        path.moveTo(x.toFloat(),y.toFloat())
        path.lineTo((x-w).toFloat(),(y+h).toFloat())
        path.lineTo((x+w).toFloat(),(y+h).toFloat())
        path.close()
        brush.color=color
        drawPath(path,brush)
    }
    private fun Canvas.forest(){
        brush.shader=sky
        drawRect(0f,0f,360f,168f,brush)
        brush.shader=null
        dot(288f,72f,33f,gold)
        peak(98,57,142,106,fern)
        peak(98,57,42,31,cream)
        peak(227,77,135,89,0xff438a75.toInt())
        peak(227,77,37,24,cream)
        for(i in 0..22){
            val h=(37*i)%43
            val x=i*17
            for(j in 0..2)peak(x,115-h+j*14,13+j*5,38,if(i%2==0)pine else ink)
        }
        panel(0,157,360,61,ink,0f)
    }
    private fun Canvas.settings(){
        button(19,if(audio.effects)"Sound on" else "Sound off",17,570,158,48,fern,cream)
        button(20,if(audio.music)"Music on" else "Music off",185,570,158,48,fern,cream)
    }
    private fun Canvas.home(){
        forest()
        label("WORD TRAIL",180,48,34,ink,slant)
        label("Drag through letters to spell each word.",180,183,16,cream)
        for(i in 0..11)button(i,digits[i]+if(best(i)>0)" ✓" else "",17+i%4*83,207+i/4*54,77,48,
            if(level==i)gold else fern,if(level==i)ink else cream,18)
        label(Trail.NAMES[level],180,405,24,moss,heavy)
        label(if(best(level)>0)"Best time   "+format(best(level)) else "Horizontal, vertical or diagonal",180,429,15,cream)
        button(12,"Play trail ${level+1}",17,448,326,50,gold,ink,18)
        button(13,"Practice with a guide",17,508,326,47,pine,cream)
        settings()
    }
    private fun Canvas.link(a:Int,b:Int,color:Int){
        brush.color=color
        brush.strokeWidth=11f
        drawLine(Trail.x(a).toFloat(),Trail.y(a).toFloat(),Trail.x(b).toFloat(),Trail.y(b).toFloat(),brush)
    }
    private fun Canvas.board(dt:Double){
        elapsed+=dt*1000
        t.elapsed+=elapsed.toLong();elapsed-=elapsed.toLong()
        wave=(wave+dt.toFloat())%60f
        linger-=dt.toFloat()
        if(tick!=t.elapsed/1000){
            tick=t.elapsed/1000
            status=Trail.NAMES[level]+"   •   "+if(t.practice)"Practice" else format(t.elapsed)
        }
        // A trail map grows across the lower edge of the board as words are found.
        for(i in 0..10){
            val h=(i*13+level*17)%33
            peak(i*36,627-h,58,54+h,if(i%2==0)pine else fern)
        }
        for(i in 0..2){
            val x=48+i*132
            if(i<2)panel(x,616,132,3,if(i<t.count-1)moss else fern,1f)
            dot(x.toFloat(),618f,8f,ink)
            dot(x.toFloat(),618f,5f,if(i<t.count)gold else fern)
        }
        label(status,135,39,20,cream,heavy,255)
        button(14,"Pause",274,10,77,48,fern,cream)
        for(i in 0..2){
            val x=16+111*i
            panel(x,70,105,39,if(t.found[i])moss else pine)
            label(t.targets[i]+if(t.found[i])" ✓" else "",x+52,96,18,if(t.found[i])ink else cream,heavy,97)
            if(t.length>0 && correctPrefix[i]){
                panel(x+6,102,93*t.length/t.targets[i].length,4,gold,2f)
            }
        }
        val guide=hint.isNotEmpty() && t.length==0
        label(when{
            t.length>0->typed
            linger>0->notice
            guide->"Start at the gold tile"
            else->"Trace a word above"
        },180,148,22,gold,heavy)
        for(i in 0..15){
            val x=Trail.x(i)
            val y=Trail.y(i)
            panel(x-36,y-35,72,72,bark)
            panel(x-36,y-36,72,67,cream)
            panel(x-25,y-33,50,3,Color.WHITE)
        }
        if(guide){
            for(i in 1 until hint.size)link(hint[i-1],hint[i],moss)
            dot(Trail.x(hint[0]).toFloat(),Trail.y(hint[0]).toFloat(),29f+sin(wave*5)*3,gold)
            val v=wave*2%(hint.size+1)
            val a=v.toInt()
            if(a<hint.lastIndex){
                val x=Trail.x(hint[a]);val y=Trail.y(hint[a])
                dot(x+(v-a)*(Trail.x(hint[a+1])-x),y+(v-a)*(Trail.y(hint[a+1])-y),10f,gold)
            }
        }
        val stroke=if(valid)gold else amber
        for(i in 0 until t.length){
            val k=t.path[i]
            if(i>0)link(t.path[i-1],k,stroke)
            dot(Trail.x(k).toFloat(),Trail.y(k)-2f,30f,stroke)
            if(i==0)dot(Trail.x(k)-26f,Trail.y(k)-26f,5f,fern)
        }
        for(i in 0..15)label(glyph[t.grid[i]-'A'],Trail.x(i),Trail.y(i)+9,32,ink,heavy)
        val help=when{
            t.length==0->"Slide back one tile to correct a letter."
            t.error!=0->"Lift to start a new trail."
            !valid->"No match yet. Slide back to correct."
            typed in t.targets->"Lift to submit this word"
            else->"Follow the letters in the marked word"
        }
        label(help,180,525,16,moss)
        if(!t.practice)button(21,"Show path   •   No best time",32,549,296,53,fern,cream)
        else label("Follow the path. Lift to submit.",180,583,18,cream)
    }
    private fun Canvas.report(){
        forest()
        val paused=page==Page.PAUSE
        label(if(paused)"Paused" else "Trail clear",180,201,31,gold,heavy)
        label(Trail.NAMES[level],180,241,22,cream)
        label("${t.count} / 3 words    •    "+format(t.elapsed),180,278,18,moss)
        label(when{
            t.practice || t.assisted->"Guided run   •   No best time"
            best(level)>0->"Best time   "+format(best(level))
            else->"Find every listed word"
        },180,313,16,cream)
        when{
            paused->button(15,"Resume",32,346,296,50,gold,ink)
            t.practice->button(12,"Try without a guide",32,346,296,50,gold,ink)
            level<11->button(18,"Next   •   "+Trail.NAMES[level+1],32,346,296,50,gold,ink)
            else->label("End of the trail",180,381,21,gold,heavy)
        }
        button(16,"Restart",32,411,296,50,moss,ink)
        button(17,"Trail map",32,476,296,50,pine,cream)
        settings()
    }
    init{if(t.practice || t.assisted)hint=t.hint();refresh()}
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(ink)
        when(page){
            Page.MENU->home()
            Page.PLAY->board(dt)
            else->report()
        }
        page==Page.PLAY
    }
}
