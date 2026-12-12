package com.ksu.phonegames.snack_safari

import android.content.*
import android.graphics.Canvas
import android.os.Bundle
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(ctx:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(ctx,audio){
    private enum class Page{PLAY,PAUSED,BOOK}
    private val art=Safari()
    private val g=Picnic.restore(prefs.getString("lunch",null),prefs.getInt("book",0),prefs.getInt("bonus",0))
    private var page=if(saved!=null || prefs.contains("lunch"))Page.PAUSED else Page.PLAY
    private val counts=arrayOf(Cue.ONE,Cue.TWO,Cue.THREE,Cue.FOUR,Cue.FIVE,Cue.SIX)
    private val digit=Array(24){it.toString()}
    private var time=0f
    private var touch=-1
    private var down=-1
    private var tray=false
    private var fx=0f
    private var fy=0f
    private var bite=0f
    private var guest=-1
    private var originX=180f
    private var originY=492f
    private var give=true
    private var wrong=-1
    private var shrug=0f
    private var cheer=0f
    private var idle=0f
    private var title=""
    private var note=""
    private var caption=""
    private var count=""
    override val measuring get()=page==Page.PLAY

    init{refresh()}
    private fun persist(){
        prefs.edit().putString("lunch",g.pack()).putInt("book",g.completed).putInt("bonus",g.bonus).apply()
    }
    private fun refresh(){
        val n=g.level+1
        title=if(g.seed!=0)"Surprise" else "Picnic $n"
        count=digit[Integer.bitCount(g.completed)]+" / 20"
        caption=when{
            g.won()->if(g.mode==Picnic.SHARE)"Fair shares!" else "Happy picnic!"
            g.mode==Picnic.PICK->"Which basket matches?"
            g.remaining==0->"Tap a full plate to take one back"
            g.mode==Picnic.SHARE->"Share equally"
            g.guests==1->"Tap "+Picnic.NAMES[g.guest[0]]+" to feed"
            else->"Match each order"
        }
        note=when{
            g.won()->if(g.seed!=0)"Surprises   "+g.bonus else "Stars   $count"
            g.mode==Picnic.PICK->"Count the pieces"
            g.remaining==0->"Look for the extra piece"
            g.mode==Picnic.SHARE->"One for each friend"
            else->"Tap or drag the fruit"
        }
        contentDescription=when(page){
            Page.PAUSED->"Paused"
            Page.BOOK->"Passport "+Integer.bitCount(g.completed)
            Page.PLAY->when{
                g.won()->"Feast $n"
                g.mode==Picnic.PICK->"Match $n"
                else->(if(g.mode==Picnic.SHARE)"Share" else "Snack")+" $n "+g.used()+"/"+g.total
            }
        }
        invalidate()
    }
    private fun release(){touch=-1;down=-1;tray=false}
    private fun show(next:Page){
        release();clearButtons()
        page=next
        bite=0f;shrug=0f;idle=0f;cheer=0f
        refresh();persist()
    }
    private fun start(i:Int){g.start(i,0);show(Page.PLAY)}
    override fun save(out:Bundle){release();persist();out.putBoolean("lunch",true)}
    override fun pause(){show(Page.PAUSED)}
    override fun back():Boolean{
        when(page){
            Page.PLAY->pause()
            Page.PAUSED->return false
            Page.BOOK->show(Page.PLAY)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            0->pause()
            1->show(Page.PLAY)
            2->show(Page.BOOK)
            3->{g.start(g.level,g.seed);show(Page.PLAY)}
            4->{audio.effects=!audio.effects;audio.play(Cue.ONE)}
            5->audio.music=!audio.music
            6->{g.hints=!g.hints;audio.play(Cue.HINT);persist();idle=0f;refresh()}
            7->if(g.used()>0){
                val seat=g.orders[g.used()-1]
                event(g.undo(),seat)
            }
            8->when{
                g.seed!=0->{g.another();show(Page.PLAY)}
                g.level==19->show(Page.BOOK)
                else->start(g.level+1)
            }
            9->{g.another();show(Page.PLAY)}
            in 10..29->start(id-10)
        }
    }
    private fun center(i:Int)=when(g.guests){1->180;2->95+170*i;else->65+115*i}
    private fun seat(x:Float):Int=when(g.guests){1->0;2->if(x<180)0 else 1;else->(x/120f).toInt().coerceIn(0,2)}
    private fun event(result:Int,n:Int){
        if(result==Picnic.NO)return
        idle=0f
        if(result==Picnic.TRY){
            wrong=n
            shrug=.79f
            audio.play(Cue.HINT)
        }else{
            guest=n
            give=result!=Picnic.BACK
            bite=.57f
            shrug=0f
            when(result){
                Picnic.FEAST->{audio.play(Cue.FEAST);cheer=1.65f}
                Picnic.BACK->audio.play(Cue.BACK)
                else->audio.play(counts[g.plate[n]-1])
            }
        }
        persist();refresh()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY || g.won())return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(y !in 72f..557f)return
                tray=y>=429
                if(g.mode==Picnic.PICK && !tray)return
                if(!tray && y>394)return
                touch=e.getPointerId(0)
                fx=x;fy=y
                down=when{
                    g.mode==Picnic.PICK->(x/120).toInt().coerceIn(0,2)
                    tray->-1
                    y>=291f->seat(x)+3
                    else->seat(x)
                }
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(touch)
                if(i>=0){fx=e.getX(i)*360/width;fy=e.getY(i)*640/height}
            }
            MotionEvent.ACTION_CANCEL->release()
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(touch==e.getPointerId(e.actionIndex)){
                val from=down
                release()
                if(x !in 0f..359.99f || y !in 72f..557f)return
                val n=seat(x)
                originX=180f;originY=490f
                when{
                    g.mode==Picnic.PICK->if(y<291 || y>=429 && (x/120).toInt()==from){
                        originX=63f+117*from
                        val result=g.pick(from)
                        event(result,if(result==Picnic.TRY)from else 0)
                    }
                    from==-1 && y>=429->if(g.guests==1)event(g.give(0),0)
                        else{g.hints=true;idle=3f;refresh()}
                    from==-1 && y<394->{originX=x;originY=y;event(g.give(n),n)}
                    from==n && y<291->event(g.give(n),n)
                    from==n+3 && y>=291 && y<394->if(g.plate[n]>0)event(g.take(n),n) else event(g.give(n),n)
                }
            }
        }
    }
    private fun Canvas.header(){
        button(0,"",9,10,50,50,ink,cream,16,16f)
        for(i in 0..1)panel(25+12*i,23,7,23,cream,3f)
        panel(70,7,220,56,ink,24f)
        label("Snack Safari",180,33,22,cream,slant,210)
        label(title,180,53,14,gold,heavy)
        button(2,"",301,10,50,50,ink,cream,16,16f)
        panel(311,21,30,25,cream,4f)
        panel(325,21,2,26,plum)
        art.star(this,318f,33f,6f,berry)
        art.star(this,334f,33f,6f,plum)
    }
    private fun Canvas.group(x:Int,y:Int,n:Int,r:Float,items:Int,show:Int=0){
        val columns=if(n<=3)n else (n+1)/2
        val step=r*2.12f
        for(i in 0 until n){
            val top=i<columns
            val row=if(top)columns else n-columns
            val cx=x+(i%columns-(row-1)*.5f)*step
            val cy=y+if(n<=3)0f else if(top)-r else r
            if(i<items)art.fruit(this,g.fruit,cx,cy,r)
            else{
                dot(cx,cy,r*.89f,if(show>0)mint else 0x3c65423f)
                dot(cx,cy,r*.61f,cream)
            }
        }
    }
    private fun Canvas.drawGuest(i:Int){
        val x=center(i)
        val three=g.guests==3
        val share=g.mode==Picnic.SHARE
        val target=g.wish[i]
        val actual=g.plate[i]
        val full=actual==target && (!share || g.hints || g.won())
        val over=share && actual>target && (g.hints || g.remaining==0)
        val visible=!share || g.hints || g.won()
        val n=if(visible)target else actual
        val width=when(g.guests){1->178;2->142;else->107}
        val wiggle=if(shrug>0 && i==wrong && g.mode!=Picnic.PICK)sin(shrug*36)*3 else 0f
        val wobble=if(g.won())abs(sin((time+i*.3f)*4))*8 else 0f
        if(touch!=-1 && g.mode!=Picnic.PICK && fy<291f && seat(fx)==i){
            dot(x.toFloat(),210f,if(three)51f else 76f,0x80fff6b7.toInt())
        }
        art.animal(this,g.guest[i],x+wiggle,208f-wobble,
            if(three).80f else if(g.guests==2)1.03f else 1.23f,
            time,g.won() || full,if(i==guest)sin(bite*5.5f) else 0f,
            if(touch>=0)((fx-x)/80).coerceIn(-1f,1f) else sin(time*.9f+i))
        val bg=when{over->berry;full->mint;else->cream}
        panel(x-width/2,76,width,63,ink,20f)
        panel(x-width/2,73,width,62,bg,20f)
        dot(x.toFloat(),137f,8f,bg)
        if(visible){
            label(digit[n],x-width/2+21,115,29,ink,heavy)
            val r=min(14f,(width-46)/6.55f)
            group(x+17,103,n,r,n)
        }else{
            label("=",x-20,114,27,plum,heavy)
            label(digit[actual],x+16,115,28,ink,heavy)
        }
        if(g.mode==Picnic.PICK && !g.won())return
        val w=if(three)106 else 145
        panel(x-w/2,304,w,77,ink,31f)
        panel(x-w/2,300,w,77,if(over)gold else if(full)mint else 0xff8eb9c5.toInt(),31f)
        panel(x-w/2+5,305,w-10,67,cream,28f)
        group(x,336,if(visible)max(n,actual) else actual,if(three)14f else 16.5f,actual,if(g.hints)1 else 0)
        if(actual>0){
            dot(x.toFloat(),375f,14f,ink)
            label(digit[actual],x,381,16,cream,heavy)
        }
        if(over){
            label("↓",x+34,381,25,gold,heavy)
        }else if(!g.won() && g.needsFood(i) && (idle>3 || g.hints)){
            val y=278+sin(time*5)*5
            dot(x.toFloat(),y,12f,gold)
            label("↑",x,y.toInt()+6,19,ink,heavy)
        }
    }
    private fun Canvas.tray(){
        panel(15,429,330,121,ink,34f)
        panel(15,425,330,118,0xff9b5336.toInt(),34f)
        panel(20,429,320,105,gold,31f)
        panel(26,435,308,93,cream,27f)
        val n=g.remaining
        if(n==0)label("↓",180,498,39,plum,heavy)
        else{
            val cols=if(n<=6)n else (n+1)/2
            val r=if(n<=6)min(30f,131f/cols) else min(20f,127f/cols)
            for(i in 0 until n){
                if(touch!=-1 && tray && i==n-1)continue
                val top=i<cols
                val row=if(top)cols else n-cols
                val cx=180+(i%cols-(row-1)*.5f)*r*2.23f
                val cy=483f+if(n<=6)0f else if(top)-r else r
                art.fruit(this,g.fruit,cx,cy,r)
            }
        }
        dot(315f,437f,19f,ink);label(digit[n],315,444,20,cream,heavy)
    }
    private fun Canvas.baskets(){
        for(i in 0..2){
            val x=63+i*117
            val n=g.baskets[i]
            val miss=i==wrong && shrug>0
            save();if(miss)translate(4*sin(shrug*32),0f)
            panel(x-54,435,108,113,ink,21f)
            panel(x-54,431,108,111,when{miss->berry;touch!=-1 && i==down->mint;else->gold},21f)
            panel(x-49,436,98,78,cream,17f)
            group(x,475,n,15.3f,n)
            if(g.hints || miss)label(digit[n],x,536,22,ink,heavy)
            else for(j in 0 until 5)panel(x-39+j*17,522,11,4,plum,2f)
            restore()
        }
    }
    private fun Canvas.feed(){
        if(bite<=0)return
        val f=(1-bite/.57f).coerceIn(0f,1f)
        val q=if(give)f else 1f-f
        val x=originX*(1-q)+center(guest)*q
        val y=originY*(1-q)+(if(give)222 else 334)*q-72*sin(q*PI).toFloat()
        art.fruit(this,g.fruit,x,y,20f-9*q)
    }
    private fun Canvas.play(){
        header()
        for(i in 0 until g.guests)drawGuest(i)
        if(g.won()){
            panel(20,405,320,115,ink,28f)
            label(caption,180,448,28,gold,heavy)
            label(note,180,486,19,cream)
            art.star(this,68f,478f,20f,gold)
            art.star(this,292f,478f,20f,gold)
            button(3,"↶",16,539,71,74,plum,cream,32,20f)
            button(8,if(g.level==19 && g.seed==0)"★   Passport" else "Next    ▶",99,539,244,74,mint,ink,24,20f)
            if(cheer>0)for(i in 0..20){
                val y=(1.65f-cheer)*270+i*17%201-77
                art.star(this,14+i*16+sin(time*6+i)*13,y,4f+i%5,if(i%2==0)gold else cream)
            }
        }else{
            if(g.mode==Picnic.PICK){
                panel(29,319,302,89,ink,29f)
                label(caption,180,354,21,cream,heavy)
                label(if(shrug>0)"Try another basket" else note,180,386,17,gold)
                baskets()
            }else{
                panel(49,392,262,29,ink,14f)
                label(caption,180,412,15,cream,body,248)
                tray()
            }
            button(if(g.mode==Picnic.PICK)3 else 7,"↶",15,564,62,60,ink,cream,29,19f)
            panel(84,564,192,60,plum,21f)
            label(note,180,591,16,cream,body,180)
            label(if(g.mode==Picnic.SHARE)"=" else Picnic.FOOD[g.fruit],180,613,15,gold,heavy)
            button(6,"?",283,564,62,60,if(g.hints)mint else gold,ink,26,19f)
            if(touch!=-1 && tray && fy<424 && (g.remaining>0 || g.mode==Picnic.PICK)){
                if(g.mode==Picnic.PICK)group(fx.toInt(),fy.toInt(),g.baskets[down],12f,g.baskets[down])
                else art.fruit(this,g.fruit,fx,fy,27f)
            }
        }
        feed()
    }
    private fun Canvas.book(){
        panel(5,7,350,626,ink,26f)
        button(1,"←",15,21,55,54,plum,cream,24)
        label("Passport",185,57,28,cream,heavy)
        label(count,300,52,17,gold,heavy)
        for(i in 0 until 20){
            val x=58+81*(i%4);val y=124+85*(i/4)
            val earned=g.completed and (1 shl i)!=0
            button(i+10,"",x-37,y-39,74,78,if(earned)mint else plum,ink,16,17f)
            art.animal(this,Picnic.LUNCH[i][1],x.toFloat(),y-8f,.43f,time,earned,0f)
            label(digit[i+1],x,y+33,14,if(earned)ink else cream,heavy)
            if(earned)art.star(this,x+25f,y-25f,10f,gold)
        }
        button(9,"?    Surprise picnic",20,532,320,72,gold,ink,21,22f)
    }
    private fun Canvas.paused(){
        panel(15,38,330,559,ink,30f)
        art.animal(this,g.guest[0],180f,128f,1.13f,time,false,0f)
        label("Paused",180,242,29,cream,heavy)
        button(1,"▶   Resume",33,269,294,72,mint,ink,23,22f)
        button(3,"↶   Replay",33,359,294,65,gold,ink,21,22f)
        button(2,"★   Passport",33,437,294,57,plum,cream,19,20f)
        button(4,if(audio.effects)"Sounds on" else "Sounds off",32,511,143,58,plum,cream)
        button(5,if(audio.music)"Music on" else "Music off",185,511,143,58,plum,cream)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.PLAY){
            val d=dt.toFloat()
            time=(time+d)%180
            bite-=d;shrug-=d;cheer-=d;idle+=d
        }
        art.backdrop(c,g.level,time)
        when(page){
            Page.PLAY->c.play()
            Page.BOOK->c.book()
            Page.PAUSED->c.paused()
        }
        return page==Page.PLAY
    }
}
