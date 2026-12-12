package com.ksu.phonegames.sliding_picture

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import java.util.Random
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSE,RESULT}
    private val table=context.assets.open("steps.bin").use{it.readBytes()}
    private val art=PictureAtlas(resources)
    private val rng=Random()
    @Suppress("DEPRECATION")
    private var board=saved?.getSerializable("tray") as? Tray ?: Tray(0,0,table,rng)
    private var level=(saved?.getInt("level")?:prefs.getInt("recent",0)).coerceIn(0,2)
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val names=arrayOf("Blossom Valley","Aurora Express","Saffron Bay")
    private val ink=0xff153535.toInt()
    private val teal=0xff147473.toInt()
    private val cream=0xfffff4d9.toInt()
    private val paper=0xffe8d8b8.toInt()
    private val rust=0xffb64027.toInt()
    private val gold=0xffffd65c.toInt()
    private val frames=intArrayOf(0xff875546.toInt(),0xff28506c.toInt(),0xff994724.toInt())
    private val labels=Array(9){(it+1).toString()}
    private var numbers=prefs.getBoolean("numbers",false)
    private var preview=-1
    private var slide=0f
    private var moving=-1
    private var bad=-1
    private var warning=0f
    private var text=""
    private var tip=""
    private var refresh=true
    private val lesson get()=board.mode==Tray.LESSON
    private val practice get()=board.mode==Tray.PRACTICE
    private fun best(l:Int)=prefs.getInt("tour_$l",0)
    private fun show(p:Page){
        page=p
        preview=-1
        clearButtons()
        refresh=true
        invalidate()
    }
    private fun start(l:Int,m:Int){
        level=l
        board=Tray(l,m,table,rng)
        if(m==Tray.TOUR)prefs.edit().putInt("recent",l).apply()
        warning=0f
        slide=0f
        show(Page.PLAY)
        audio.play(Cue.REVEAL)
    }
    private fun finish(){
        if(board.mode==Tray.TOUR && !board.assisted && (best(level)==0 || board.moves<best(level)))
            prefs.edit().putInt("tour_$level",board.moves).apply()
        Log.i("Gallery","stage=${level+1} mode=${board.mode} moves=${board.moves} par=${board.par} hint=${board.assisted}")
        audio.play(Cue.SOLVE)
        show(Page.RESULT)
    }
    override fun save(out:Bundle){
        out.putSerializable("tray",board)
        out.putString("page",page.name)
        out.putInt("level",level)
    }
    override fun pause(){
        if(page==Page.PLAY){
            slide=0f
            if(board.solved())finish() else show(Page.PAUSE)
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
    override fun activate(id:Int){
        when(id){
            in 0..8->{
                if(slide>0 || preview>=0)return
                moving=board.gap
                if(board.slide(id)){
                    audio.play(Cue.TILE)
                    slide=.165f
                    warning=0f
                }else{
                    bad=id
                    warning=.52f
                    audio.play(Cue.DENY)
                }
            }
            in 10..12->{level=id-10;audio.play(Cue.TILE)}
            13->start(level,Tray.TOUR)
            14->start(level,Tray.LESSON)
            15->start(level,Tray.PRACTICE)
            16->pause()
            17->show(Page.PLAY)
            18->start(level,board.mode)
            19->show(Page.MENU)
            20->start(level+1,Tray.TOUR)
            21->if(slide<=0 && preview<0){
                board.suggest(table)
                audio.play(Cue.HINT)
                warning=0f
            }
            22->{numbers=!numbers;prefs.edit().putBoolean("numbers",numbers).apply()}
            23->{audio.effects=!audio.effects;audio.play(Cue.TILE)}
            24->audio.music=!audio.music
        }
        refresh=true
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(slide<=0 && x in 13f..154f && y in 554f..611f){
                preview=e.getPointerId(0)
                audio.play(Cue.REVEAL)
                clearButtons()
            }
            MotionEvent.ACTION_CANCEL->preview=-1
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==preview)preview=-1
        }
        refresh=true
    }
    private fun Canvas.settings(){
        button(23,if(audio.effects)"Sound on" else "Sound off",17,568,158,48,paper,ink)
        button(24,if(audio.music)"Music on" else "Music off",185,568,158,48,paper,ink)
    }
    private fun Canvas.home(){
        contentDescription="Sliding Picture. "+names[level]
        label("SLIDING PICTURE",180,51,32,ink,heavy)
        label("Tap a tile beside the gap to slide it.",180,82,17,teal)
        for(i in 0..2){
            val x=12+i*113
            button(10+i,"",x,108,110,141,if(level==i)teal else paper,ink)
            art.draw(this,i,x+5f,113f,100)
            label("Par ${10+i*8}",x+55,237,16,if(level==i)cream else ink)
        }
        label(names[level],180,295,26,ink,heavy)
        label(if(best(level)>0)"Best   ${best(level)} moves" else "New picture   •   ${10+8*level} moves to par",180,324,16,teal)
        button(13,"Play picture ${level+1}",17,353,326,55,teal,cream,19)
        button(14,"Learn in one slide",17,419,326,50,ink,cream)
        button(15,"Practice shuffle   •   Par ${4+4*level}",17,480,326,50,paper,ink)
        val old=prefs.getInt("best",0)
        if(old>0)label("Previous edition   •   Best ${old} moves",180,554,14,rust)
        settings()
    }
    private fun tx(p:Int)=18+p%3*108
    private fun ty(p:Int)=137+p/3*108
    private fun Canvas.tile(id:Int,x:Float,y:Float){
        art.draw(this,level,x+2,y+2,104,id)
        if(numbers){
            dot(x+17,y+17,12f,ink)
            label(labels[id],x.toInt()+17,y.toInt()+22,15,cream)
        }
    }
    private fun Canvas.mount(x:Int,y:Int,width:Int){
        panel(x,y+4,width,width,0x40153535,7f)
        panel(x,y,width,width,frames[level],7f)
        for(a in 0..1)for(b in 0..1){
            val left=x+a*(width-21)
            val top=y+b*(width-21)
            panel(left,top+16*b,21,5,gold,1f)
            panel(left+16*a,top,5,21,gold,1f)
            dot(left+2.5f+16*a,top+2.5f+16*b,1.25f,ink)
        }
    }
    private fun moves()=if(board.moves==1)"1 move" else "${board.moves} moves"
    private var pulse=0f
    private fun Canvas.tray(dt:Float){
        // A saved task can have already committed its winning move mid-animation.
        if(slide<=0 && board.solved()){finish();return}
        pulse=(pulse+dt*3)%6.283f
        if(warning>0){
            warning-=dt
            if(warning<=0)refresh=true
        }
        if(slide>0){
            slide-=dt
            if(slide<=0){
                refresh=true
                if(board.solved()){finish();return}
            }
        }
        if(refresh){
            text="${moves()}    •    Par ${board.par}"+when{
                board.assisted->"    •    Assisted"
                practice->"    •    Practice"
                else->""
            }
            tip=when{
                preview>=0->"Release to return to your tray"
                warning>0->"Choose a neighbor of the empty space"
                board.hint>=0->"Tap the gold tile"
                lesson->"Tap the bottom right tile"
                else->"Tap a tile beside the gap"
            }
            contentDescription=when{
                preview>=0->"Preview "+names[level]
                else->text+"|"+tip+if(numbers)"|"+board.tiles.joinToString(""){if(it==8)"_" else labels[it]} else ""
            }
            refresh=false
        }
        label(names[level],144,42,23,ink,heavy,254)
        button(16,"Pause",277,11,75,47,paper,ink)
        label(text,180,92,18,teal)
        mount(12,131,336)
        if(preview>=0){
            art.draw(this,level,18f,137f,324)
        }else{
            for(i in 0..8){
                val x=tx(i)
                val y=ty(i)
                val hint=board.hint==i || lesson && i==8
                val rim=when{
                    warning>0 && i==bad->rust
                    hint->gold
                    else->ink
                }
                if(slide<=0)button(i,"",x,y,108,108,rim,teal,r=1f)
                val id=board.tiles[i]
                if(id==8){
                    panel(x+2,y+2,104,104,ink,1f)
                    dot(x+54f,y+54f,7+2*sin(pulse),teal)
                    if(slide<=0){
                        // Only display an arrow where a real adjacent tile can enter.
                        for(k in 0..8)if(Tray.near(i,k)){
                            save()
                            translate(x+54f,y+54f)
                            rotate(when(k-i){1->0f;-1->180f;3->90f;else->-90f})
                            val u=27f+2f*sin(pulse)
                            brush.color=if(board.hint==k || lesson && k==8)gold else 0xff88cbaf.toInt()
                            brush.strokeWidth=3.6f
                            drawLine(u+8,-8f,u,1f,brush)
                            drawLine(u+8,8f,u,-1f,brush)
                            restore()
                        }
                    }
                }else if(slide<=0 || moving!=i){
                    tile(id,x.toFloat(),y.toFloat())
                    if(hint || warning>0 && bad==i){
                        val color=if(hint)gold else rust
                        panel(x+6,y+6,96,5,color)
                        panel(x+6,y+97,96,5,color)
                        panel(x+6,y+6,5,96,color)
                        panel(x+97,y+6,5,96,color)
                    }
                }
            }
            if(slide>0){
                val t=slide/.165f
                val f=t*t*(3-2*t)
                tile(board.tiles[moving],tx(moving)+(tx(board.gap)-tx(moving))*f,
                    ty(moving)+(ty(board.gap)-ty(moving))*f)
            }
        }
        label(tip,180,505,18,if(warning>0)rust else ink,heavy)
        label("Using a hint makes this an assisted solve.",180,531,14,teal)
        panel(13,554,141,57,if(preview>=0)rust else teal)
        label("Hold preview",84,588,17,cream)
        if(preview<0 && slide<=0){
            button(21,"Hint",162,554,69,57,paper,ink)
            button(22,if(numbers)"Hide 123" else "Show 123",238,554,109,57,paper,ink)
        }
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        val title=when{
            paused->"Paused"
            lesson->"Ready to play"
            board.moves==board.par->"Perfect route"
            else->"Picture restored"
        }
        contentDescription=title+"|"+board.moves
        label(title,180,43,28,ink,heavy)
        if(!paused){
            mount(42,57,276)
            art.draw(this,level,48f,63f,264)
        }else{
            label(names[level],180,155,24,teal,heavy)
            label("Return to the same tray.",180,201,17,ink)
        }
        label("${moves()}   •   Par ${board.par}",180,365,20,ink,heavy)
        label(when{
            board.assisted->"Assisted solve"
            lesson && !paused->"That’s how to slide. Try a full picture!"
            practice->"Practice   •   No record saved"
            best(level)>0->"Personal best   ${best(level)} moves"
            else->"Match the picture in as few slides as possible."
        },180,392,16,teal)
        when{
            paused->button(17,"Resume",20,413,320,50,teal,cream)
            lesson || practice->button(13,"Play "+names[level],20,413,320,50,teal,cream)
            level<2->button(20,"Next   •   "+names[level+1],20,413,320,50,teal,cream)
            else->button(15,"Practice shuffle",20,413,320,50,teal,cream)
        }
        button(18,if(practice)"Shuffle" else "Restart",20,476,155,51,ink,cream)
        button(19,"Gallery",185,476,155,51,ink,cream)
        settings()
    }
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(cream)
        when(page){
            Page.MENU->home()
            Page.PLAY->{tray(dt.toFloat());if(page==Page.RESULT)report()}
            else->report()
        }
        page==Page.PLAY
    }
}
