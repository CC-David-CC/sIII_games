package com.ksu.phonegames.golf_solitaire

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import java.util.Random
import kotlin.math.*

internal class GameRenderer(context:Context, private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSE,RESULT}
    private val rng=Random()
    private var hole=(saved?.getInt("hole")?:prefs.getInt("recent",0)).coerceIn(0,5)
    @Suppress("DEPRECATION")
    private var h=saved?.getSerializable("hand") as? Hand ?: Hand(hole,rng)
    private var page=when(saved?.getString("page")){
        "PAUSE","PLAY"->if(h.state()==Hand.PLAY)Page.PAUSE else Page.RESULT
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val title=arrayOf("Cascades","Short stacks","Bridges","Pine hollow","Crossroads","Cliff edge","Shuffle","Lesson")
    private val tips=arrayOf("Build runs up or down","Clear the short stacks first","Draw to start a new run",
        "Clear seven full columns","Watch which card each move frees","Plan around the kings and aces")
    private val ink=0xff0a2f35.toInt()
    private val felt=0xff0f5148.toInt()
    private val teal=0xff227466.toInt()
    private val green=0xff94edbd.toInt()
    private val ivory=0xfffff5da.toInt()
    private val cream=0xfffff9ec.toInt()
    private val ruby=0xffb83149.toInt()
    private val gold=0xffffcc66.toInt()
    private val coral=0xffffa590.toInt()
    private val sky=LinearGradient(0f,0f,0f,180f,0xff68d4cb.toInt(),ivory,Shader.TileMode.CLAMP)
    private val hill=Path()
    private val suits=Array(4){Path()}
    private val ranks=arrayOf("A","2","3","4","5","6","7","8","9","10","J","Q","K")
    private var status=""
    private var stats=""
    private var topLabel=""
    private var stock=""
    private var playOn=""
    private var option=""
    private var call=""
    private var flash=0f
    private var guide=saved?.getInt("suggestion",-1)?:-1
    private var move=0f
    private var sourceX=0
    private var sourceY=0
    private var tick=0f
    private val lesson get()=h.hole==Hand.LESSON
    private val random get()=h.hole==Hand.RANDOM
    private fun best(i:Int)=prefs.getInt("draws_$i",-1)
    private fun rank(card:Int)=ranks[card%13]
    private fun refresh(){
        val top=rank(h.top())
        val r=h.top()%13
        playOn="Play on $top"
        option=when(r){
            0->"2 only"
            12->"Q only"
            else->ranks[r-1]+"   or   "+ranks[r+1]
        }
        val action=h.hint()
        stock=h.remaining().toString()
        topLabel=if(lesson || random)title[h.hole] else "Hole ${h.hole+1}    ${title[h.hole]}"
        stats="${h.left} cards left   •   ${h.draws} draws"+if(lesson || random)"" else "   •   Par ${Hand.PAR[h.hole]}"
        status=when{
            h.state()==Hand.WON->"All seven columns clear"
            h.state()==Hand.EMPTY->"Stock empty and no legal play"
            lesson && h.steps==0->"Tap the 6 to play it on 5."
            lesson && h.steps==1 && h.draws==0->"Draw the stock card to reveal an ace."
            action==Hand.DRAW->"No adjacent rank. Draw a card."
            h.remaining()==0->"Empty stock. You can still play."
            h.streak()>=3->"${h.streak()} in a row! Keep the run going."
            else->"Play one above or below $top."
        }
        val info=if(flash>0f)call else status
        contentDescription=when(page){
            Page.MENU->"Golf Solitaire. "+title[hole]
            Page.PLAY->"${h.left} cards|$top|$stock|$info"
            Page.PAUSE->"Paused|$stats"
            Page.RESULT->(if(h.state()==Hand.WON)"Cleared" else "No moves")+"|"+h.left+"|"+h.draws
        }
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        refresh()
        invalidate()
    }
    private fun start(i:Int){
        if(i<6){hole=i;prefs.edit().putInt("recent",i).apply()}
        h=Hand(i,rng)
        restart()
    }
    private fun restart(){
        h.reset()
        guide=-1;move=0f;flash=0f
        show(Page.PLAY)
        audio.play(Cue.DRAW)
    }
    override fun pause(){
        if(page==Page.PLAY){move=0f;show(Page.PAUSE)}
    }
    override fun save(out:Bundle){
        out.putSerializable("hand",h)
        out.putString("page",page.name)
        out.putInt("hole",hole)
        out.putInt("suggestion",guide)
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
    private fun finish(){
        val won=h.state()==Hand.WON
        if(won && !h.guided && !lesson){
            val record=best(h.hole)
            if(record<0 || h.draws<record)prefs.edit().putInt("draws_${h.hole}",h.draws).apply()
        }
        audio.play(if(won)Cue.WIN else Cue.STUCK)
        Log.i("Fairway","stage=${h.hole+1} left=${h.left} draws=${h.draws} guided=${h.guided} won=$won")
        show(Page.RESULT)
    }
    private fun advise(message:String){
        call=message;flash=1.55f
        audio.play(Cue.ERROR)
        refresh()
    }
    private fun x(i:Int)=6+i*50
    private fun y(i:Int)=123+i*42
    private fun play(i:Int){
        if(i in 0..6 && h.sizes[i]==0)return
        if(!h.legal(i)){
            advise(when{
                i==Hand.DRAW->"Stock empty. Look for a playable card."
                abs(h.exposed(i)%13-h.top()%13)==12->"Ace and king do not connect."
                else->"${rank(h.exposed(i))} cannot follow ${rank(h.top())}. Try one rank away."
            })
            return
        }
        sourceX=if(i==Hand.DRAW)23 else x(i)
        sourceY=if(i==Hand.DRAW)407 else y(h.sizes[i]-1)
        h.play(i)
        flash=0f;guide=-1;move=.16f
        if(h.state()!=Hand.PLAY){finish();return}
        audio.play(if(i==Hand.DRAW)Cue.DRAW else Cue.PLAY)
        refresh()
    }
    private fun undo(){
        if(!h.undo()){advise("No move to undo yet.");return}
        move=0f;flash=0f;guide=-1
        audio.play(Cue.UNDO)
        show(Page.PLAY)
    }
    override fun activate(id:Int){
        when(id){
            in 0..7->play(id)
            8->undo()
            9->{
                guide=h.hint();h.guided=true
                call=if(guide==Hand.DRAW)"Tap the deck to draw." else "A legal move is lit in gold."
                flash=1.5f
                audio.play(Cue.PLAY);refresh()
            }
            10->pause()
            11->show(Page.PLAY)
            12->show(Page.MENU)
            13->restart()
            14->start(hole)
            15->start(Hand.LESSON)
            16->start(Hand.RANDOM)
            17->start(h.hole+1)
            18->{audio.effects=!audio.effects;audio.play(Cue.PLAY)}
            19->audio.music=!audio.music
            in 20..25->{hole=id-20;refresh();audio.play(Cue.PLAY)}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || e.actionMasked!=MotionEvent.ACTION_DOWN)return
        val c=((x-6)/50).toInt()
        if(c in 0..6 && x>=this.x(c) && x<this.x(c)+48 && y>=123 && y<this.y(h.sizes[c]-1))
            advise("Play the lowest card in the column.")
    }
    init{
        suits[0].apply{
            moveTo(0f,-10f);lineTo(8f,0f);lineTo(0f,10f);lineTo(-8f,0f);close()
        }
        suits[1].apply{
            moveTo(0f,9f);cubicTo(-14f,-1f,-9f,-13f,0f,-6f)
            cubicTo(9f,-13f,14f,-1f,0f,9f);close()
        }
        suits[2].apply{
            addCircle(0f,-5f,5f,Path.Direction.CW)
            addCircle(-4.5f,1f,5f,Path.Direction.CW)
            addCircle(4.5f,1f,5f,Path.Direction.CW)
        }
        suits[3].apply{
            moveTo(0f,-10f);cubicTo(14f,2f,9f,10f,0f,4f)
            cubicTo(-9f,10f,-14f,2f,0f,-10f);close()
        }
        refresh()
    }
    private fun Canvas.symbol(suit:Int,x:Int,y:Int,scale:Float){
        save();translate(x.toFloat(),y.toFloat());scale(scale,scale)
        brush.color=if(suit<2)ruby else ink
        drawPath(suits[suit],brush)
        if(suit>=2)panel(-2,1,4,9,ink,1f)
        restore()
    }
    private fun Canvas.card(id:Int,x:Int,y:Int,open:Boolean=true){
        val s=id/13
        val color=if(s<2)ruby else ink
        panel(x,y+2,48,68,ink,6f)
        panel(x,y,48,68,if(open)cream else 0xffe5e2cf.toInt(),6f)
        label(rank(id),x+15,y+23,21,color,heavy,24)
        symbol(s,x+36,y+16,.78f)
        if(open)symbol(s,x+24,y+45,1.45f)
        else panel(x+6,y+31,36,2,0x24545133,1f)
    }
    private fun Canvas.deck(x:Int,y:Int){
        panel(x,y,48,68,ivory,6f)
        panel(x+3,y+3,42,62,0xff1d5471.toInt(),4f)
        for(i in 0..2)for(j in 0..4)symbol(0,x+11+13*i,y+10+12*j,.49f)
        panel(x+5,y+21,38,27,ink,4f)
        label(stock,x+24,y+42,20,ivory,heavy)
    }
    private fun Canvas.course(){
        brush.shader=sky
        drawRect(0f,0f,360f,177f,brush)
        brush.shader=null
        dot(291f,59f,34f,gold)
        hill.rewind()
        hill.moveTo(0f,78f);hill.quadTo(83f,42f,185f,108f)
        hill.quadTo(258f,36f,360f,83f)
        hill.lineTo(360f,180f);hill.lineTo(0f,180f);hill.close()
        brush.color=0xff4c9d80.toInt();drawPath(hill,brush)
        for(i in 0..12){
            val x=i*14f
            val y=68+i*2f-i%4*6
            hill.rewind();hill.moveTo(x,y)
            hill.lineTo(x-17,y+56);hill.lineTo(x+17,y+56);hill.close()
            brush.color=teal;drawPath(hill,brush)
        }
        hill.rewind();hill.moveTo(0f,112f);hill.quadTo(107f,153f,201f,104f)
        hill.quadTo(260f,73f,360f,100f)
        hill.lineTo(360f,196f);hill.lineTo(0f,196f);hill.close()
        brush.color=felt;drawPath(hill,brush)
        brush.color=green
        drawOval(164f,110f,340f,146f,brush)
        brush.color=ink;drawOval(243f,124f,261f,130f,brush)
        panel(251,51,3,76,ink,1f)
        hill.rewind();hill.moveTo(254f,51f);hill.lineTo(287f,61f);hill.lineTo(254f,71f)
        hill.close();brush.color=ruby;drawPath(hill,brush)
        dot(211f,130f,4f,cream)
    }
    private fun Canvas.settings(){
        button(18,if(audio.effects)"Sound on" else "Sound off",17,572,158,48,teal,ivory)
        button(19,if(audio.music)"Music on" else "Music off",185,572,158,48,teal,ivory)
    }
    private fun Canvas.home(){
        course()
        label("GOLF SOLITAIRE",178,40,31,ink,slant)
        label("Clear seven columns in as few draws as you can.",180,176,16,ivory)
        for(i in 0..5){
            val score=best(i)
            button(20+i,(i+1).toString()+if(score>=0)" ✓" else "",14+56*i,201,52,47,
                if(i==hole)gold else ink,if(i==hole)ink else if(score>=0)green else ivory,18)
        }
        label(title[hole],180,284,24,ivory,heavy)
        label(tips[hole],180,310,16,green)
        val record=best(hole)
        label("Par ${Hand.PAR[hole]} draws    •    Best "+if(record<0)"—" else record.toString(),180,337,16,ivory)
        button(14,"Play hole ${hole+1}",26,356,308,56,gold,ink,19)
        button(15,"Learn in one short hand",26,427,308,49,ink,ivory)
        button(16,"Shuffle a full deck",26,489,308,48,teal,ivory)
        label("Random deals may be unwinnable.",180,557,14,ivory)
        settings()
    }
    private fun Canvas.flag(x:Int){
        // A cleared pile leaves its own putting green on the table.
        panel(x,123,48,68,teal,6f)
        brush.color=0xff51a77f.toInt()
        drawOval(x+4f,165f,x+44f,179f,brush)
        brush.color=ink
        drawOval(x+14f,169f,x+26f,175f,brush)
        panel(x+19,134,2,38,ivory,1f)
        hill.rewind()
        hill.moveTo(x+21f,134f)
        hill.lineTo(x+40f,141f)
        hill.lineTo(x+21f,148f)
        hill.close()
        brush.color=gold
        drawPath(hill,brush)
        dot(x+31f,171f,2.7f,cream)
    }
    private fun Canvas.fairway(){
        val off=if(random || lesson)0 else Hand.PAR[h.hole]
        val len=h.stock.size
        val dx=280f/len
        for(i in 0 until len){
            val played=i<h.draws
            val hue=if(!played)teal else if(off>0 && i>=off)coral else ivory
            val x=40f+i*dx
            brush.color=hue
            drawRect(x,381f,x+dx-2,385f,brush)
        }
        if(off>0)panel((40+off*dx).roundToInt()-2,377,4,12,gold,2f)
        dot(40f+h.draws*dx,383f,3.5f,cream)
    }
    private fun Canvas.table(dt:Float){
        tick=(tick+dt*4)%6.2832f
        if(flash>0){
            flash-=dt
            if(flash<=0)refresh()
        }
        label(topLabel,137,32,21,ivory,heavy,257)
        label(stats,137,60,15,green)
        button(10,"Pause",276,12,76,49,ink,ivory)
        label(if(flash>0)call else status,180,97,16,if(flash>0)coral else gold,heavy)
        val suggested=when{
            lesson && h.steps==0->0
            lesson && h.steps==1 && h.draws==0->Hand.DRAW
            lesson->h.hint()
            else->guide
        }
        for(i in 0..6){
            val x=x(i)
            if(h.sizes[i]==0){
                flag(x)
                continue
            }
            for(j in 0 until h.sizes[i]){
                val exposed=j==h.sizes[i]-1
                val y=y(j)
                if(exposed){
                    if(suggested==i)panel(x-2,y-4,52,78,gold,7f)
                    button(i,"",x,y,48,68,ink,green)
                }
                card(h.piles[i][j],x,y,exposed)
            }
        }
        fairway()
        panel(12,394,336,95,ink)
        if(suggested==Hand.DRAW || h.hint()==Hand.DRAW)panel(19,403,56,76,gold,7f)
        button(Hand.DRAW,"",23,407,48,68,felt,green,16,6f)
        if(h.remaining()>0){
            for(i in min(3,h.remaining()-1) downTo 1){
                panel(23+i*2,407+i*2,48,68,if(i%2==0)ivory else teal,6f)
            }
            deck(23,407)
        }else label("0",47,449,20,ivory)
        label("STOCK",47,513,15,ivory)
        label("DISCARD",132,513,15,ivory)
        card(h.discard[if(move>0 && h.steps>0)h.steps-1 else h.steps],108,407)
        label(playOn,250,427,16,ivory)
        label(option,250,463,25,gold,heavy)
        if(suggested>=0){
            val sx=if(suggested==Hand.DRAW)47 else x(suggested)+24
            val sy=if(suggested==Hand.DRAW)403 else y(h.sizes[suggested]-1)-3
            dot(sx.toFloat(),sy.toFloat(),4f+sin(tick),gold)
        }
        if(move>0){
            move-=dt
            val t=max(0f,move/.16f)
            val dx=(sourceX-108)*t
            val dy=(sourceY-407)*t
            card(h.top(),108+dx.roundToInt(),407+dy.roundToInt()-(sin(t*PI)*25).toInt())
        }
        button(8,"Undo",15,536,110,53,teal,ivory)
        button(9,if(lesson)"Show move" else "Hint   •   No record",135,536,210,53,teal,ivory)
        label(when{
            h.remaining()==1 && h.hint()!=Hand.DRAW->"One draw left. Check the exposed cards first."
            !random && !lesson && h.draws>0->"The gold post marks par. Fewer draws are better."
            else->"Tap the lowest card. Draw from stock when stuck."
        },180,618,15,ivory)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        val won=h.state()==Hand.WON
        course()
        label(topLabel,180,173,19,green)
        label(when{
            paused->"Paused"
            !won->"No moves left"
            lesson->"Lesson complete"
            random->"Deck cleared"
            h.draws<=Hand.PAR[h.hole]->"Par or better!"
            else->"Hole cleared"
        },180,219,29,ivory,heavy)
        label(stats,180,255,17,gold)
        label(when{
            paused->"Only the lowest card in a column can move."
            !won->"Stock empty. Undo a move or try again."
            lesson->"The last stock card can start a winning run."
            h.guided->"Hints used   •   No best recorded"
            else->"Personal best   ${best(h.hole)} draws"
        },180,288,16,ivory)
        when{
            paused->button(11,"Resume",27,325,306,52,gold,ink)
            !won->button(8,"Undo last move",27,325,306,52,gold,ink)
            lesson->button(14,"Play hole ${hole+1}",27,325,306,52,gold,ink)
            random->button(16,"New shuffle",27,325,306,52,gold,ink)
            h.hole<5->button(17,"Next   •   "+title[h.hole+1],27,325,306,52,gold,ink)
            else->button(16,"Try a shuffled deck",27,325,306,52,gold,ink)
        }
        button(13,"Retry same deal",27,394,306,52,teal,ivory)
        button(12,"Choose a hole",27,463,306,52,ink,ivory)
        settings()
    }
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(felt)
        when(page){
            Page.MENU->home()
            Page.PLAY->table(dt.toFloat())
            else->report()
        }
        page==Page.PLAY
    }
}
