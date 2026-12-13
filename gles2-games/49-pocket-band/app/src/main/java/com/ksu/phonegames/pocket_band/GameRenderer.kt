package com.ksu.phonegames.pocket_band

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{DECK,BOOK,CLEAR,IMPORT}
    private val art=Reef()
    private val b=saved?.getSerializable("band") as? Band ?: Band().apply{
        load(prefs.getString("mix",""))
        tempo=prefs.getInt("tempo",1).coerceIn(0,2)
        pick(prefs.getInt("voice",0))
    }
    private var page=Page.values().getOrElse(saved?.getInt("page")?:0){Page.DECK}
    private var paused=saved!=null
    private val wins=IntArray(9){prefs.getInt("song$it",0)}
    private val names=arrayOf("Bells","Drums","Horns")
    private val invitations=arrayOf("+ Bells","+ Drums","+ Horns")
    private val soloTips=arrayOf("Tap Drums or Horns to join Bells",
        "Tap Bells or Horns to join Drums","Tap Bells or Drums to join Horns")
    private val speeds=arrayOf("Slow","Easy","Quick")
    private val samples=Cue.values()
    private val fingers=IntArray(32){-1}
    private val lit=FloatArray(18)
    private val note=IntArray(3){-1}
    private var clock=0f
    private var flash=0f
    private var retry=0f
    private var error=""
    private var recording=""
    private var melody=""
    private var message=""
    override val measuring get()=!paused&&page==Page.DECK
    init{refresh()}
    private fun refresh(){
        recording=if(b.armed)"REC" else "Record"
        melody=if(b.mode==Band.STUDIO)"Pocket Band" else Band.NAMES[b.lesson]
        message=when{
            b.mode==Band.SHOW->"Watch the song"
            b.mode==Band.COPY->"Your turn • follow the ring"
            b.mode==Band.BOW->if(b.medal()==2)"Encore!  ★" else "You did it!"
            b.count()==0 && b.armed->"Tap a shape to play ${names[b.voice]}"
            b.armed&&b.playing->"Tap shapes to record ${names[b.voice]} in time"
            !b.hasPart(b.voice)&&!b.armed->"Tap Record to add ${names[b.voice]}"
            !b.hasPart(b.voice)->"Tap a shape to add ${names[b.voice]}"
            b.count()>=2&&!b.hasPart((b.voice+1)%3)&&!b.hasPart((b.voice+2)%3)->soloTips[b.voice]
            b.playing->"Tap Record to add more ${names[b.voice]}"
            b.armed->"Recording ${names[b.voice]} • tap another shape"
            else->"Play along or tap a beat to edit"
        }
        contentDescription=when{
            paused->"Paused ${b.count()} notes"
            page==Page.BOOK->"Patterns ${wins.count{it>0}}"
            page==Page.CLEAR->"Clear all"
            page==Page.IMPORT->"Replace ${names[b.instrument()]}"
            b.mode==Band.SHOW->"Listen ${b.lesson+1}"
            b.mode==Band.COPY->"Repeat ${b.lesson+1} pad ${b.wanted()+1}"
            b.mode==Band.BOW->"Solved ${b.lesson+1} medal ${b.medal()}"
            else->"Studio ${names[b.voice]} ${b.count()} notes ${if(b.playing)"Loop" else "Stop"} ${if(b.armed)"Record" else "Jam"}. $message"
        }
        invalidate()
    }
    private fun persist(){
        prefs.edit().putString("mix",b.encode()).putInt("tempo",b.tempo).putInt("voice",b.voice).apply()
    }
    private fun show(next:Page){
        clearButtons();fingers.fill(-1);page=next;retry=0f;error="";flash=0f
        lit.fill(0f);note.fill(-1);refresh()
    }
    override fun save(out:Bundle){
        out.putSerializable("band",b);out.putInt("page",page.ordinal)
    }
    override fun pause(){paused=true;fingers.fill(-1);clearButtons();refresh()}
    private fun studio(){
        paused=false
        if(b.mode!=Band.STUDIO)b.studio()
        show(Page.DECK)
    }
    override fun back():Boolean{
        when{
            paused->{paused=false;refresh()}
            page==Page.CLEAR||page==Page.IMPORT->show(Page.DECK)
            page==Page.BOOK->studio()
            b.mode!=Band.STUDIO->show(Page.BOOK)
            else->return false
        }
        return true
    }
    private fun speak(index:Int){
        audio.play(samples[index])
        note[index/6]=index%6
        lit[index]=.29f
    }
    private fun playPad(i:Int){
        if(b.mode==Band.SHOW||b.mode==Band.BOW)return
        val wasArmed=b.armed
        val result=b.press(i)
        if(result==0)return
        speak(b.instrument()*6+i)
        if(result<0){retry=1.1f;error="Try the glowing shape"}
        else{retry=0f;error=""}
        if(wasArmed)persist()
        if(result==2){
            fingers.fill(-1);flash=1.45f
            wins[b.lesson]=max(wins[b.lesson],b.medal())
            prefs.edit().putInt("song${b.lesson}",wins[b.lesson]).apply()
            Log.i("Band","song=${b.lesson+1} stage=${b.lesson+1} misses=${b.mistakes}")
        }
        refresh()
    }
    private fun padAt(x:Float,y:Float):Int{
        if(x<7||x>=353||y<318||y>=493)return -1
        return ((x-7)/115.34f).toInt().coerceIn(0,2)+if(y>=406)3 else 0
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(paused||page!=Page.DECK||b.mode==Band.SHOW||b.mode==Band.BOW)return
        val k=e.getPointerId(e.actionIndex)
        if(k !in fingers.indices)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                val p=padAt(x,y)
                fingers[k]=p
                if(p>=0)playPad(p)
            }
            MotionEvent.ACTION_MOVE->if(b.mode==Band.STUDIO)for(i in 0 until e.pointerCount){
                val id=e.getPointerId(i)
                if(id in fingers.indices&&fingers[id]>=0){
                    val p=padAt(e.getX(i)*360/width,e.getY(i)*640/height)
                    if(p>=0&&p!=fingers[id]){fingers[id]=p;playPad(p)}
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->fingers[k]=-1
            MotionEvent.ACTION_CANCEL->fingers.fill(-1)
        }
    }
    private fun hint(text:String){retry=1.25f;error=text}
    override fun activate(id:Int){
        fingers.fill(-1);retry=0f
        when(id){
            0->{paused=!paused;clearButtons()}
            1->{b.record();if(b.armed)hint("Record • tap the shapes")}
            2->{if(b.count()==0)hint("Tap Record and add a note") else b.play()}
            3->{if(b.undo())persist() else hint("Nothing to undo")}
            4->{b.tempo();persist()}
            5->show(Page.BOOK)
            6->if(b.count()>0)show(Page.CLEAR)else hint("The score is empty")
            7->{if(b.playing&&!b.armed)hint("Tap Record to edit") else{b.rest();persist()}}
            8->studio()
            9->{b.erase();persist();show(Page.DECK)}
            10->{b.demo();show(Page.DECK)}
            11->{if(b.lesson<8){b.challenge(b.lesson+1);show(Page.DECK)}else show(Page.BOOK)}
            12->show(Page.IMPORT)
            13->{b.takeHome();persist();show(Page.DECK)}
            14->{audio.effects=!audio.effects;if(audio.effects)audio.play(Cue.CHIME)}
            15->audio.music=!audio.music
            16->show(Page.DECK)
            in 17..19->{b.pick(id-17);persist();speak(b.voice*6+2)}
            in 20..27->b.select(id-20)
            in 28..36->{b.challenge(id-28);show(Page.DECK)}
        }
        refresh()
    }
    private fun advance(dt:Double){
        clock=(clock+dt.toFloat())%900f
        for(i in lit.indices)lit[i]=max(0f,lit[i]-dt.toFloat())
        retry=max(0f,retry-dt.toFloat())
        if(flash>0){
            val prev=flash
            flash=max(0f,flash-dt.toFloat())
            if(prev>1f&&flash<=1f)audio.play(Cue.BLOOM)
        }
        if(page==Page.DECK&&b.playing){
            val sound=b.advance(dt*1000)
            if(!b.playing)refresh()
            else if(sound!=0)for(i in 0..17)if(sound and (1 shl i)!=0)speak(i)
        }
    }
    private fun Canvas.header(){
        panel(0,0,360,55,deep,0f)
        label(melody,136,37,25,foam,slant,253)
        button(0,"",288,5,61,44,tide,deep)
        panel(308,16,6,21,foam,2f);panel(323,16,6,21,foam,2f)
    }
    private fun Canvas.trio(){
        art.sea(this,clock)
        header()
        val studio=b.mode==Band.STUDIO
        for(i in 0..2){
            val x=65+i*115
            val front=i==b.instrument()
            if(studio)button(17+i,"",x-55,59,110,134,0,0)
            val n=note[i]
            val on=n>=0&&lit[i*6+n]>0
            if(front){
                dot(x.toFloat(),122f,53f,0x448feffb)
                dot(x.toFloat(),122f,46f,0x226dfaf5)
            }
            art.player(this,i,x.toFloat(),119f,clock,on,if(front)1.04f else .87f)
            if(on){
                val v=1-lit[i*6+n]/.29f
                val u=x+34f-10*v
                val y=102-30*v
                dot(u,y,13f,deep)
                art.shape(this,n,u,y,10f,art.colors[n])
            }
            panel(x-47,164,94,27,if(front)art.players[i] else deep,14f)
            val add=studio&&!front&&!b.hasPart(i)
            label(if(add)invitations[i] else names[i],x,183,15,if(front)deep else if(add)gold else foam,heavy,83)
        }
    }
    private fun Canvas.score(){
        val studio=b.mode==Band.STUDIO
        panel(7,198,346,83,ink,16f)
        for(i in 0..7){
            val x=33+42*i
            val active=when{
                b.playing->i==b.shown
                b.mode==Band.COPY->i==b.cursor
                studio&&b.armed->i==b.cursor
                else->false
            }
            val pitch=b.score(i)
            val bg=when{
                active->if(studio&&b.armed)pink else gold
                !studio&&!b.playing&&i<b.cursor&&pitch>=0->aqua
                else->tide
            }
            val y=if(studio)226 else 239
            if(active)panel(x-20,y-23,40,46,foam,11f)
            panel(x-18,y-21,36,42,bg,9f)
            if(pitch>=0)art.shape(this,pitch,x.toFloat(),y.toFloat(),15.6f,
                if(bg!=tide)deep else art.colors[pitch])
            else if(studio)dot(x.toFloat(),y.toFloat(),3f,if(active)deep else 0x8895bbcd.toInt())
            else panel(x-7,y,14,3,foam,2f)
            if(studio){
                for(k in 0..2)panel(x-15,251+9*k,30,6,if(b.note(k,i)>=0)art.players[k] else deep,3f)
                button(20+i,"",x-20,200,40,80,0,0)
            }
        }
        label(if(retry>0)error else message,180,307,17,if(retry>0)gold else foam,body,338)
    }
    private fun Canvas.music(){
        trio()
        score()
        val focus=when{
            b.mode==Band.SHOW&&b.shown>=0->b.score(b.shown)
            b.mode==Band.COPY&&(retry>0||b.mistakes>1)->b.wanted()
            else->-1
        }
        for(j in 0..5){
            val on=lit[b.instrument()*6+j]>0
            art.pad(this,b.instrument(),j,65f+(j%3)*115,362f+(j/3)*87,j==focus,on)
        }
        when(b.mode){
            Band.STUDIO->{
                button(1,"",10,501,87,58,if(b.armed)pink else tide,deep)
                dot(25f,529f,if(b.armed)6.5f+sin(8*clock) else 6f,if(b.armed)deep else pink)
                label(recording,62,535,15,if(b.armed)deep else foam,heavy,58)
                button(2,if(b.playing)"■ Stop" else "▶ Loop",102,501,94,58,aqua,deep,16)
                button(7,"Rest",201,501,69,58,tide,foam)
                button(3,"Undo",275,501,75,58,tide,foam)
                button(5,"★  Patterns",10,568,154,58,gold,deep,17)
                button(4,speeds[b.tempo],169,568,91,58,tide,foam)
                button(6,"Clear",265,568,85,58,tide,foam)
            }
            Band.BOW->{
                button(11,if(b.lesson==8)"Patterns" else "Next  ▶",11,502,165,58,aqua,deep,18)
                button(12,"Add to band",184,502,164,58,gold,deep,17)
                button(10,"Again",11,569,107,57,tide,foam)
                button(5,"Patterns",126,569,107,57,tide,foam)
                button(8,"Studio",241,569,107,57,tide,foam)
                if(flash>0)for(i in 0..20){
                    val x=(i*83)%335+13f
                    art.shape(this,(i+1)%6,x,55f+(i*71+(1.45f-flash)*113)%125,6f+i%4,art.colors[i%6])
                }
            }
            else->{
                button(10,"▶   Show again",11,502,337,58,gold,deep,19)
                button(5,"Patterns",11,569,107,57,tide,foam)
                button(4,speeds[b.tempo],126,569,107,57,tide,foam)
                button(8,"Studio",241,569,107,57,aqua,deep)
            }
        }
    }
    private fun Canvas.book(){
        art.sea(this,clock)
        label("Sea songs",180,48,30,foam,slant)
        for(i in 0..2)art.player(this,i,65f+i*115,115f,clock,false,1f)
        label("Watch the shapes, then play them.",180,185,17,foam)
        for(i in 0..8){
            val x=10+(i%3)*115
            val y=205+i/3*106
            button(28+i,"",x,y,109,97,tide,deep,18,19f)
            val first=Band.SONGS[i][0]-'0'
            art.shape(this,first,x+54f,y+30f,20f,art.colors[first])
            if(wins[i]>0)art.shape(this,1,x+88f,y+18f,12f,if(wins[i]==2)gold else aqua)
            label(Band.NAMES[i],x+54,y+71,15,foam,heavy,99)
            for(j in 0..7){
                val n=Band.SONGS[i][j]-'0'
                panel(x+11+j*11,y+80,8,6,if(n<0)deep else art.colors[n],3f)
            }
        }
        label("Gold for the first try • no time limit",180,548,16,foam)
        button(8,"Studio",26,565,308,61,aqua,deep,21)
    }
    private fun Canvas.overlay(){
        art.sea(this,clock)
        for(i in 0..2)art.player(this,i,65f+i*115,113f,clock,false,.95f)
        if(paused){
            label("Intermission",180,248,30,gold,slant)
            label("Play a note or slide across the pads.",180,285,17,foam)
            label("Choose another friend to layer a part.",180,310,17,foam)
            button(0,"▶   Resume",22,343,316,69,aqua,deep,22)
            button(14,if(audio.effects)"Notes on" else "Notes off",22,432,153,58,tide,foam)
            button(15,if(audio.music)"Music on" else "Music off",185,432,153,58,tide,foam)
            button(8,"Studio",22,511,316,61,tide,foam,18)
        }else{
            val replace=page==Page.IMPORT
            label(if(replace)"Add this song?" else "Clear the loop?",180,257,28,gold,heavy)
            label(if(replace)"Replace the ${names[b.instrument()]} row." else "Remove all three parts.",180,302,19,foam)
            label("You can undo this in the studio.",180,335,17,foam)
            button(if(replace)13 else 9,if(replace)"Add" else "Clear",24,381,312,64,gold,deep,19)
            button(16,"Back",24,465,312,64,tide,foam,19)
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(!paused)advance(dt)
        c.drawColor(deep)
        when{
            paused->c.overlay()
            page==Page.BOOK->c.book()
            page==Page.DECK->c.music()
            else->c.overlay()
        }
        return !paused
    }
}
