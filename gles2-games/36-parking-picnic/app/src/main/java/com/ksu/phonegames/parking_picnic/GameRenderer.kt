package com.ksu.phonegames.parking_picnic

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

@Suppress("DEPRECATION")
internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>, saved:Bundle?):ArcadeView(context,audio){
    private val art=PicnicArt()
    private enum class Page{MENU,PLAY,DRIVE,PAUSE,END}
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var game=saved?.getSerializable("game") as? Picnic ?: Picnic(0)
    private val lot get()=game.lot()
    private val ink=0xff253f50.toInt()
    private val red=0xffb42e32.toInt()
    private val gold=0xffffcf50.toInt()
    private val cream=0xfffff5d6.toInt()
    private val leaf=0xff548d41.toInt()
    private val names=arrayOf("Berry van","Apple row","Sunny slope","Lemon lane",
        "Ginger grove","Jam jars","Mint meadow","Fig farm","Cake corner","Orchard",
        "Melon market","Lunch rush","Spice hill","Pear parade","Plum plaza","Grand picnic")
    private val stars=arrayOf("","★","★★","★★★")
    private val score=IntArray(16){prefs.getInt("stars$it",0)}
    private val best=IntArray(16){prefs.getInt("moves$it",0)}
    private var selected=-1
    private var moving=-1
    private var finger=-1
    private var down=-1
    private var sx=0f
    private var sy=0f
    private var drift=0f
    private var low=0
    private var high=0
    private var anim=-1
    private var animOffset=0f
    private var slide=0.0
    private var drive=saved?.getDouble("drive") ?: 0.0
    private var time=0.0
    private var bad=0.0
    private var dirty=true
    private var hint=saved?.getInt("hint") ?: -1
    private val solver by lazy{Picnic.Solver()}
    private var loading=false
    private var tip=""
    private var moves=""
    private val levelNumbers=Array(16){(it+1).toString()}
    private var play=""
    override val measuring get()=page==Page.PLAY || page==Page.DRIVE
    init{if(measuring)page=Page.PAUSE}
    override fun save(out:Bundle){
        out.putSerializable("game",game)
        out.putString("page",page.name)
        out.putDouble("drive",drive)
        out.putInt("hint",hint)
    }
    private fun cancel(){
        finger=-1;moving=-1;down=-1;drift=0f
    }
    private fun show(p:Page){
        cancel();clearButtons()
        page=p;selected=-1;dirty=true
        invalidate()
    }
    private fun begin(i:Int){
        game=Picnic(i)
        anim=-1;slide=0.0;drive=0.0;bad=0.0
        hint=if(i==0)4 else -1
        show(Page.PLAY)
    }
    override fun pause(){if(measuring)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PAUSE->show(if(Picnic.solved(game.board))Page.DRIVE else Page.PLAY)
            Page.END->show(Page.MENU)
            else->pause()
        }
        return true
    }
    private fun suggest(){
        if(loading)return
        if(hint>=0){
            selected=-1;bad=0.0;dirty=true
            audio.play(Cue.TIP)
            return
        }
        val p=game
        val z=p.board
        loading=true;dirty=true
        Thread({
            val answer=solver.hint(p.lot(),z)
            post{
                loading=false;dirty=true
                if(page==Page.PLAY && game===p && z==p.board && answer>=0){
                    hint=answer;selected=-1;game.hints++;bad=0.0;audio.play(Cue.TIP)
                }
                invalidate()
            }
        },"PicnicHint").start()
    }
    override fun activate(id:Int){
        when(id){
            in 10..25->begin(id-10)
            1->begin(score.indexOfFirst{it==0}.coerceAtLeast(0))
            2->pause()
            3->back()
            4->begin(game.index)
            5->show(Page.MENU)
            6->if(game.undo()){
                selected=-1;anim=-1;slide=0.0;bad=0.0
                hint=if(game.index==0)4 else -1
                dirty=true;audio.play(Cue.UNDO)
            }
            7->suggest()
            8->if(game.index==15)show(Page.MENU)else begin(game.index+1)
            26->{audio.effects=!audio.effects;audio.play(Cue.BEEP)}
            27->audio.music=!audio.music
        }
    }
    private fun moveCount(n:Int)=if(n==1)"1 move" else "$n moves"
    private fun starCount(n:Int)=if(n==1)"1 star" else "$n stars"
    private fun award()=if(game.hints>0)1 else if(game.moves()==lot.par)3 else 2
    private fun finish(){
        val i=game.index
        score[i]=max(score[i],award())
        if(best[i]==0 || game.moves()<best[i])best[i]=game.moves()
        prefs.edit().putInt("stars$i",score[i]).putInt("moves$i",best[i]).apply()
        Log.i("Picnic","stage=${i+1} moves=${game.moves()} par=${lot.par} hints=${game.hints} stars=${award()}")
        audio.play(Cue.CHEER)
        show(Page.END)
    }
    private fun choose(i:Int){
        selected=i
        val used=lot.occupied(game.board)
        low=lot.limit(game.board,i,-1,used)
        high=lot.limit(game.board,i,1,used)
        dirty=true
    }
    private fun reject(){
        bad=.85;dirty=true
        audio.play(Cue.STOP)
    }
    private fun commit(i:Int,pos:Int,offset:Float){
        val old=Picnic.position(game.board,i)
        if(!game.move(i,pos)){reject();return}
        selected=-1;hint=-1;bad=0.0
        anim=i;animOffset=offset+(old-pos)*52;slide=.125
        dirty=true
        if(Picnic.solved(game.board)){
            show(Page.DRIVE)
            audio.play(Cue.BEEP)
        }else audio.play(Cue.ROLL)
    }
    private fun cell(x:Float,y:Float)=if(x>=12 && x<324 && y>=137 && y<449)
        (x-12).toInt()/52+6*((y-137).toInt()/52) else -1

    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    private fun delta(x:Float,y:Float)=if(lot.step[moving]==1)x-sx else y-sy
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                down=cell(x,y);finger=e.getPointerId(0)
                sx=x;sy=y
                moving=lot.at(game.board,down)
                if(moving>=0){
                    anim=-1;slide=0.0;bad=0.0
                    choose(moving)
                }
            }
            MotionEvent.ACTION_CANCEL->cancel()
            MotionEvent.ACTION_MOVE->if(moving>=0 && e.getPointerId(0)==finger){
                val p=Picnic.position(game.board,moving)
                drift=delta(x,y).coerceIn((low-p)*52f,(high-p)*52f)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                val k=cell(x,y)
                if(moving>=0){
                    val p=Picnic.position(game.board,moving)
                    val d=delta(x,y)
                    val target=(p+(d/52).roundToInt()).coerceIn(low,high)
                    if(target!=p)commit(moving,target,drift)
                    else if(abs(d)>24 || low==high)reject()
                }else if(selected>=0 && k>=0 && down==k){
                    val p=Picnic.position(game.board,selected)
                    val slot=lot.axis(k,selected)
                    val dest=if(slot<p)slot else slot-lot.size[selected]+1
                    if(lot.base[selected]+slot*lot.step[selected]==k)commit(selected,dest,0f)
                    else{selected=-1;dirty=true}
                }
                cancel()
            }
        }
    }
    private fun refresh(){
        dirty=false
        moves="${game.moves()} / ${lot.par}"
        play="▶   Play   ${score.indexOfFirst{it==0}.coerceAtLeast(0)+1}"
        tip=when{
            page==Page.DRIVE->"Off to the picnic!"
            bad>0->"Blocked! Move a neighbour first"
            loading->"Looking for a move…"
            selected>=0&&low==high->"Blocked! Free an end of this car"
            selected>=0->"Drag or tap a green dot"
            hint>=0->"Slide the glowing car to the arrow"
            lot.clamp(game.board,0,4)==4->"Lane clear! Slide the van to the flag"
            else->"Get the tomato van to the exit"
        }
        contentDescription=when(page){
            Page.MENU->"Parking Picnic"
            Page.PAUSE->"Paused"
            Page.END->"Picnic ${game.index+1}  ${starCount(award())}  ${moveCount(game.moves())}"
            Page.DRIVE->"Driving"
            else->"Lot ${game.index+1}  ${moveCount(game.moves())}  $tip"
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page!=Page.PAUSE && page!=Page.END)time+=dt
        if(measuring){
            if(slide>0)slide=max(0.0,slide-dt)
            if(bad>0){bad-=dt;if(bad<=0)dirty=true}
            if(page==Page.DRIVE && slide==0.0){
                drive+=dt
                if(drive>=1.15)finish()
            }
        }
        if(dirty)refresh()
        if(page==Page.MENU)menu()else{
            lotScene()
            if(measuring)controls() else overlay()
        }
        page!=Page.PAUSE && page!=Page.END
    }
    private fun Canvas.sounds(y:Int){
        button(26,if(audio.effects)"Sound on" else "Sound off",17,y,158,48,ink,cream)
        button(27,if(audio.music)"Music on" else "Music off",185,y,158,48,ink,cream)
    }
    private fun Canvas.menu(){
        art.picnic(this,time)
        label("Parking Picnic",180,61,40,ink,heavy)
        label("Slide the cars to free the tomato van",180,90,16,ink)
        button(1,play,24,232,312,64,red,cream,24,23f)
        for(i in score.indices){
            val x=17+83*(i%4)
            val y=309+62*(i/4)
            button(10+i,"",x,y,77,56,if(score[i]==0)cream else gold,ink)
            label(levelNumbers[i],x+38,y+26,20,ink,heavy)
            label(if(score[i]==0)"•" else stars[score[i]],x+38,y+46,16,red)
        }
        sounds(570)
    }
    private fun Canvas.drawCar(i:Int){
        val k=lot.cell(game.board,i)
        val offset=when{
            anim==i && slide>0->animOffset*(slide/.125).toFloat()
            moving==i->drift
            i==0->(drive*drive*173).toFloat()
            else->0f
        }
        val vertical=lot.step[i]!=1
        art.car(this,i,12f+52*(k%6)+(if(vertical)0f else offset),
            137f+52*(k/6)+(if(vertical)offset else 0f),lot.size[i],vertical,
            i==selected || selected<0 && i==hint shr 3)
    }
    private fun Canvas.lotScene(){
        art.field(this,lot.base[0]/6,time)
        panel(11,10,338,66,cream,22f)
        label(names[game.index],104,51,20,ink,heavy,172)
        label(moves,232,51,17,red,heavy,79)
        for(k in 0..35)if((lot.bushes and (1L shl k))!=0L)art.bush(this,38+k%6*52,163+k/6*52)
        if(page==Page.PLAY && slide<=0){
            // Track the lane only as far as the van can really drive. A moving
            // chevron in each empty space stops short of the blocking vehicle.
            val n=lot.clamp(game.board,0,4)
            val start=Picnic.position(game.board,0)+2
            val y=163f+52*(lot.base[0]/6)
            for(k in start..n+1){
                val x=38f+52*k+3f*sin(time*4-k).toFloat()
                brush.strokeWidth=4f
                brush.color=if(n==4)leaf else 0xffb78550.toInt()
                drawLine(x-5,y-7,x+3,y,brush)
                drawLine(x-5,y+7,x+3,y,brush)
            }
        }
        for(i in 1 until lot.count)drawCar(i)
        drawCar(0)
        if(selected>=0 && abs(drift)<5){
            val p=Picnic.position(game.board,selected)
            for(q in low..high)if(q!=p){
                val k=lot.base[selected]+lot.step[selected]*(if(q<p)q else q+lot.size[selected]-1)
                dot(38f+k%6*52,163f+k/6*52,12f+sin(time*4).toFloat(),cream)
                dot(38f+k%6*52,163f+k/6*52,9f,leaf)
                dot(38f+k%6*52,163f+k/6*52,5f,cream)
            }
        }else if(hint>=0 && selected<0){
            val i=hint shr 3
            val q=hint and 7
            val back=q<Picnic.position(game.board,i)
            val k=lot.base[i]+lot.step[i]*(if(back)q else q+lot.size[i]-1)
            val angle=(if(lot.step[i]==1)0f else 90f)+(if(back)180f else 0f)
            art.arrow(this,38f+k%6*52,163f+k/6*52,angle,red)
        }
    }
    private fun Canvas.controls(){
        button(2,"Ⅱ",280,17,58,52,ink,cream,21)
        panel(14,462,332,58,cream)
        label(tip,180,497,17,if(bad>0)red else ink,heavy,314)
        if(page==Page.PLAY){
            button(6,"↶  Undo",17,534,157,70,ink,cream,19)
            button(7,"★  Hint",185,534,157,70,gold,ink,19)
        }
    }
    private fun Canvas.overlay(){
        panel(0,0,360,640,0x880d2433.toInt(),0f)
        val pause=page==Page.PAUSE
        panel(13,90,334,459,cream,27f)
        label(if(pause)"Snack break" else "Picnic time!",180,151,31,ink,heavy)
        if(pause)label("Cars slide forward or backward.",180,213,18,ink)
        else label(stars[award()],180,215,41,red,heavy)
        label(if(pause)"Tap a car to see its free spaces." else "Best ${moveCount(best[game.index])}   •   Goal ${lot.par}",180,256,17,ink)
        button(if(pause)3 else 8,if(pause)"▶   Resume" else if(game.index==15)"All lots" else "Next picnic   ▶",25,285,310,68,red,cream,21)
        if(!pause && game.index==15){
            button(4,"Restart",25,370,310,60,ink,cream)
        }else{
            button(4,"Restart",25,370,148,60,ink,cream)
            button(5,"All lots",186,370,148,60,ink,cream)
        }
        sounds(468)
    }
}
