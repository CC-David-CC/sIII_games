package com.ksu.phonegames.paint_puddle

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Base64
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(ctx:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(ctx,audio){
    private enum class Page { PAPER, MIX, BOOK, GALLERY, STORE, CONFIRM, PAUSE }
    private val g=Puddle()
    private val art=Studio()
    private val work=ctx.getSharedPreferences("paper",0)
    private val gallery=ctx.getSharedPreferences("gallery",0)
    private val sheet=Bitmap.createBitmap(660,648,Bitmap.Config.ARGB_8888)
    private val paint=Canvas(sheet).apply{scale(2f,2f)}
    private val area=Rect(15,80,345,404)
    private val thumbnails=arrayOfNulls<Bitmap>(4)
    private val tools=arrayOf("Line","Brush","Stamp","Eraser","Undo","Mix")
    private val palette=intArrayOf(0,1,2,3,4,5,5,6,7,8,9,16)
    private val names=arrayOf("Red","Yellow","Blue","White","Ink")
    private var page=Page.PAPER
    private var last=Page.PAPER
    private var restore=Page.PAPER
    private var pending=-1
    private var finger=-1
    private var time=0f
    private var hint=false
    private var splash=0f
    private var flash=0f
    private var toast=""
    private var state=""
    private var target=""
    private var mixed=0
    private var solved=false
    override val measuring get()=page==Page.PAPER || page==Page.MIX

    init{
        g.recover(prefs.getInt("level",0),prefs.getInt("solved",0),prefs.getInt("tool",1),
            prefs.getInt("paint",0),prefs.getInt("custom",5),prefs.getInt("sticker",0),
            prefs.getString("drops",""),prefs.getInt("tries",0))
        read(work,"ink",g.page)
        redraw()
        if(saved!=null || prefs.getBoolean("away",false)){
            restore=if(prefs.getBoolean("mix",false))Page.MIX else Page.PAPER
            page=Page.PAUSE
        }
        refresh()
    }
    private fun persist(){
        prefs.edit().putInt("level",g.level).putInt("solved",g.solved).putInt("tool",g.tool)
            .putInt("paint",g.paint).putInt("custom",g.custom).putInt("sticker",g.sticker)
            .putString("drops",g.drops).putInt("tries",g.attempts)
            .putBoolean("away",true).putBoolean("mix",page==Page.MIX || page==Page.BOOK ||
                (page==Page.PAUSE && restore==Page.MIX)).apply()
    }
    private fun store(dest:SharedPreferences=work,key:String="ink"){
        dest.edit().putString(key,Base64.encodeToString(g.page.pack(),Base64.NO_WRAP)).apply()
    }
    private fun read(src:SharedPreferences,key:String,to:Puddle.Sheet):Boolean{
        val raw=src.getString(key,null)?:return false
        return try{raw.length<180000 && to.load(Base64.decode(raw,Base64.DEFAULT))}
        catch(_:IllegalArgumentException){false}
    }
    private fun redraw(){
        sheet.eraseColor(Color.TRANSPARENT)
        for(i in 0 until g.page.size)art.mark(paint,g.page,i)
    }
    private fun thumbnail(i:Int):Bitmap?{
        thumbnails[i]?.let{return it}
        val temp=Puddle.Sheet()
        if(!read(gallery,"art$i",temp))return null
        val b=Bitmap.createBitmap(264,260,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        c.scale(.8f,.8f)
        for(j in 0 until temp.size)art.mark(c,temp,j)
        thumbnails[i]=b
        return b
    }
    private fun refresh(){
        mixed=g.color()
        solved=g.won()
        target=Puddle.RECIPE[g.level]
        state=when(page){
            Page.PAPER->"Paint "+g.page.strokes
            Page.MIX->if(solved)"Mixed "+Puddle.NAMES[g.level] else if(g.complete())"Try again" else "Mix "+(g.level+1)
            Page.PAUSE->"Paused"
            Page.BOOK->"Colors "+Integer.bitCount(g.solved)
            Page.STORE->"Save picture"
            Page.GALLERY->"Pictures"
            Page.CONFIRM->"Confirm"
        }
        contentDescription=state
        invalidate()
    }
    private fun show(next:Page){
        end(false)
        page=next
        flash=0f
        clearButtons()
        refresh()
        persist()
    }
    private fun notice(text:String){toast=text;flash=1.65f}
    override fun save(out:Bundle){end(false);persist();out.putBoolean("saved",true)}
    override fun pause(){
        end(false)
        if(page!=Page.PAUSE)restore=if(page==Page.MIX || page==Page.BOOK)Page.MIX else Page.PAPER
        show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.PAUSE->return false
            Page.CONFIRM->show(last)
            Page.BOOK->show(Page.MIX)
            Page.PAPER->pause()
            else->show(Page.PAPER)
        }
        return true
    }
    private fun prompt(i:Int){
        pending=i
        last=page
        show(Page.CONFIRM)
    }
    private fun commit(){
        if(pending<0){
            g.page.clear();redraw();store()
        }else if(last==Page.STORE){
            store(gallery,"art$pending")
            thumbnails[pending]=null
        }else{
            if(!read(gallery,"art$pending",g.page)){
                show(Page.PAPER);notice("Picture unavailable");return
            }
            redraw();store()
        }
        show(Page.PAPER)
        audio.play(Cue.TADA)
        if(pending>=0)notice(if(last==Page.STORE)"Saved!" else "Ready to paint")
    }
    private fun mix(i:Int){g.choose(i);hint=false;splash=0f;show(Page.MIX)}
    override fun activate(id:Int){
        if(finger!=-1)return
        when(id){
            0->pause()
            1->show(restore)
            2->show(Page.GALLERY)
            3->if(g.page.size>0)show(Page.STORE) else notice("Try painting first")
            4->if(g.page.size>0)prompt(-1)
            5->show(Page.PAPER)
            6->{audio.effects=!audio.effects;audio.play(Cue.TAP)}
            7->audio.music=!audio.music
            8->commit()
            9->show(last)
            in 10..13->{
                if(id==12)g.cycleStamp() else g.tool=id-10
                audio.play(Cue.TAP)
            }
            14->if(g.page.undo()){redraw();store();audio.play(Cue.WIPE)}
            15->show(Page.MIX)
            in 16..27->when(page){
                Page.PAPER->{
                    g.paint=if(id==21)g.custom else palette[id-16]
                    if(g.tool==Puddle.RUBBER)g.tool=Puddle.WIDE
                    audio.play(Cue.TAP)
                }
                Page.BOOK->mix(id-16)
                Page.MIX->if(g.pour(id-16)){
                    splash=.5f
                    if(g.complete() && !g.won())hint=true
                    audio.play(when{g.won()->Cue.TADA;g.complete()->Cue.WIPE;else->Cue.DROP})
                }
                Page.GALLERY,Page.STORE->{
                    val slot=id-16
                    if(page==Page.STORE && !gallery.contains("art$slot")){
                        pending=slot;last=page;commit()
                    }else if(gallery.contains("art$slot"))prompt(slot)
                }
                else->{}
            }
            28->{g.drops="";splash=0f;audio.play(Cue.WIPE)}
            29->{hint=!hint;audio.play(Cue.TAP)}
            30->show(Page.BOOK)
            31->if(g.level==11)show(Page.BOOK) else mix(g.level+1)
            32->{g.paint=g.level+5;g.custom=g.paint;g.sticker=g.level+1;g.tool=Puddle.STAMP;show(Page.PAPER)}
        }
        persist()
        refresh()
    }
    private fun end(cancel:Boolean){
        if(finger<0)return
        finger=-1
        if(cancel){g.page.undo();redraw()}else store()
        refresh()
    }
    private fun dab(x:Float,y:Float,first:Boolean){
        val a=(x.roundToInt()-15).coerceIn(0,330)
        val b=(y.roundToInt()-80).coerceIn(0,324)
        if(g.page.mark(a,b,g.paint,g.tool,g.sticker,first)){
            art.mark(paint,g.page,g.page.size-1)
        }else if(g.page.size>=Puddle.Sheet.MAX)notice("Page full • save a picture")
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PAPER)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(x in 15f..345f && y in 80f..404f){
                if(g.page.size>=Puddle.Sheet.MAX){notice("Page full • save a picture");return}
                finger=e.getPointerId(0);flash=0f
                audio.play(when(g.tool){2->Cue.STAMP;3->Cue.WIPE;else->Cue.DRAW})
                dab(x,y,true)
            }
            MotionEvent.ACTION_MOVE->if(finger>=0){
                val i=e.findPointerIndex(finger)
                if(i<0){end(false);return}
                for(j in 0 until e.historySize)
                    dab(e.getHistoricalX(i,j)*360/width,e.getHistoricalY(i,j)*640/height,false)
                val u=e.getX(i)*360/width
                val v=e.getY(i)*640/height
                dab(u,v,false)
                if(u !in 15f..345f || v !in 80f..404f)end(false)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                dab(x,y,false);end(false)
            }
            MotionEvent.ACTION_CANCEL->end(true)
        }
    }
    private fun Canvas.line(x:Int,y:Int,u:Int,v:Int,w:Int,c:Int){
        art.line(this,x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),w.toFloat(),c)
    }
    private fun Canvas.icon(id:Int,x:Int,y:Int){
        button(id,"",x-25,y-25,50,50,plum,ink,16,17f)
        when(id){
            0->for(i in -1..1 step 2)panel(x+i*6-3,y-11,7,21,cream,3f)
            2->{panel(x-14,y-11,28,22,cream,3f);panel(x-11,y-8,22,16,sea,2f)
                dot(x+5f,y-4f,3f,sun);line(x-9,y+6,x-2,y,4,plum);line(x-2,y,x+5,y+6,4,plum)}
            3->{panel(x-14,y-9,28,19,sun,4f);panel(x-7,y-13,12,6,sun)
                dot(x.toFloat(),y.toFloat(),8f,ink);dot(x.toFloat(),y.toFloat(),5f,sea)}
            4->{panel(x-11,y-15,22,28,cream,3f)
                line(x-6,y,x+6,y,3,plum);line(x,y-6,x,y+6,3,plum)}
            else->{line(x+9,y,x-10,y,4,cream);line(x-10,y,x-2,y-8,4,cream);line(x-10,y,x-2,y+8,4,cream)}
        }
    }
    private fun Canvas.swatch(id:Int,x:Int,y:Int,col:Int,selected:Boolean,r:Int=20){
        button(id,"",x-r-6,y-r-6,2*r+12,2*r+12,0x00000000,plum)
        if(selected)dot(x.toFloat(),y.toFloat(),r+6f,sea)
        dot(x.toFloat(),y+3f,r+2f,ink)
        dot(x.toFloat(),y.toFloat(),r+2f,if(selected)cream else 0xffcabee7.toInt())
        dot(x.toFloat(),y.toFloat(),r.toFloat(),col)
        dot(x-r*.34f,y-r*.38f,r*.23f,0x89ffffff.toInt())
        if(selected){
            val fg=if(col==Puddle.PAINT[4] || col==Puddle.PAINT[2])cream else ink
            line(x-7,y,x-2,y+5,3,fg);line(x-2,y+5,x+8,y-5,3,fg)
        }
    }
    private fun Canvas.pad(){
        icon(0,32,39);icon(2,89,39);icon(3,271,39);icon(4,328,39)
        label("Paint",180,35,23,cream,slant,119)
        label("PUDDLE",180,57,20,sea,heavy,119)
        panel(10,77,340,335,ink,9f)
        panel(12,77,336,330,cream,6f)
        panel(15,80,330,324,paper,1f)
        if(g.page.size==0){
            // The demonstration disappears at first touch. It is never saved.
            val phase=time%5f/5f
            for(i in 0..72){
                val f=i/72f
                if(f>phase*1.4f)break
                val x=64+224*f
                val y=303f-38*sin(7f*f)-46*f
                dot(x,y,10f,Puddle.PAINT[if(i<24)0 else if(i<48)1 else 2])
                if((i+1)/72f>phase*1.4f){
                    dot(x,y,16f,ink);dot(x,y,12f,cream)
                }
            }
            art.poppy(this,179f,175f,1.18f,time,Puddle.PAINT[g.paint],false)
            label("Draw here",180,365,21,plum,heavy)
        }else drawBitmap(sheet,null,area,brush)
        for(i in 0..11){
            val x=33+59*(i%6);val y=445+57*(i/6)
            val n=if(i==5)g.custom else palette[i]
            swatch(16+i,x,y,Puddle.PAINT[n],g.tool!=Puddle.RUBBER && n==g.paint && (i==5 || n!=g.custom))
            if(i==5)art.stamp(this,x+15f,y-14f,.46f,sun,10)
        }
        panel(5,541,350,93,ink,18f)
        for(i in 0..5){
            val x=35+i*58
            val selected=i==g.tool
            val fg=if(selected || i==5)ink else cream
            button(10+i,"",x-27,548,54,78,if(selected)sea else if(i==5)sun else plum,plum,16,13f)
            when(i){
                0,1->{line(x-9,588,x+10,565,if(i==0)5 else 11,fg)
                    line(x-10,590,x-6,585,if(i==0)5 else 11,pink)}
                2->art.stamp(this,x.toFloat(),576f,.96f,Puddle.PAINT[g.paint],g.sticker)
                3->{save();rotate(35f,x.toFloat(),575f);panel(x-10,559,20,31,pink,4f)
                    panel(x-10,571,20,11,cream,1f);restore()}
                4->{label("↶",x,589,33,fg,heavy)}
                else->{art.drop(this,x-6f,572f,.63f,Puddle.PAINT[2]);art.drop(this,x+7f,580f,.65f,pink)}
            }
            label(tools[i],x,614,13,fg,body,50)
        }
        if(flash>0){
            panel(44,337,272,48,ink);label(toast,180,368,18,sun,heavy,252)
        }
    }
    private fun Canvas.mixer(){
        icon(5,32,39);icon(0,327,39)
        label("Mix a color",180,34,22,cream,heavy,210)
        label(Puddle.NAMES[g.level],180,56,16,sea)
        val col=Puddle.PAINT[g.level+5]
        panel(16,80,328,254,0xff674e8e.toInt(),28f)
        for(i in 0..15){
            val x=32+(i*97)%295
            val y=98+(i*41)%212
            dot(x.toFloat(),y+4*sin(time+i),if(i%3==1)7f else 3f,0x26ffffff)
        }
        dot(257f,173f,66f,0x2960fff4)
        dot(257f,173f,56f,ink)
        dot(257f,173f,51f,cream)
        art.stamp(this,257f,173f,2.36f,col,g.level+1)
        art.poppy(this,104f,169f,1.19f,time,if(solved)col else mixed,solved)
        panel(51,242,258,72,ink,36f)
        panel(56,245,248,62,cream,32f)
        panel(61,249,238,51,mixed,26f)
        for(i in 0..5)dot(80+i*39f,267f+sin(time*4+i*1.4f)*6,4f+i%3,0x64ffffff)
        if(splash>0){
            val z=1-splash*2
            for(i in -3..3)art.drop(this,180f+i*31*z,267-135*z*(1-z)-i*i,.27f,mixed)
        }
        if(solved){
            for(i in 0..10)art.stamp(this,28+i*30f,352+sin(time*3+i)*7,.44f,if(i%2==0)sun else sea,10)
            label("New stamp!",180,411,31,sun,heavy)
            art.stamp(this,180f,468f,2.34f,col,g.level+1)
            button(32,"Paint",13,525,158,74,sea,ink,22,21f)
            button(31,if(g.level==11)"★  Book" else "Next   ▶",185,525,162,74,sun,ink,20,21f)
            art.stamp(this,146f,561f,.68f,col,g.level+1)
            return
        }
        val show=hint || g.attempts>0 || g.level<3
        val missing=if(show)g.missing() else ""
        for(i in target.indices){
            val x=180+(i*2-target.length+1)*49
            val filled=i<g.drops.length
            dot(x.toFloat(),384f,33f,if(filled)sea else plum)
            dot(x.toFloat(),384f,29f,ink)
            if(filled || show){
                val n=if(filled)g.drops[i]-'0' else missing[i-g.drops.length]-'0'
                art.drop(this,x.toFloat(),384f,if(filled)1.24f else .8f,Puddle.PAINT[n])
            }else label("?",x,394,28,cream,heavy)
            if(i!=target.lastIndex)label("+",x+49,392,24,cream,heavy)
        }
        if(g.complete()){
            label("Try these drops",180,450,20,cream)
            for(i in target.indices){
                val x=180+(i*2-target.length+1)*36
                art.drop(this,x.toFloat(),482f,1f,Puddle.PAINT[target[i]-'0'])
            }
            button(28,"↶   Try again",49,533,262,72,sun,ink,23,26f)
        }else{
            for(i in 0..4){
                swatch(16+i,39+70*i,474,Puddle.PAINT[i],false,26)
                label(names[i],39+70*i,523,14,cream)
            }
            button(30,"★ "+Integer.bitCount(g.solved)+"/12",10,551,104,66,plum,cream,18)
            button(28,"↶",127,551,102,66,plum,cream,32)
            button(29,"?",241,551,108,66,sun,ink,30)
        }
    }
    private fun Canvas.album(){
        icon(if(page==Page.BOOK)15 else 5,32,39)
        label(when(page){Page.BOOK->"Color book";Page.STORE->"Save a picture";else->"Pictures"},192,49,25,cream,heavy,249)
        if(page==Page.BOOK){
            for(i in 0..11){
                val x=68+112*(i%3);val y=148+125*(i/3)
                val won=g.solved and (1 shl i)!=0
                button(16+i,"",x-50,y-49,100,110,if(won)cream else plum,plum)
                art.stamp(this,x.toFloat(),y-7f,1.63f,Puddle.PAINT[i+5],i+1)
                label(Puddle.NAMES[i],x,y+44,15,if(won)ink else cream,heavy,92)
                if(won)dot(x+39f,y-38f,6f,sea)
            }
            label(""+Integer.bitCount(g.solved)+" / 12",180,618,20,sun,heavy)
            return
        }
        val rect=Rect()
        for(i in 0..3){
            val x=12+172*(i%2);val y=121+190*(i/2)
            button(16+i,"",x,y,163,172,cream,plum,16,15f)
            val b=thumbnail(i)
            if(b==null)label(if(page==Page.STORE)"+" else "·",x+81,y+104,48,plum)
            else{
                rect.set(x+9,y+13,x+154,y+156)
                drawBitmap(b,null,rect,brush)
            }
            label((i+1).toString(),x+81,y+163,14,ink)
        }
        button(5,"Back to painting",23,539,314,66,sea,ink,21)
    }
    private fun Canvas.overlay(){
        if(page==Page.PAUSE){
            art.poppy(this,180f,128f,1.48f,time,Puddle.PAINT[g.paint],false)
            label("Paused",180,237,33,cream,heavy)
            button(1,"▶   Resume",30,277,300,82,sea,ink,25,24f)
            button(5,"Paint",30,378,143,66,plum,cream,20)
            button(15,"Mix",187,378,143,66,sun,ink,20)
            button(6,if(audio.effects)"Sounds on" else "Sounds off",23,505,151,68,plum,cream)
            button(7,if(audio.music)"Music on" else "Music off",186,505,151,68,plum,cream)
        }else{
            label(when{pending<0->"Blank page?";last==Page.STORE->"Replace picture?";else->"Open picture?"},180,99,29,cream,heavy)
            panel(83,141,194,194,paper,10f)
            val b=if(last==Page.STORE || pending<0)sheet else thumbnail(pending)
            if(b!=null)drawBitmap(b,null,Rect(88,146,272,327),brush)
            label(if(last==Page.STORE)"Replaces the saved picture." else "Replaces the current drawing.",180,390,17,cream)
            button(9,"×",24,436,144,80,pink,ink,32)
            button(8,"✓",192,436,144,80,sea,ink,32)
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        time=(time+dt.toFloat())%120
        flash-=dt.toFloat();splash-=dt.toFloat()
        art.background(c,time)
        when(page){
            Page.PAPER->c.pad()
            Page.MIX->c.mixer()
            Page.BOOK,Page.GALLERY,Page.STORE->c.album()
            else->c.overlay()
        }
        return page==Page.MIX || page==Page.PAPER && (g.page.size==0 || flash>0 || finger>=0)
    }
}
