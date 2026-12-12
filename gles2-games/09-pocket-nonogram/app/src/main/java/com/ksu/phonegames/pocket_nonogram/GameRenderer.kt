package com.ksu.phonegames.pocket_nonogram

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
    private var level=(saved?.getInt("level")?:prefs.getInt("last",0)).coerceIn(0,Pattern.NAMES.lastIndex)
    @Suppress("DEPRECATION")
    private var p=saved?.getSerializable("pattern") as? Pattern ?: Pattern(level)
    private var page=when(saved?.getString("page")){
        "PAUSE","PLAY"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val plum=0xff422441.toInt()
    private val pink=0xffb13162.toInt()
    private val ivory=0xfffff6dd.toInt()
    private val peach=0xfff3dac5.toInt()
    private val leaf=0xff117264.toInt()
    private val yellow=0xffffd146.toInt()
    private val pool=intArrayOf(pink,leaf,0xff9042aa.toInt(),0xff2168ac.toInt())
    private val step get()=270/p.n
    private val x0=76
    private val y0=156
    private var tool=(saved?.getInt("tool",1)?:1).coerceIn(1,2)
    private var hint:IntArray?=saved?.getIntArray("hint")
    private var finger=-1
    private var anchor=-1
    private var before=byteArrayOf()
    private var axis=0
    private var tipCell=-1
    private var tip=""
    private var detail=""
    private var status=""
    private var pulse=0f
    private var timer=0.0
    private var second=-1L
    private var cols=emptyArray<List<String>>()
    private fun size(l:Int)=Pattern.DESIGNS[l].size
    private fun best(i:Int)=prefs.getLong("time_$i",0)
    private fun ready(i:Int)=prefs.contains("progress_$i")
    private fun format(t:Long)="${t/60000}:"+((t/1000)%60).toString().padStart(2,'0')
    private fun persist(){
        if(page!=Page.PLAY && page!=Page.PAUSE)return
        prefs.edit().putString("progress_${p.level}",p.cells.joinToString(""))
            .putLong("elapsed_${p.level}",p.elapsed).putInt("moves_${p.level}",p.strokes)
            .putBoolean("help_${p.level}",p.assisted).apply()
    }
    private fun refresh(){
        val h=hint
        val impossible=p.state.any{it.toInt()<0}
        tip=when{
            h!=null && h[2]==0->"Erase the highlighted mistake"
            h!=null->(if(h[0]<p.n)"Row " else "Column ")+(h[0]%p.n+1)+"   •   "+
                if(h[2]==1)"Fill the gold square" else "Cross the gold square"
            impossible->"Look for ! beside a conflicting clue"
            level==0 && p.strokes==0->"Row 2 says 5. Fill the entire row."
            level==0 && p.strokes<5->"1 1 means two separate filled cells."
            else->"A tick means the filled runs fit."
        }
        detail=when{
            h!=null && h[2]==0->"Select its tool and tap again."
            h!=null->if(h[3]==1)"This clue has only one placement left." else "All ${h[3]} placements agree on that cell."
            impossible->"Undo or tap again with the same tool."
            level==0 && p.strokes==0->"Drag across five squares or tap one at a time."
            else->"Leave a gap between runs. Crosses are optional."
        }
        second=-1
        contentDescription=when(page){
            Page.MENU->"Pocket Nonogram. Pattern ${level+1}"
            Page.PLAY->"${p.strokes} strokes|$tip|"+p.cells.joinToString("")
            Page.PAUSE->"Paused"
            Page.RESULT->"Complete|"+Pattern.NAMES[p.level]
        }
    }
    private fun show(next:Page){
        clearButtons();page=next;refresh();invalidate()
    }
    private fun configure(){
        cols=Array(p.n){p.clues[p.n+it].split(' ')}
    }
    private fun start(i:Int,reset:Boolean=false){
        level=i
        p=Pattern(i)
        prefs.edit().putInt("last",i).apply()
        val data=prefs.getString("progress_$i",null)
        if(!reset && data!=null && data.length==p.cells.size && data.all{it in '0'..'2'}){
            for(j in p.cells.indices)p.cells[j]=(data[j]-'0').toByte()
            p.strokes=prefs.getInt("moves_$i",0)
            p.elapsed=prefs.getLong("elapsed_$i",0)
            p.assisted=prefs.getBoolean("help_$i",false)
            p.update()
        }
        hint=null;tool=1;timer=0.0
        configure()
        show(Page.PLAY)
        if(reset)persist()
    }
    private fun finish(){
        val edit=prefs.edit().remove("progress_$level").putBoolean("seen_$level",true)
        if(!p.assisted && (best(level)==0L || p.elapsed<best(level)))edit.putLong("time_$level",max(1L,p.elapsed))
        edit.apply()
        Log.i("Stitch","stage=${level+1} strokes=${p.strokes} ms=${p.elapsed} assisted=${p.assisted}")
        audio.play(Cue.DONE)
        show(Page.RESULT)
    }
    private fun cancel(){
        if(finger<0)return
        before.copyInto(p.cells);p.update()
        finger=-1;refresh()
    }
    override fun save(out:Bundle){
        cancel()
        out.putInt("tool",tool)
        out.putIntArray("hint",hint)
        out.putSerializable("pattern",p)
        out.putInt("level",level)
        out.putString("page",page.name)
    }
    override fun pause(){
        if(page==Page.PLAY){cancel();persist();show(Page.PAUSE)}
    }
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
        cancel()
        when(id){
            in 0..11->{level=id;audio.play(Cue.STITCH)}
            12->start(level)
            13->pause()
            14->show(Page.PLAY)
            15->start(level,true)
            16->show(Page.MENU)
            17->start(level+1)
            18,19->{tool=id-17;audio.play(if(tool==1)Cue.STITCH else Cue.CROSS)}
            20->{if(p.back()){audio.play(Cue.ERASE);persist()};hint=null}
            21->{hint=p.help();audio.play(Cue.HINT);persist()}
            22->{audio.effects=!audio.effects;audio.play(Cue.STITCH)}
            23->audio.music=!audio.music
        }
        refresh()
    }
    private fun paintLine(x:Float,y:Float){
        val col=((x-x0)/step).toInt().coerceIn(0,p.n-1)
        val row=((y-y0)/step).toInt().coerceIn(0,p.n-1)
        val dx=col-anchor%p.n
        val dy=row-anchor/p.n
        if(axis==0 && (dx!=0 || dy!=0))axis=if(abs(dx)>=abs(dy))1 else p.n
        val amount=if(axis==1)dx else dy
        tipCell=anchor+axis*amount
        before.copyInto(p.cells)
        val value=if(before[anchor].toInt()==tool)0 else tool
        for(i in min(0,amount)..max(0,amount))p.cells[anchor+axis*i]=value.toByte()
        p.update()
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(x<x0 || y<y0 || x>=x0+p.n*step || y>=y0+p.n*step)return
                finger=e.getPointerId(0)
                anchor=((y-y0)/step).toInt()*p.n+((x-x0)/step).toInt()
                axis=0
                before=p.cells.clone()
                hint=null
                paintLine(x,y)
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(finger)
                if(i>=0)paintLine(e.getX(i)*360/width,e.getY(i)*640/height)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                paintLine(x,y)
                finger=-1
                p.commit(before)
                if(p.solved()){finish();return}
                audio.play(when(p.cells[anchor].toInt()){0->Cue.ERASE;1->Cue.STITCH;else->Cue.CROSS})
                persist();refresh()
            }
            MotionEvent.ACTION_CANCEL->cancel()
        }
    }
    private fun Canvas.settings(){
        button(22,if(audio.effects)"Sound on" else "Sound off",18,568,158,48,peach,plum)
        button(23,if(audio.music)"Music on" else "Music off",184,568,158,48,peach,plum)
    }
    private fun Canvas.stitch(x:Int,y:Int,w:Int,color:Int){
        panel(x+1,y+1,w-2,w-2,color,4f)
        brush.strokeWidth=max(1f,w*.085f)
        brush.color=0x47ffffff
        drawLine(x+w*.22f,y+w*.22f,x+w*.78f,y+w*.78f,brush)
        drawLine(x+w*.22f,y+w*.78f,x+w*.78f,y+w*.22f,brush)
    }
    private fun Canvas.motif(l:Int,x:Int,y:Int,w:Int){
        val rows=Pattern.DESIGNS[l]
        for(i in rows.indices)for(j in rows.indices)if(rows[i][j]=='1')
            stitch(x+j*w,y+i*w,w,pool[(l+i/3)%4])
    }
    private fun Canvas.menu(){
        label("POCKET NONOGRAM",180,51,30,plum,heavy)
        label("Stitch a picture using the number clues.",180,84,16,pink)
        for(i in 0..11){
            val x=14+i%4*84
            val y=111+i/4*72
            val seen=prefs.getBoolean("seen_$i",false)
            button(i,if(seen)"" else (i+1).toString()+if(ready(i))" •" else "",x,y,80,66,
                if(i==level)plum else peach,if(i==level)ivory else plum,20)
            if(seen){
                panel(x+10,y+3,60,60,ivory)
                val w=55/size(i)
                motif(i,x+40-w*size(i)/2,y+33-w*size(i)/2,w)
            }
        }
        label("Pattern ${level+1}    •    ${size(level)} × ${size(level)}",180,361,22,plum,heavy)
        label(if(best(level)>0)"Best   "+format(best(level)) else
            if(level==0)"Start with a full row of five" else "A new pattern to discover",180,393,16,leaf)
        button(12,if(ready(level))"Continue pattern" else "Start stitching",17,419,326,56,pink,ivory,20)
        label("Each number gives a run of filled squares.",180,513,16,plum)
        label("Separate runs with at least one empty square.",180,536,15,plum)
        settings()
    }
    private fun clueColor(l:Int)=when(p.state[l].toInt()){
        1->leaf
        -1->pink
        else->plum
    }
    private fun Canvas.field(dt:Double){
        timer+=dt*1000
        p.elapsed+=timer.toLong()
        timer-=timer.toLong()
        if(second!=p.elapsed/1000){
            second=p.elapsed/1000
            status="Pattern ${level+1}     •     "+format(p.elapsed)+if(p.assisted)"   Aided" else ""
        }
        pulse=(pulse+dt.toFloat()*4)%6.283f
        label(status,140,41,21,plum,heavy,258)
        button(13,"Pause",274,10,77,48,peach,plum)
        val width=p.n*step
        panel(x0-2,y0-2,width+4,width+4,plum,4f)
        val h=hint
        val activeRow=if(finger>=0)tipCell/p.n else -1
        val activeCol=if(finger>=0)tipCell%p.n else -1
        for(i in 0 until p.n){
            val x=x0+i*step
            val y=y0+i*step
            if(i==activeRow)panel(4,y+2,66,step-4,peach)
            if(i==activeCol)panel(x+2,72,step-4,80,peach)
            if(h!=null && h[0]==i)panel(3,y+1,69,step-2,yellow)
            if(h!=null && h[0]==p.n+i)panel(x+1,73,step-2,80,yellow)
            label(p.clues[i],37,y+step/2+6,18,clueColor(i),heavy,61)
            // Marks live beside the clue and under its column, even when muted.
            val rowState=p.state[i].toInt()
            val columnState=p.state[p.n+i].toInt()
            if(rowState!=0)label(if(rowState>0)"✓" else "!",65,y+step-3,13,clueColor(i),heavy)
            if(columnState!=0)label(if(columnState>0)"✓" else "!",x+step/2,y0+width+15,15,clueColor(p.n+i),heavy)
            val col=cols[i]
            for(k in col.indices)label(col[k],x+step/2,y0-10-(col.size-1-k)*19,17,clueColor(i+p.n),heavy)
            for(j in 0 until p.n){
                val xx=x0+j*step
                val k=i*p.n+j
                val focus=h!=null && h[1]==k
                val fabric=when{
                    focus->yellow
                    i==activeRow || j==activeCol->peach
                    (i+j)%2==0->ivory
                    else->0xffffebd5.toInt()
                }
                panel(xx+1,y+1,step-2,step-2,fabric,1f)
                when(p.cells[k].toInt()){
                    1->{
                        val pad=if(focus)6 else 2
                        stitch(xx+pad,y+pad,step-2*pad,if(p.state[i].toInt()==1 && p.state[p.n+j].toInt()==1)leaf else plum)
                    }
                    2->label("×",xx+step/2,y+step/2+10,34,pink,heavy)
                }
                if(focus)dot(xx+step-7f,y+7f,4+sin(pulse),leaf)
            }
        }
        label(tip,180,464,17,plum,heavy)
        label(detail,180,489,15,leaf)
        button(18,"Fill",16,511,160,50,if(tool==1)plum else peach,if(tool==1)ivory else plum,18)
        button(19,"Cross   ×",184,511,160,50,if(tool==2)pink else peach,if(tool==2)ivory else plum,18)
        button(20,"Undo",16,572,126,49,peach,plum)
        button(21,"Hint   •   No best time",150,572,194,49,peach,plum,15)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        label(if(paused)"Paused" else Pattern.NAMES[p.level],180,63,32,pink,heavy)
        val w=196/p.n
        if(paused){
            label("Your stitches are saved.",180,168,21,leaf)
            label("Tap with the same tool to erase.",180,209,17,plum)
        }else{
            val side=w*p.n
            panel(170-side/2,81,side+20,side+20,peach,14f)
            panel(176-side/2,87,side+8,side+8,ivory,10f)
            motif(level,180-side/2,91,w)
        }
        label("${p.strokes} strokes     •     "+format(p.elapsed),180,330,22,plum,heavy)
        label(if(p.assisted)"Hints used   •   No best time" else if(best(level)>0)
            "Personal best   "+format(best(level)) else "Unassisted",180,361,16,leaf)
        if(paused)button(14,"Resume",20,394,320,56,leaf,ivory,19)
        else if(level<11)button(17,"Next pattern",20,394,320,56,leaf,ivory,19)
        else label("Last pattern   •   See your album",180,433,17,leaf)
        button(15,"Restart",20,466,155,55,peach,plum)
        button(16,"Album",185,466,155,55,plum,ivory)
        settings()
    }
    init{configure();refresh()}
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(ivory)
        for(i in 0..29)panel(2+12*i,630,7,2,pink)
        when(page){
            Page.MENU->menu()
            Page.PLAY->field(dt)
            else->report()
        }
        page==Page.PLAY
    }
}
