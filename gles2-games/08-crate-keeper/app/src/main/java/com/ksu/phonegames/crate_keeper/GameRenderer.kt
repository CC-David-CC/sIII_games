package com.ksu.phonegames.crate_keeper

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
    private fun bytes(i:Int)=context.assets.open("room$i.bin").use{it.readBytes()}
    private var level=(saved?.getInt("level")?:prefs.getInt("recent",0)).coerceIn(0,8)
    @Suppress("DEPRECATION")
    private var d=(saved?.getSerializable("depot") as? Depot)?.apply{data=bytes(this.level)}
        ?:Depot(level,bytes(level))
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val names=arrayOf("First shift","Around the post","Side by side","Opposite corners","Narrow gate",
        "The loading bay","Fork in the aisle","Across the hall","Double dispatch")
    private val lessons=arrayOf("Push one crate up and one down","Walk around a crate to change direction",
        "You can only push one at a time","Use the central aisle","Clear the gate before crossing",
        "Leave space behind the crates","Check the approach to each pad","Plan which load crosses first","Fill the far left pad first")
    private val pars=intArrayOf(5,6,9,15,17,18,23,24,38)
    private val arrow=arrayOf("↑","→","↓","←")
    private val dirs=arrayOf("Up","Right","Down","Left")
    private val ink=0xff182633.toInt()
    private val metal=0xff355168.toInt()
    private val rim=0xff607d8a.toInt()
    private val light=0xfffef5db.toInt()
    private val gold=0xffffb641.toInt()
    private val mint=0xff60e8b7.toInt()
    private val coral=0xffff876e.toInt()
    private val planks=0xffa25030.toInt()
    private var prevA=0
    private var prevB=0
    private var prevK=0
    private var time=0f
    private var hint=-1
    private var outOfHistory=false
    private var tip=""
    private var status=""
    private var finger=-1
    private var x0=0f
    private var y0=0f
    private var ox=0
    private var oy=0
    private var blink=0f
    private fun best(i:Int)=prefs.getInt("room_$i",0)
    private fun align(){
        var w=0;var h=0
        for(i in 0..63)if(d.data[i].toInt()!=35){
            w=max(w,i%8+2);h=max(h,i/8+2)
        }
        ox=180-w*20
        oy=250-h*20
    }
    private fun refresh(text:String=""){
        val moves=if(d.moves==1)"1 move" else "${d.moves} moves"
        status="$moves   •   Par ${d.par}   •   ${d.placed()} / 2 delivered"
        tip=when{
            d.distance()<0 && outOfHistory->"Stuck! Pause and restart this room."
            d.distance()<0->"Stuck! Rescue rolls back the trapping push."
            text.isNotEmpty()->text
            hint>=0->"Hint   •   "+dirs[hint]
            else->lessons[d.level]
        }
        contentDescription=when(page){
            Page.MENU->"Crate Keeper. "+names[level]
            Page.RESULT->"Delivered|"+d.moves
            Page.PAUSE->"Paused|"+status
            Page.PLAY->status+"|"+tip
        }
    }
    private fun show(p:Page){
        finger=-1
        clearButtons()
        page=p
        refresh()
        invalidate()
    }
    private fun start(i:Int){
        level=i
        prefs.edit().putInt("recent",i).apply()
        facing=2
        d=Depot(i,bytes(i))
        time=0f;hint=-1;outOfHistory=false
        align()
        show(Page.PLAY)
    }
    private fun win(){
        if(!d.assisted && (best(level)==0 || d.moves<best(level)))prefs.edit().putInt("room_$level",d.moves).apply()
        Log.i("Keeper","stage=${level+1} moves=${d.moves} par=${d.par} assisted=${d.assisted}")
        audio.play(Cue.WIN)
        show(Page.RESULT)
    }
    private var facing=saved?.getInt("facing",2)?:2
    override fun save(out:Bundle){
        out.putInt("facing",facing)
        out.putString("page",page.name)
        out.putInt("level",level)
        out.putSerializable("depot",d)
    }
    override fun pause(){
        if(page==Page.PLAY){
            time=0f
            if(d.placed()==2)win() else show(Page.PAUSE)
        }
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
    private fun act(key:Int){
        if(d.placed()==2 && key!=4)return
        hint=-1
        prevK=d.keeper;prevA=d.a;prevB=d.b
        val before=d.placed()
        val ok=when(key){
            4->d.undo()
            5->d.redo()
            else->d.walk(key)
        }
        if(!ok){
            time=0f
            audio.play(Cue.BLOCK)
            refresh(when(key){4->"No earlier move";5->"Nothing to redo";else->"Blocked   •   Try another side"})
        }else{
            facing=when(d.keeper-prevK){1->1;-1->3;else->if(d.keeper<prevK)0 else 2}
            time=.115f
            audio.play(when{
                key==4->Cue.UNDO
                d.distance()<0->Cue.BLOCK
                d.placed()>before->Cue.DOCK
                prevA!=d.a || prevB!=d.b->Cue.PUSH
                else->Cue.STEP
            })
            refresh()
        }
        invalidate()
    }
    override fun activate(id:Int){
        when(id){
            in 0..5->act(id)
            6->if(d.distance()<0){
                val moves=d.moves
                time=0f;hint=-1
                outOfHistory=!d.recover()
                val n=moves-d.moves
                refresh(if(n==1)"Trapping push undone" else "Rolled back $n moves")
                audio.play(if(outOfHistory)Cue.BLOCK else Cue.UNDO)
            }else{
                hint=d.hint();refresh();audio.play(if(hint<0)Cue.BLOCK else Cue.DOCK)
            }
            7->pause()
            8->show(Page.PLAY)
            9->start(level)
            10->show(Page.MENU)
            11->start(level+1)
            12->{audio.effects=!audio.effects;audio.play(Cue.STEP)}
            13->audio.music=!audio.music
            in 15..23->{level=id-15;refresh();audio.play(Cue.STEP)}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(y>=70){
                finger=e.getPointerId(0);x0=x;y0=y
            }
            MotionEvent.ACTION_CANCEL->finger=-1
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                finger=-1
                val dx=x-x0;val dy=y-y0
                if(max(abs(dx),abs(dy))>=18)act(if(abs(dx)>abs(dy))if(dx>0)1 else 3 else if(dy>0)2 else 0)
            }
        }
    }
    private fun Canvas.crate(x:Int,y:Int,done:Boolean){
        val edge=if(done)mint else gold
        panel(x+2,y+4,36,36,ink,4f)
        panel(x+3,y+2,34,34,if(done)0xff147965.toInt() else planks,3f)
        panel(x+5,y+4,30,30,edge,2f)
        panel(x+8,y+7,24,24,if(done)0xff168670.toInt() else planks,1f)
        if(done)label("✓",x+20,y+27,23,light)
        else{
            for(i in 0..2)panel(x+9+i*8,y+8,6,22,0xffdb8640.toInt(),1f)
            save()
            rotate(-45f,x+20f,y+19f)
            panel(x+4,y+17,32,5,edge,1f)
            restore()
        }
        for(i in 0..1)for(j in 0..1)dot(x+6.5f+i*27,y+5.5f+j*27,1.3f,ink)
    }
    private fun Canvas.worker(x:Int,y:Int,dir:Int=2){
        val side=when(dir){1->1;3->-1;else->0}
        panel(x+6,y+30,29,9,ink)
        panel(x+9,y+19,22,17,0xff3e9fe1.toInt(),4f)
        panel(x+5,y+19,30,8,ink)
        panel(x+6,y+8,28,16,0xffc26842.toInt(),5f)
        if(dir!=0)panel(x+9+side*5,y+12,22,11,ink)
        for(i in 0..1){
            if(dir==2 || side==2*i-1)panel(x+14+10*i+side*4,y+14,3,6,mint)
            dot(x+7f+i*26,y+27f,4f,gold)
        }
        panel(x+7,y,26,13,gold,7f)
        panel(x+17,y,6,11,light)
        panel(x+3+side*3,y+9,34,4,0xffff9239.toInt())
        if(dir==0){
            panel(x+12,y+22,16,13,ink,3f)
            panel(x+14,y+24,12,6,gold)
        }else panel(x+14+side*4,y+28,12,4,light)
    }
    private fun Canvas.settings(){
        button(12,if(audio.effects)"Sound on" else "Sound off",18,565,158,49,metal,light)
        button(13,if(audio.music)"Music on" else "Music off",184,565,158,49,metal,light)
    }
    private fun Canvas.menu(){
        label("CRATE KEEPER",180,53,34,gold,slant)
        crate(103,75,false)
        worker(160,75)
        crate(217,75,true)
        label("Push both crates onto the striped pads.",180,150,16,light)
        for(i in 0..8){
            val score=best(i)
            val text=if(score>0)"${i+1}  ✓ $score" else "${i+1}   •   ${pars[i]}"
            button(15+i,text,17+i%3*110,178+i/3*60,105,52,if(level==i)gold else metal,
                if(level==i)ink else if(score>0)mint else light,18)
        }
        label("Room   •   Par           ✓   Your best",180,378,15,mint)
        label(names[level],180,417,23,light,heavy)
        label(lessons[level],180,446,16,light)
        button(9,"Enter room ${level+1}",17,464,326,55,gold,ink,20)
        val legacy=prefs.getInt("best",0)
        if(legacy>0)label("Previous edition   •   Best $legacy moves",180,545,14,light)
        settings()
    }
    private fun Canvas.field(){
        label(names[level],141,34,21,light,heavy,260)
        button(7,"Pause",276,10,76,50,metal,light)
        label(status,142,65,15,gold,body,260)
        val data=d.data
        // Delivery lamps above the warehouse roof reflect live occupancy.
        val delivered=d.placed()
        panel(ox,oy-14,360-ox*2,12,metal,3f)
        for(i in 0..1){
            val color=if(delivered>i)mint else if(d.distance()<0)coral else ink
            panel(157+26*i,oy-12,20,8,color,3f)
        }
        for(i in 0..4){
            panel(ox+6+i*7,oy-11,4,6,gold,1f)
            panel(350-ox-i*7,oy-11,4,6,gold,1f)
        }
        for(i in 0..63){
            val x=ox+i%8*40;val y=oy+i/8*40
            if(data[i].toInt()==35){
                if(x>=360-ox || y>=500-oy)continue
                panel(x,y,39,39,metal,3f)
                panel(x,y,39,32,rim,3f)
                panel(x+2,y+2,35,3,0xff8ca4af.toInt())
                panel(x+1,y+17,37,2,metal,0f)
                if(i%3==1){
                    dot(x+32f,y+8f,2f,metal)
                    dot(x+6f,y+25f,2f,metal)
                }
                panel(x+9,y,2,18,metal,0f)
                panel(x+27,y+18,2,14,metal,0f)
            }else{
                panel(x,y,39,39,if(i%2==i/8%2)0xffb99675.toInt() else 0xffcaa989.toInt(),2f)
                if(d.target(i)){
                    panel(x+3,y+3,34,34,ink,5f)
                    for(j in 0..3){
                        panel(x+5+j*8,y+5,5,5,gold,0f)
                        panel(x+5+j*8,y+30,5,5,gold,0f)
                    }
                    dot(x+20f,y+20f,6+sin(blink),mint)
                }
            }
        }
        val f=max(0f,time/.115f)
        fun x(pos:Int,old:Int)=ox+40*(pos%8)+(40*f*(old%8-pos%8)).roundToInt()
        fun y(pos:Int,old:Int)=oy+40*(pos/8)+(40*f*(old/8-pos/8)).roundToInt()
        crate(x(d.a,prevA),y(d.a,prevA),d.target(d.a))
        crate(x(d.b,prevB),y(d.b,prevB),d.target(d.b))
        worker(x(d.keeper,prevK),y(d.keeper,prevK),facing)
        label(tip,180,439,16,if(d.distance()<0)coral else mint)
        label("Swipe or tap arrows   •   Hints disable records",180,466,14,light)
        for(i in 0..3)button(i,arrow[i],14+84*i,483,79,58,if(i==hint)gold else metal,if(i==hint)ink else light,32)
        button(4,"Undo",14,557,108,58,if(d.distance()<0)coral else gold,ink,18)
        button(5,"Redo",126,557,108,58,metal,light,18)
        if(d.distance()<0)button(6,"Rescue",238,557,108,58,coral,ink,18)
        else button(6,"Hint",238,557,108,58,metal,light,18)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        label(names[level],180,80,23,mint,heavy)
        worker(160,111)
        label(if(paused)"Paused" else "Delivered!",180,213,36,gold,heavy)
        label(status,180,262,18,light)
        label(when{
            d.assisted->"Hints used   •   No record saved"
            best(level)>0->"Personal best   ${best(level)} moves"
            else->"Best route   ${d.par} moves"
        },180,295,16,mint)
        when{
            paused->button(8,"Resume",28,332,304,54,gold,ink,19)
            level<8->button(11,"Next   •   "+names[level+1],28,332,304,54,gold,ink,19)
            else->label("Last dispatch   •   Check your room records",180,367,16,light)
        }
        button(9,"Restart room",28,401,304,54,metal,light)
        button(10,"Choose room",28,470,304,54,metal,light)
        settings()
    }
    init{align();refresh()}
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(ink)
        if(page==Page.PLAY){
            blink=(blink+dt.toFloat()*4)%6.283f
            time=max(0f,time-dt.toFloat())
            if(time==0f && d.placed()==2)win()
        }
        when(page){
            Page.MENU->menu()
            Page.PLAY->field()
            else->report()
        }
        page==Page.PLAY
    }
}
