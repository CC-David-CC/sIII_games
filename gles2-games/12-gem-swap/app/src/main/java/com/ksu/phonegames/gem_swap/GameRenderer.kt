package com.ksu.phonegames.gem_swap

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MENU, PLAY, PAUSED, RESULT }
    private val gems=Jewels()
    private val dark=0xff111327.toInt()
    private val bed=0xff232348.toInt()
    private val violet=0xff4d4075.toInt()
    private val mint=0xff7fe9d1.toInt()
    private val white=0xfffff6eb.toInt()
    private val gold=0xffffd269.toInt()
    private val rose=0xffff93aa.toInt()
    private val sky=LinearGradient(0f,0f,0f,640f,0xff342658.toInt(),dark,Shader.TileMode.CLAMP)
    private var level=(saved?.getInt("level")?:prefs.getInt("last",0)).coerceIn(0,Mine.NAMES.lastIndex)
    @Suppress("DEPRECATION")
    private var m=saved?.getSerializable("board") as? Mine ?: Mine(level,false)
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSED"->Page.PAUSED
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private var finger=-1
    private var down=-1
    private var x0=0f
    private var y0=0f
    private var selected=(saved?.getInt("selected",-1)?:-1).let{if(it in 0..35)it else -1}
    private var hint=-1
    private var info=""
    private var progress=""
    private var title=""
    private var budget=""
    private var pulse=0f
    private var invalid=saved?.getBoolean("invalid")?:false
    private fun best(i:Int)=prefs.getInt("moves_$i",0)
    private fun preview(i:Int)=when(i){
        0->"Clear 20 gems"
        1,2,6->"Clear ${Mine.SOCKETS[i].size} gold sockets"
        3->"Collect 18 green emeralds"
        4->"Collect 16 emeralds and 16 sapphires"
        5->"Collect 12 rubies and clear 6 sockets"
        else->"Collect 14 stars and clear 14 sockets"
    }
    private fun refresh(feedback:String?=null){
        val i=m.level
        val count=when(i){
            0->m.removed
            1,2,6->0
            else->m.collected[Mine.COLOR[i]]
        }
        val stone=Mine.LABEL[i]+" $count / "+Mine.GOAL[i]
        val sockets="Gold ${m.total-m.remaining()} / ${m.total}"
        progress=when(i){
            1,2,6->sockets
            4->"Green ${m.collected[1]} / 16     •     Blue $count / 16"
            5,7->"$stone     •     $sockets"
            else->stone
        }
        budget=if(m.practice)"Practice   •   ${m.moves} swaps" else "${m.left()} swaps left"
        title="${i+1}   "+Mine.NAMES[i]
        info=feedback?:when{
            m.stage==Mine.RETURN || invalid->"No match   •   Swap refunded"
            m.stage==Mine.DEAL->"Fresh stones   •   Goals kept"
            m.stage==Mine.SHIFT->"Swapping"
            m.stage==Mine.SPARK || m.stage==Mine.DROP->
                (if(m.blast)"Cross blast!" else "Matched!")+if(m.chain>1)"    ×${m.chain} cascade" else ""
            selected>=0->"Tap a neighbor to swap"
            hint>=0->"Swap the two outlined gems"
            m.level==0 && m.moves==0->"Swap the pair to start a cascade"
            m.chain>1->"${m.chain} matches in one swap!"
            m.level==4->"Collect green rectangles and blue diamonds"
            m.remaining()>0->"Match gems inside gold sockets"
            else->"Make a row or column of three"
        }
        contentDescription=when(page){
            Page.MENU->"Gem Swap "+Mine.NAMES[level]
            Page.PAUSED->"Paused"
            Page.RESULT->if(m.stage==Mine.WON)"Mine clear ${level+1}" else "Out of swaps ${level+1}"
            Page.PLAY->(if(m.stage==Mine.READY)"Ready" else "Settling")+"|$budget|$progress|$info"
        }
    }
    private fun show(p:Page){
        page=p;finger=-1;down=-1
        clearButtons();refresh();invalidate()
    }
    private fun guide()=if(m.level==0 && m.moves==0)13*36+14 else m.recommend()
    private fun start(i:Int,practice:Boolean){
        level=i
        if(!practice)prefs.edit().putInt("last",i).apply()
        m=Mine(i,practice)
        selected=-1;invalid=false
        hint=if(practice || i==0)guide() else -1
        show(Page.PLAY)
    }
    private fun finish(){
        if(m.stage==Mine.WON && !m.practice && !m.help && (best(level)==0 || best(level)>m.moves))
            prefs.edit().putInt("moves_$level",m.moves).apply()
        audio.play(if(m.stage==Mine.WON)Cue.WIN else Cue.MISS)
        Log.i("Gems","stage=${level+1} practice=${m.practice} won=${m.stage==Mine.WON} moves=${m.moves} gems=${m.removed} goldLeft=${m.remaining()} longest=${m.longest} hint=${m.help}")
        show(Page.RESULT)
    }
    override fun save(out:Bundle){
        out.putSerializable("board",m)
        out.putInt("level",level)
        out.putString("page",page.name)
        out.putInt("hint",hint)
        out.putInt("selected",selected)
        out.putBoolean("invalid",invalid)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSED)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSED->show(Page.PLAY)
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            in 0..7->{level=id;audio.play(Cue.PICK);refresh()}
            8,9->start(level,id==9)
            10->pause()
            11->show(Page.PLAY)
            12->start(level,m.practice)
            13->show(Page.MENU)
            14->start(level+1,false)
            15->{audio.effects=!audio.effects;audio.play(Cue.PICK)}
            16->audio.music=!audio.music
            17->if(m.stage==Mine.READY){
                finger=-1;invalid=false;selected=-1
                hint=guide();m.help=true
                audio.play(Cue.PICK);refresh()
            }
        }
    }
    private fun tick(dt:Double){
        val previous=m.stage
        m.tick(dt)
        if(m.stage==previous)return
        when(m.stage){
            Mine.SPARK->audio.play(if(m.blast || m.chain>1)Cue.CHAIN else Cue.SHINE)
            Mine.RETURN->{invalid=true;audio.play(Cue.BACK)}
            Mine.READY->if(m.practice || m.moves==0 && m.level==0)hint=guide()
            Mine.WON,Mine.LOST->{finish();return}
        }
        refresh()
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || m.stage!=Mine.READY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                down=Mine.cell(x,y)
                if(down<0)return
                x0=x;y0=y;finger=e.getPointerId(0)
            }
            MotionEvent.ACTION_CANCEL->{finger=-1;down=-1}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                finger=-1
                val end=Mine.cell(x,y)
                val first=down;down=-1
                if(end<0)return
                val dx=x-x0;val dy=y-y0
                invalid=false
                if(max(abs(dx),abs(dy))>=18f){
                    val dir=if(abs(dx)>=abs(dy))if(dx>0)1 else -1 else if(dy>0)6 else -6
                    if(min(abs(dx),abs(dy))>.82f*max(abs(dx),abs(dy)) || !m.request(first,first+dir)){
                        refresh("Swipe up, down, left or right.")
                        audio.play(Cue.BACK)
                        return
                    }
                }else if(!m.request(selected,first)){
                    selected=if(selected==first)-1 else first
                    audio.play(Cue.PICK);refresh();return
                }
                selected=-1;hint=-1
                audio.play(Cue.SLIDE);refresh()
            }
        }
    }

    private fun Canvas.settings(){
        button(15,if(audio.effects)"Sound on" else "Sound off",17,566,158,50,violet,white)
        button(16,if(audio.music)"Music on" else "Music off",185,566,158,50,violet,white)
    }
    private fun Canvas.crown(){
        for(i in 0..4)gems.draw(this,i,54+i*63f,105+abs(2-i)*7f,if(i==2)1.46f else 1.13f)
    }
    private fun Canvas.menu(){
        label("GEM SWAP",180,51,38,white,heavy)
        crown()
        label("Line up three. Four or more blast a cross.",180,176,16,mint)
        for(i in 0..7){
            val mark=if(best(i)>0)" ✓" else ""
            button(i,"${i+1}$mark",17+i%4*83,202+i/4*59,77,51,
                if(level==i)gold else violet,if(level==i)dark else if(best(i)>0)mint else white,18)
        }
        label(Mine.NAMES[level],180,350,24,gold,heavy)
        label(preview(level),180,380,17,white)
        val best=best(level)
        label("${Mine.BUDGET[level]} swaps"+if(best>0)"     •     Best $best" else "",180,407,15,mint)
        button(8,"Play mine ${level+1}",17,428,326,57,mint,dark,19)
        button(9,"Practice   •   Hints and unlimited swaps",17,498,326,49,violet,white,15)
        settings()
    }
    private fun Canvas.goalBar(x:Int,width:Int,value:Int,goal:Int,hue:Int){
        if(goal<=0)return
        panel(x,130,width,7,bed,3f)
        val filled=width*min(value,goal)/goal
        if(filled>0)panel(x,130,filled,7,hue,3f)
        if(value>=goal){
            dot(x+width-3f,133f,9f,mint)
            label("✓",x+width-3,138,14,dark,heavy)
        }
    }
    private fun Canvas.goals(){
        val l=m.level
        when(l){
            0->goalBar(28,304,m.removed,Mine.GOAL[l],mint)
            1,2,6->goalBar(28,304,m.total-m.remaining(),m.total,gold)
            3->goalBar(28,304,m.collected[1],Mine.GOAL[l],mint)
            4->{
                goalBar(28,142,m.collected[1],Mine.GOAL[l],mint)
                goalBar(190,142,m.collected[2],Mine.GOAL[l],0xff64b7ff.toInt())
            }
            5,7->{
                goalBar(28,142,m.collected[Mine.COLOR[l]],Mine.GOAL[l],if(l==5)rose else gold)
                goalBar(190,142,m.total-m.remaining(),m.total,gold)
            }
        }
    }
    private fun Canvas.field(){
        label(title,136,36,21,white,heavy,253)
        button(10,"Pause",274,9,76,47,violet,white)
        label(progress,180,83,20,gold,heavy)
        label(budget,180,115,19,if(!m.practice && m.left()<=2)rose else mint,heavy)
        goals()
        panel(12,149,336,336,dark,15f)
        for(i in 0..35){
            val x=18+54*(i%6);val y=155+54*(i/6)
            val mark=(m.sockets and (1L shl i))!=0L
            val outlined=i==down || i==selected || hint>=0 && (i==hint/36 || i==hint%36)
            panel(x+1,y+1,52,52,if(mark)gold else if((i/6+i%6)%2==0)bed else 0xff2c2952.toInt(),9f)
            if(selected>=0 && down<0 && Mine.neighbors(selected,i)){
                // Small corner brackets mark legal directions, not guaranteed matches.
                panel(x+3,y+3,13,3,white,1f)
                panel(x+3,y+3,3,13,white,1f)
            }
            if(mark){
                panel(x+4,y+4,46,46,0xff61402c.toInt(),7f)
                val glint=2.3f+sin(pulse+i)
                dot(x+5f,y+5f,glint,white)
                dot(x+49f,y+49f,glint,gold)
            }
            if(outlined){
                val w=if(i==down || i==selected)5 else 4
                panel(x+2,y+2,50,50,if(i==selected || i==down)white else mint,8f)
                panel(x+2+w,y+2+w,50-2*w,50-2*w,if(mark)0xff825334.toInt() else fern,5f)
            }
        }
        val v=(m.elapsed/m.duration()).toFloat()
        val ease=v*v*(3-2*v)
        save()
        clipRect(18,155,342,479)
        for(i in 0..35){
            var x=45+54f*(i%6)
            var y=182+54f*(i/6)
            var scale=1f
            when(m.stage){
                Mine.SHIFT,Mine.RETURN->if(i==m.a || i==m.b){
                    val other=if(i==m.a)m.b else m.a
                    x+=54f*(other%6-i%6)*ease
                    y+=54f*(other/6-i/6)*ease
                    scale=1f-.20f*sin(PI.toFloat()*v)
                }
                Mine.DROP->y+=(m.fromRow[i]-i/6)*54f*(1f-v*v)
                Mine.SPARK->if((m.hit and (1L shl i))!=0L){
                    scale=1f-ease
                    for(j in 0..3){
                        val d=v*22f
                        dot(if(j%2==0)x+d else x-d,if(j<2)y+d else y-d,3.5f*(1-v),gold)
                    }
                }
                Mine.DEAL->scale=ease
                Mine.READY->if(hint>=0 && (i==hint/36 || i==hint%36))scale=.91f+.05f*sin(pulse)
            }
            if(scale>0f)gems.draw(this,m.cells[i],x,y,scale)
        }
        restore()
        if(m.stage==Mine.READY && hint>=0 && down<0 && selected<0){
            // The outline identifies both stones, the double arrow shows the axis.
            val a=hint/36
            val b=hint%36
            val x=45+27*(a%6+b%6)
            val y=182+27*(a/6+b/6)
            dot(x.toFloat(),y.toFloat(),12f,dark)
            label(if(a/6==b/6)"↔" else "↕",x,y+6,18,mint,heavy)
        }
        label(info,180,518,17,if(invalid)rose else mint,heavy)
        label(when{
            invalid->"No swap spent. Line up three to score."
            m.stage==Mine.READY && selected>=0->"Tap the same gem to put it back."
            m.stage==Mine.READY && !m.practice && m.left()==1->"Last move! Check your goal before swapping."
            else->"Swipe one space or tap two neighbors."
        },180,545,15,white)
        if(m.stage==Mine.READY && !m.practice)
            button(17,"Hint   •   No record",68,565,224,50,violet,white)
        else label(if(m.practice)"Practice   •   Follow the mint outlines" else "Wait for the gems to settle",180,598,16,gold)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSED
        val won=m.stage==Mine.WON
        label(title,180,44,22,white,heavy)
        crown()
        label(when{paused->"Paused";won->"Mine clear";else->"Out of swaps"},180,206,33,if(won)mint else gold,heavy)
        label(progress,180,248,18,white,heavy)
        label("${m.moves} swaps   •   ${m.removed} gems   •   Best chain ${m.longest}",180,279,16,mint)
        label(when{
            m.practice || m.help->"Guided play   •   No record"
            !paused && !won->"Try a four-gem cross to clear more."
            best(level)>0->"Personal best   ${best(level)} swaps"
            else->preview(level)
        },180,308,16,gold)
        when{
            paused->button(11,"Resume",27,341,306,52,mint,dark)
            m.practice->button(8,"Play for a record",27,341,306,52,mint,dark)
            !won->button(9,"Try practice",27,341,306,52,mint,dark)
            level<7->button(14,"Next   •   "+Mine.NAMES[level+1],27,341,306,52,mint,dark)
            else->label("Final mine cleared",180,376,21,mint,heavy)
        }
        button(12,"Restart mine",27,411,306,52,gold,dark)
        button(13,"Choose mine",27,481,306,52,violet,white)
        settings()
    }
    private val fern=0xff246660.toInt()
    init{hint=saved?.getInt("hint")?:-1;refresh()}
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==Page.PLAY){
            pulse=(pulse+dt.toFloat()*5)%6.283f
            tick(dt)
        }
        brush.shader=sky
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 0..45)dot((i*113%360).toFloat(),(i*i*19%640).toFloat(),.8f+i%3*.35f,0x50faeaff)
        when(page){
            Page.MENU->menu()
            Page.PLAY->field()
            else->report()
        }
        page==Page.PLAY
    }
}
