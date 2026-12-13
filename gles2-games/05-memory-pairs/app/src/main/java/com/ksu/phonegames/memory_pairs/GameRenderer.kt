package com.ksu.phonegames.memory_pairs

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import com.ksu.phonegames.core.*
import java.util.Random
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MENU, PLAY, PAUSE, RESULT }
    private val art=CardAtlas()
    private val rng=Random()
    @Suppress("DEPRECATION")
    private var b=saved?.getSerializable("deck") as? Board ?: Board(0,0,rng)
    private var page=when {
        saved==null || saved.getBoolean("home")->Page.MENU
        b.finished->Page.RESULT
        else->Page.PAUSE
    }
    private var level=(saved?.getInt("chosen",b.level)?:b.level).coerceIn(0,2)
    private val flip=FloatArray(16){i->if(i<b.deck.size && b.face(i))1f else 0f}
    private val names=arrayOf("Sunlit reef","Kelp forest","Midnight sea")
    private val modes=arrayOf("Reef tour","Practice","Air challenge")
    private val ocean=LinearGradient(0f,0f,0f,640f,0xff126d87.toInt(),0xff051330.toInt(),Shader.TileMode.CLAMP)
    private val navy=0xff082340.toInt()
    private val pale=0xffd4fffa.toInt()
    private val mint=0xff69efca.toInt()
    private val gold=0xffffda78.toInt()
    private val rose=0xffff9689.toInt()
    private val sea=0xff156081.toInt()
    private var status=""
    private var hint=""
    private var wave=0f
    private var refresh=true
    override val measuring get()=page==Page.PLAY
    private fun key(level:Int,mode:Int)= (if(mode==2)"air_" else "best_")+(level+1)
    private fun best(l:Int,m:Int)=prefs.getInt(key(l,m),0).let{if(it>0)"$it turns" else "—"}
    private fun show(p:Page) {
        page=p
        clearButtons()
        refresh=true
        invalidate()
    }
    private fun start(l:Int,m:Int) {
        level=l
        b=Board(l,m,rng)
        flip.fill(0f)
        audio.play(Cue.DIVE)
        show(Page.PLAY)
    }
    override fun save(out:Bundle){
        out.putInt("chosen",level)
        out.putSerializable("deck",b)
        out.putBoolean("home",page==Page.MENU)
    }
    override fun pause(){ if(page==Page.PLAY)show(Page.PAUSE) }
    override fun back():Boolean {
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
            in 0..15->{
                when(b.pick(id)){
                    Board.FIRST->audio.play(Cue.FLIP)
                    Board.HIT->audio.play(Cue.PAIR)
                    Board.MISS->audio.play(Cue.MISS)
                }
                refresh=true
            }
            in 16..18->{level=id-16;audio.play(Cue.FLIP)}
            in 19..21->start(level,id-19)
            22->pause()
            23->show(Page.PLAY)
            24->start(b.level,b.mode)
            25->show(Page.MENU)
            26->start(b.level+1,b.mode)
            27->{audio.effects=!audio.effects;audio.play(Cue.FLIP)}
            28->audio.music=!audio.music
            29->{b.peek();refresh=true}
        }
    }
    private fun finish(){
        if(b.won && b.mode!=1){
            val k=key(b.level,b.mode)
            val old=prefs.getInt(k,0)
            if(old<=0 || b.turns<old)prefs.edit().putInt(k,b.turns).apply()
        }
        Log.i("Reef","stage=${b.level+1} mode=${b.mode} turns=${b.turns} pairs=${b.pairs} won=${b.won}")
        audio.play(if(b.won)Cue.SURFACE else Cue.MISS)
        show(Page.RESULT)
    }
    private fun Canvas.settings(){
        button(27,if(audio.effects)"Sound on" else "Sound off",27,569,148,46,sea,pale)
        button(28,if(audio.music)"Music on" else "Music off",185,569,148,46,sea,pale)
    }
    private fun Canvas.reef(){
        // Keep fronds below the hint, and tune the silhouette to the depth.
        val tint=when(level){0->0xff248894.toInt();1->0xff1f9585.toInt();else->0xff564697.toInt()}
        for(side in -1..1 step 2){
            save()
            translate(if(side<0)360f else 0f,640f)
            scale(side.toFloat(),1f)
            for(i in 0..5){
                val x=6f+15*i
                val height=if(level==1)71f-4*i else 39f+10*(i%3)-i*3
                val bend=4*sin((wave+x)*.046f)
                brush.strokeWidth=4f
                brush.color=tint
                drawLine(x,0f,x+bend,-height,brush)
                for(j in 1..3){
                    val leaf=x+bend*j*.25f
                    val y=-height*j*.25f
                    val off=if(j%2==0)6f else -6f
                    drawLine(leaf,y,leaf+off,y-7,brush)
                }
                dot(x+bend,-height,3f,if(level==0)rose else mint)
                dot(x,0f,11f,0xff143959.toInt())
            }
            restore()
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        brush.shader=ocean
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        wave=(wave+dt.toFloat()*15)%640f
        for(i in 0..27){
            val x=(i*71%360).toFloat()
            val y=640-(i*131+wave)%640f
            dot(x,y,2f+i%6,0x287afaff)
            dot(x-1,y-1,1f,0x88ffffff.toInt())
        }
        if(page==Page.PLAY)reef()
        when(page) {
            Page.MENU->{
                contentDescription="Memory Pairs. "+names[level]
                label("MEMORY PAIRS",180,48,34,pale,heavy)
                for(i in 0..2){
                    val x=180+85*(i-1)
                    save();rotate((i-1)*12f,x.toFloat(),117f)
                    art.card(this,intArrayOf(0,1,5)[i],x,if(i==1)109 else 119)
                    restore()
                }
                label("Find every pair in as few turns as you can.",180,203,16,pale)
                for(i in 0..2)button(16+i,"${4+2*i} pairs",19+109*i,223,104,47,if(i==level)mint else sea,if(i==level)navy else pale)
                label(names[level],180,306,24,gold,heavy)
                label("Best   "+best(level,0)+"     •     Air   "+best(level,2),180,330,15,pale)
                button(19,"Start tour here",27,352,306,52,mint,navy,19)
                button(20,"Practice   •   Peek anytime",27,417,306,50,sea,pale)
                button(21,"Air challenge",27,480,306,48,gold,navy)
                label("Study for 4 seconds. ${3+level} misses end the dive.",180,549,15,pale)
                settings()
            }
            Page.PLAY->{
                val pending=b.second
                val preview=b.preview
                b.tick(dt)
                if(b.finished){finish();return@with true}
                if(pending!=b.second || ceil(preview)!=ceil(b.preview))refresh=true
                label(names[b.level],145,39,23,pale,heavy,248)
                button(22,"Pause",276,9,77,45,navy,pale)
                if(refresh){
                    val turnWord=if(b.turns==1)"turn" else "turns"
                    status="${b.pairs} / ${b.deck.size/2} pairs     •     ${b.turns} $turnWord     •     "+
                        if(b.mode==2)"Air ${b.air()}" else "Streak ${b.streak}"
                    hint=when{
                        b.preview>0->"Remember their places   ${ceil(b.preview).toInt()}"
                        b.second>=0->if(b.found[b.second])"Pair found!" else "Different creatures"
                        b.first>=0->"Find the other "+art.names[b.deck[b.first]]
                        else->"Tap two shells to find a pair"
                    }
                }
                label(status,180,82,17,gold)
                label(modes[b.mode],180,115,15,mint)
                if(b.mode==Board.CHALLENGE){
                    for(i in 0 until 3+b.level){
                        val bx=19f+i*18
                        dot(bx,110f,7f,if(i<b.air())mint else sea)
                        if(i<b.air())dot(bx-2,108f,2f,Color.WHITE)
                    }
                }
                if(b.preview>0){
                    val total=if(b.mode==Board.CHALLENGE)4.0 else 2.5
                    panel(250,108,94,4,navy,2f)
                    panel(250,108,(94*b.preview/total).roundToInt(),4,gold,2f)
                }
                val top=270-b.level*48
                var changed=refresh
                for(i in b.deck.indices){
                    val x=54+i%4*84
                    val y=top+i/4*96
                    val old=flip[i]
                    val d=dt.toFloat()*5.5f
                    val t=if(b.face(i))min(1f,old+d) else max(0f,old-d)
                    flip[i]=t
                    if((old>.5f)!=(t>.5f))changed=true
                    val rim=when{
                        b.found[i]->mint
                        b.second>=0 && b.face(i)->rose
                        b.first==i->gold
                        else->navy
                    }
                    if(!b.face(i) && b.second<0 && t<=.5f)button(i,"",x-41,y-47,82,94,navy,mint)
                    else panel(x-41,y-47,82,94,rim)
                    art.card(this,if(t>.5f)b.deck[i] else 8,x,y,abs(cos(t*PI)).toFloat())
                    if(b.found[i]){
                        dot(x+28f,y+32f,10f,mint)
                        label("✓",x+28,y+37,15,navy)
                    }
                }
                if(changed){
                    contentDescription=status+"|"+b.deck.indices.joinToString(","){
                        if(flip[it]>.5f)art.names[b.deck[it]] else "_"
                    }
                    refresh=false
                }
                if(b.second>=0 && b.found[b.second]){
                    // The two equal cards each release a burst of bubbles.
                    val t=1f-b.wait.toFloat()/.4f
                    repeat(2){k->
                        val card=if(k==0)b.first else b.second
                        for(j in 0..4){
                            val bx=29f+card%4*84+12*j
                            val by=top+card/4*96-16f-t*(32+j%2*19)
                            dot(bx,by,1.5f+(1f-t)*2.6f,mint)
                        }
                    }
                }
                label(hint,180,552,19,if(b.second>=0 && !b.found[b.second])rose else pale,heavy)
                if(b.mode==1){
                    if(b.preview<=0 && b.second<0)button(29,"Peek",104,570,152,47,sea,pale)
                    else label(if(b.preview>0)"Study the reef" else "Peek after this turn",180,599,15,mint)
                }else{
                    panel(62,578,236,33,navy,13f)
                    label(if(b.mode==2)"Each miss costs 1 air" else "Gold pick   •   Green pair",180,600,15,mint)
                }
            }
            Page.PAUSE,Page.RESULT->{
                val paused=page==Page.PAUSE
                val title=when{
                    paused->"Paused"
                    !b.won->"Out of air"
                    b.level==2->"Deep sea cleared"
                    else->"Reef cleared"
                }
                contentDescription=title+" "+b.turns
                label(title,180,87,33,gold,heavy)
                art.card(this,if(paused)8 else if(b.won)4 else 2,180,159)
                label(names[b.level]+"   •   "+modes[b.mode],180,246,18,mint)
                val pairs=if(b.pairs==1)"1 pair" else "${b.pairs} pairs"
                val turns=if(b.turns==1)"1 turn" else "${b.turns} turns"
                label("$pairs in $turns",180,285,24,pale,heavy)
                label(if(!b.won && !paused)"Try practice to study the shells." else
                    "Longest streak ${b.longest}"+if(b.mode==1)"" else "    •    Best "+best(b.level,b.mode),180,316,16,pale)
                if(paused)button(23,"Resume",40,354,280,51,mint,navy)
                else if(b.won && b.level<2)button(26,"Next   •   "+names[b.level+1],40,354,280,51,mint,navy)
                button(24,"Shuffle and retry",40,418,280,51,gold,navy)
                button(25,"Choose board",40,482,280,51,sea,pale)
                settings()
            }
        }
        page==Page.PLAY
    }
}
