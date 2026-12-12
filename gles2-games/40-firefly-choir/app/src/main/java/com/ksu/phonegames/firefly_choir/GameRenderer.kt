package com.ksu.phonegames.firefly_choir

import android.content.*
import android.graphics.Canvas
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,private val audio:GameAudio<Cue>,
    saved:Bundle?):ArcadeView(context,audio){
    private val art=Marsh()
    private val ink=art.dark
    private val milk=art.cream
    private val gold=art.colors[0]
    private val mint=art.colors[1]
    private val blue=0xff39436c.toInt()
    private val c=saved?.getSerializable("choir") as? Choir?:Choir().also{
        it.song=prefs.getString("song","")?.takeIf { tune -> Choir.validTune(tune) } ?: ""
        it.slow=prefs.getBoolean("slow",false)
    }
    private val voices=arrayOf(Cue.POND,Cue.REED,Cue.STAR,Cue.MOON)
    private val labels=arrayOf("Free play","Echo","Find the missing note","Your duet")
    private val lit=DoubleArray(4)
    private val slots=IntArray(4){-1}
    private val progress=Array(2){m->IntArray(15){i->prefs.getInt("r$m.$i",0)}}
    private var page=saved?.getInt("page")?:0
    private var pick=saved?.getInt("pick")?:1
    private var clock=0.0
    private var help=0.0
    private var celebrate=0.0
    private var first=true
    private var praise=0.0
    override val measuring get()=page==0
    private fun show(p:Int){
        page=p;clearButtons();invalidate()
    }
    override fun save(out:Bundle){
        out.putInt("page",page);out.putInt("pick",pick);out.putSerializable("choir",c)
    }
    override fun pause(){if(page==0)show(1)}
    override fun back():Boolean{
        when(page){
            0->pause()
            1->return false
            2->show(1)
        }
        return true
    }
    private fun sing(i:Int){
        lit[i]=clock+.46
        slots[i]=when{
            c.listening->c.cursor-1
            c.mode==Choir.FREE->c.song.lastIndex
            else->c.index-1
        }
        audio.play(voices[i])
    }
    private fun saveTune(){prefs.edit().putString("song",c.song).apply()}
    private fun open(mode:Int,level:Int){
        c.open(mode,level)
        first=false
        lit.fill(0.0)
        slots.fill(-1)
        help=0.0;celebrate=0.0;praise=0.0
        show(0)
    }
    private fun answer(note:Int){
        first=false
        val v=c.press(note)
        if(v==0)return
        if(v<0){
            audio.play(Cue.RESET)
            help=clock+1.4
            return
        }
        help=0.0
        // The free tape rolls forward when it fills up.
        if(c.mode==Choir.FREE && c.song.length==12 && slots.any{it==11})
            for(j in slots.indices)slots[j]--
        sing(note)
        if(c.mode==0)saveTune()
        if(v==2){
            praise=clock+.6
            celebrate=clock+2
            if(c.mode in 1..2){
                val m=c.mode-1
                val r=maxOf(c.rating(),progress[m][c.level])
                progress[m][c.level]=r
                prefs.edit().putInt("r$m."+c.level,r).apply()
            }
            Log.i("Choir","stage="+(c.level+1)+" mode="+c.mode+" rating="+c.rating()+" misses="+c.misses)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=0 || c.listening || c.done)return
        if(e.actionMasked==MotionEvent.ACTION_DOWN || e.actionMasked==MotionEvent.ACTION_POINTER_DOWN){
            if(y in 156f..461f)answer((if(y<307)0 else 2)+(if(x<180)0 else 1))
        }
    }
    override fun activate(id:Int){
        when(id){
            0->show(1)
            1->show(0)
            2->open(0,0)
            3,4->{pick=id-2;show(2)}
            5->audio.effects=!audio.effects
            6->audio.music=!audio.music
            7->{c.slow=!c.slow;prefs.edit().putBoolean("slow",c.slow).apply()}
            8->{if(c.song.isNotEmpty() && !c.listening){c.song=c.song.dropLast(1);slots.fill(-1);audio.play(Cue.RESET);saveTune()}}
            9->if(c.song.isNotEmpty() && !c.listening)open(3,0)
            10->if(!c.listening){help=0.0;c.listen(true)}
            11->if(c.mode in 1..2 && c.level<14)open(c.mode,c.level+1) else if(c.mode==3)open(0,0) else {pick=c.mode;show(2)}
            12->open(c.mode,c.level)
            13->{pick=c.mode;show(2)}
            in 20..34->open(pick,id-20)
        }
    }
    private fun Canvas.menu(){
        panel(0,0,360,640,0xb6121b38.toInt(),0f)
        label("Firefly Choir",180,66,33,milk,heavy)
        label("Play together • no timer",180,102,18,mint)
        button(1,"▶   Resume",18,133,324,59,mint,ink,21)
        button(2,"♫   Make a tune",18,205,324,59,gold,ink,20)
        button(3,"●   Copy the singers",18,277,324,59,art.colors[2],ink,19)
        button(4,"◆   Finish the pattern",18,349,324,59,art.colors[3],ink,19)
        button(7,if(c.slow)"Speed   •   Slow" else "Speed   •   Normal",18,443,324,57,blue,milk)
        button(5,"Sound "+if(audio.effects)"on" else "off",18,516,155,53,blue,milk)
        button(6,"Music "+if(audio.music)"on" else "off",187,516,155,53,blue,milk)
        label("Hand the phone to a friend to try your tune",180,608,16,milk)
    }
    private fun Canvas.map(){
        panel(0,0,360,640,0xb615213e.toInt(),0f)
        label(labels[pick],180,57,26,milk,heavy)
        label(if(pick==1)"Watch, listen and tap the same friends" else "The first row repeats • fill the gap",180,93,17,mint)
        for(i in 0..14){
            val n=progress[pick-1][i]
            button(20+i,(i+1).toString()+when(n){2->" ★";1->" ✓";else->""},
                18+111*(i%3),121+72*(i/3),102,61,when(n){2->gold;1->mint;else->blue},if(n==0)milk else ink,22)
        }
        label("★   Get it on your first listen",180,510,17,gold)
        button(0,"Back",18,547,324,61,milk,ink)
    }
    private fun Canvas.notes(s:String,y:Int,start:Int,n:Int){
        val width=minOf(42,318/maxOf(1,n))
        for(i in 0 until n){
            val j=start+i
            val x=180+(i*2+1-n)*width/2
            val voice=s[j]-'0'
            val visible=when{
                c.mode==0 || c.done->true
                c.mode==2->j<s.length-1
                c.listening->j<c.cursor
                else->j<c.index
            }
            if(c.listening && c.cursor==j+1)dot(x.toFloat(),y-6f,14f,blue)
            label(if(visible)art.marks[voice] else if(j==c.index)"?" else "·",x,y,if(width<30)18 else 22,if(visible)art.colors[voice] else milk,heavy)
        }
    }
    // A note travels from its singer to the exact slot in the displayed score.
    private fun Canvas.follow(i:Int,x:Int,y:Int,length:Int){
        val j=slots[i]
        if(j !in 0 until length || clock>=lit[i])return
        val n=if(c.mode==Choir.PATTERN)length/2 else length
        val width=minOf(42,318/n)
        val targetX=180+((j%n)*2+1-n)*width/2
        val targetY=if(c.mode==Choir.PATTERN)103+j/n*31 else 117
        val t=(1-(lit[i]-clock)/.46).toFloat().coerceIn(0f,1f)
        val u=t*(2-t)
        val cx=x+(targetX-x)*u+(if(x<180)-1 else 1)*49f*4*u*(1-u)
        val cy=y-25+(targetY-y+25)*u
        val r=10f-7f*t
        dot(cx,cy,r+2,ink)
        dot(cx,cy,r,art.colors[i])
        dot(cx-1f,cy-1.5f,r*.4f,milk)
    }
    private fun Canvas.play(){
        panel(0,0,360,70,ink,0f)
        label(if(c.mode==0)"Firefly Choir" else labels[c.mode]+if(c.mode==3)"" else "  "+(c.level+1),128,44,23,milk,heavy,239)
        button(0,"Menu",257,10,91,50,blue,milk)
        val s=c.challenge()
        panel(12,78,336,75,ink,17f)
        if(c.mode==2){
            notes(s,109,0,s.length/2)
            notes(s,140,s.length/2,s.length/2)
        }else if(s.isEmpty())label("Tap a firefly to sing",180,122,21,gold,heavy)
        else notes(s,123,0,s.length)
        val hint=clock<help && !c.done && !c.listening && c.mode!=0
        for(i in 0..3){
            val focus=hint && s[c.index]-'0'==i
            val x=92+176*(i%2)
            val y=235+150*(i/2)
            if(focus)dot(x.toFloat(),y.toFloat(),69f,art.colors[i])
            val glowing=clock<lit[i] || focus || (first && s.isEmpty() && (clock/.88).toInt()%4==i)
            art.draw(this,i,x,y,clock,glowing)
        }
        for(i in 0..3)follow(i,92+176*(i%2),235+150*(i/2),s.length)
        if(clock<celebrate){
            for(i in 0..15){
                val a=(celebrate-clock+i*.21)%1.5
                dot((23*i+11).toFloat(),(164+a*191).toFloat(),4f,art.colors[i%4])
            }
        }
        panel(0,464,360,176,ink,0f)
        label(when{
            c.listening->"Watch and listen"
            c.done->if(c.rating()==2)"★  First try!" else "You found it!"
            c.mode==0->if(s.isEmpty())"Each friend has a sound" else "Your tune • last 12 notes"
            hint->"Try the glowing friend"
            c.mode==2->"What comes next?"
            else->"Your turn • repeat the tune"
        },180,495,19,milk,heavy)
        if(c.done){
            button(11,if(c.mode==3)"Edit your tune" else if(c.level==14)"Songbook" else "Next  ▶",14,510,332,53,mint,ink,19)
            button(12,"Try again",14,574,158,50,blue,milk)
            button(10,"Hear it",188,574,158,50,blue,milk)
        }else if(c.mode==0){
            if(s.isNotEmpty()){
                button(10,"▶  Play",14,510,104,53,gold,ink)
                button(8,"Undo",128,510,104,53,blue,milk)
                button(9,"Pass it",242,510,104,53,art.colors[2],ink)
            }else label("Make a tune, then pass it to a friend",180,543,17,mint)
            button(3,"Copy me",14,574,158,50,mint,ink)
            button(4,"Patterns",188,574,158,50,art.colors[3],ink)
        }else{
            button(10,"▶  Show again",14,510,332,53,gold,ink,18)
            button(7,if(c.slow)"Speed • Slow" else "Speed • Normal",14,574,158,50,blue,milk)
            button(if(c.mode==3)2 else 13,if(c.mode==3)"Free play" else "Songbook",188,574,158,50,blue,milk)
        }
    }
    override fun drawScene(canvas:Canvas,dt:Double):Boolean{
        if(page==0){
            clock+=dt
            val note=c.tick(dt)
            if(note>=0)sing(note)
            if(praise>0 && clock>=praise){
                if(!c.listening)audio.play(Cue.BLOOM)
                praise=0.0
            }
        }
        art.background(canvas,clock)
        when(page){0->canvas.play();1->canvas.menu();else->canvas.map()}
        val cue=when{
            page==1->"Menu"
            page==2->"Songbook"
            c.listening->"Watch and listen"
            c.done->"Finished"
            c.mode==0->"Free play"
            clock<help->"Try the glowing friend"
            c.mode==2->"What comes next?"
            else->"Your turn"
        }
        if(contentDescription!=cue)contentDescription=cue
        return page==0
    }
}
