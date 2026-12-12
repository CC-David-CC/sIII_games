package com.ksu.phonegames.whistle_woods

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.*
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

@Suppress("DEPRECATION")
internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private val art=ForestArt()
    private val dark=0xff2d493b.toInt()
    private val wood=0xff663b27.toInt()
    private val cream=0xfffff1c9.toInt()
    private val gold=0xffffd255.toInt()
    private val red=0xffb73223.toInt()
    private val leaf=0xffb8e584.toInt()
    private val dx=intArrayOf(0,1,0,-1)
    private val dy=intArrayOf(-1,0,1,0)
    private val stars=arrayOf("","★","★★","★★★")
    private val titles=arrayOf("First whistle","Bunny lane","Fern hollow","Apple hill","Pine brook","Fox creek",
        "Honey bend","Woodland fair","Oak tunnel","Acorn trail","Bear lookout","Sunset ridge")
    private enum class Page { MENU,PLAY,RIDE,PAUSE,END }
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var game=saved?.getSerializable("game") as? Woods ?: Woods(0)
    private val spec get()=game.spec()
    private var ride=saved?.getDouble("ride") ?: -.35
    private var hint=saved?.getInt("hint") ?: -1
    private var finger=-1
    private var pick=-1
    private var from=-1
    private var into=-1
    private var slide=0.0
    private var clock=0.0
    private var shake=0.0
    private var fast=false
    private var route=IntArray(16)
    private val approach=IntArray(16)
    private var count=0
    private var collected=0
    private var dirty=true
    private var loading=false
    private var message=""
    private var total=""
    private val solver by lazy{Woods.Search()}
    private val best=IntArray(12){prefs.getInt("best$it",0)}
    private val scores=IntArray(12){prefs.getInt("stars$it",0)}
    private var include=0
    override val measuring get()=page==Page.RIDE || page==Page.PLAY
    init {
        if(page==Page.PLAY || page==Page.RIDE)page=Page.PAUSE
        if(game.status()>0)prepareRide()
    }
    override fun save(out:Bundle){
        out.putSerializable("game",game)
        out.putString("page",page.name)
        out.putDouble("ride",ride)
        out.putInt("hint",hint)
    }
    private fun show(p:Page){
        clearButtons()
        page=p;dirty=true;pick=-1;finger=-1
        invalidate()
    }
    private fun begin(i:Int){
        game=Woods(i);hint=if(i==0)1 else -1
        slide=0.0;ride=-.35;shake=0.0;fast=false;collected=0
        show(Page.PLAY)
    }
    override fun pause(){
        if(measuring){
            if(slide>0){slide=0.0;if(game.status()>0)prepareRide()}
            show(Page.PAUSE)
        }
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PAUSE->show(if(game.status()>0)Page.RIDE else Page.PLAY)
            Page.END->show(Page.MENU)
            else->pause()
        }
        return true
    }
    private fun cx(k:Int)=72f+72*(k%4)
    private fun cy(k:Int)=190f+72*(k/4)
    private fun tile(x:Float,y:Float)=if(x>=36 && x<324 && y>=154 && y<442)
        (x-36).toInt()/72+4*((y-154).toInt()/72) else -1
    private fun move(k:Int){
        if(slide>0 || page!=Page.PLAY)return
        val gap=Woods.hole(game.board)
        if(game.move(k)){
            from=k;into=gap;slide=.145
            hint=-1;shake=0.0;dirty=true
            audio.play(Cue.MOVE)
        }else{
            shake=.4;dirty=true
            audio.play(Cue.KNOCK)
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{finger=e.getPointerId(0);pick=tile(x,y)}
            MotionEvent.ACTION_CANCEL->{pick=-1;finger=-1}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                val k=tile(x,y)
                if(pick>=0 && (k==pick || k==Woods.hole(game.board)))move(pick)
                finger=-1;pick=-1
            }
        }
    }
    private fun suggest(){
        if(hint>=0 || loading || slide>0)return
        val source=game
        val board=source.board
        loading=true;dirty=true
        Thread({
            val answer=solver.hint(source.spec(),board)
            post{
                loading=false;dirty=true
                if(page==Page.PLAY && source===game && game.board==board && answer>=0){
                    hint=answer;game.hints++;audio.play(Cue.TIP)
                }
                invalidate()
            }
        },"ForestHint").start()
    }
    private fun prepareRide(){
        count=spec.trace(game.board,route)
        collected=0
        for(k in 0 until count)if(ride>=k+.5 && spec.animalMask and (1 shl route[k])!=0)collected++
    }
    private fun score()=if(game.moves()==spec.par && game.hints==0)3 else if(game.hints==0)2 else 1
    private fun finish(){
        val i=game.level
        scores[i]=max(scores[i],score())
        if(best[i]==0 || best[i]>game.moves())best[i]=game.moves()
        prefs.edit().putInt("stars$i",scores[i]).putInt("best$i",best[i]).apply()
        Log.i("Forest","stage=${i+1} moves=${game.moves()} hints=${game.hints} passengers=$collected stars=${score()}")
        audio.play(Cue.FINISH)
        show(Page.END)
    }
    override fun activate(id:Int){
        when(id){
            in 10..21->begin(id-10)
            1->begin(scores.indexOfFirst{it==0}.coerceAtLeast(0))
            2->pause()
            3->back()
            4->begin(game.level)
            5->show(Page.MENU)
            6->if(slide<=0 && game.back()){
                hint=if(game.level==0)1 else -1
                audio.play(Cue.MOVE);dirty=true
            }
            7->suggest()
            8->if(game.level==11)show(Page.MENU)else begin(game.level+1)
            9->{fast=!fast;dirty=true}
            23->{audio.effects=!audio.effects;audio.play(Cue.HELLO)}
            24->audio.music=!audio.music
        }
    }
    private fun update(dt:Double){
        if(page!=Page.PAUSE)clock+=dt
        if(page==Page.PLAY){
            if(shake>0){shake-=dt;if(shake<=0)dirty=true}
            if(slide>0){
                slide=max(0.0,slide-dt)
                if(slide==0.0 && game.status()>0){
                    prepareRide()
                    audio.play(Cue.WHISTLE)
                    show(Page.RIDE)
                }
            }
        }else if(page==Page.RIDE){
            val old=ride
            ride+=dt*if(fast)4.0 else 1.83
            for(k in 0 until count){
                val pos=k+.5
                if(old<pos && ride>=pos && spec.animalMask and (1 shl route[k])!=0){
                    collected++
                    audio.play(Cue.HELLO);dirty=true
                }
            }
            if(ride>=count+.4)finish()
        }
    }
    private fun refresh(){
        val q=game.status()
        total="Moves ${game.moves()}  •  Par ${spec.par}"
        if(page==Page.PLAY){
            approach.fill(-1)
            spec.trace(game.board,approach)
        }
        message=when{
            page==Page.RIDE->"All aboard!   $collected / ${spec.animals.size}"
            shake>0->"Slide a loose tile into the gap"
            hint>=0->"Tap the glowing track"
            loading->"Finding a track…"
            q<0->"Don't leave a friend behind!"
            game.level<3->"Join the train to the little station"
            else->"Follow the lights to the broken track"
        }
        contentDescription=when(page){
            Page.MENU->"Whistle Woods"
            Page.PAUSE->"Paused"
            Page.PLAY->"Route ${game.level+1}  ${game.moves()} moves  $message"
            Page.RIDE->"Riding $collected"
            Page.END->"Arrived ${game.level+1}  $collected friends  ${score()} stars"
        }
        include=spec.animalMask
        if(page==Page.RIDE || page==Page.END)for(j in 0 until count)
            if(ride>=j+.5)include=include and (1 shl route[j]).inv()
        dirty=false
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        update(dt)
        if(dirty)refresh()
        art.view(this)
        if(page==Page.MENU)menu()else{
            field()
            if(page==Page.PAUSE || page==Page.END)overlay()else controls()
        }
        page!=Page.PAUSE && page!=Page.END
    }
    private fun Canvas.sounds(y:Int){
        button(23,if(audio.effects)"Sound on" else "Sound off",17,y,158,48,dark,cream)
        button(24,if(audio.music)"Music on" else "Music off",185,y,158,48,dark,cream)
    }
    private fun Canvas.menu(){
        art.parade(this,clock)
        label("Whistle Woods",180,59,38,dark,heavy)
        label("Slide the tracks and pick up your friends",180,89,16,dark)
        panel(0,222,360,418,wood,0f)
        val next=scores.indexOfFirst{it==0}.coerceAtLeast(0)+1
        button(1,"▶   Play   $next",24,242,312,76,gold,wood,26,25f)
        for(k in scores.indices){
            val x=15+k%4*84
            val y=334+k/4*74
            button(10+k,"",x,y,78,67,if(scores[k]>0)leaf else cream,wood)
            label((k+1).toString(),x+39,y+32,22,wood,heavy)
            label(if(scores[k]>0)stars[scores[k]] else "•",x+39,y+55,17,red)
        }
        sounds(571)
    }
    private fun Canvas.field(){
        panel(13,9,334,62,cream,18f)
        label(titles[game.level],124,48,22,wood,heavy,211)
        panel(107,86,146,45,cream,19f)
        label(total,180,115,16,dark,heavy)
        panel(30,148,300,302,wood,12f)
        val gap=Woods.hole(game.board)
        for(k in 0..15){
            val item=if(slide>0 && k==into)0 else Woods.kind(game.board,k)
            art.drawTile(this,cx(k),cy(k),item,spec.fixed and (1 shl k)!=0,k)
        }
        if(slide>0){
            val u=(slide/.145).toFloat()
            art.drawTile(this,cx(into)+(cx(from)-cx(into))*u,cy(into)+(cy(from)-cy(into))*u,
                Woods.kind(game.board,into),false,into)
        }
        if(page==Page.PLAY && slide<=0)lanterns()
        for(j in spec.animals.indices){
            val k=spec.animals[j]
            if(include and (1 shl k)!=0){
                val x=cx(k)+13
                val y=cy(k)-16+sin(clock*3+j).toFloat()*2
                dot(x,y,18f,dark)
                art.pet(this,x,y,j,.76f)
            }
        }
        art.station(this,343f,cy(spec.goal))
        if(page==Page.RIDE || page==Page.END)train()else art.engine(this,17f,cy(spec.start),0f,clock,.63f)
        if(page==Page.PLAY && slide<=0){
            val mark=when{
                hint>=0->hint
                pick>=0 && spec.movable(game.board,pick)->pick
                else->gap
            }
            brush.style=Paint.Style.STROKE;brush.strokeWidth=4f
            panel(cx(mark).toInt()-33,cy(mark).toInt()-33,66,66,if(shake>0)red else gold)
            brush.style=Paint.Style.FILL
            if(hint>=0){
                val x=cx(hint)
                val y=cy(hint)
                val vx=(cx(gap)-x)/72
                val vy=(cy(gap)-y)/72
                val offset=30f+6*sin(clock*5).toFloat()
                save();translate(x+vx*offset,y+vy*offset)
                dot(0f,0f,20f,red)
                rotate(atan2(vy,vx)*180f/PI.toFloat())
                brush.color=cream;brush.strokeWidth=5f
                drawLine(-11f,0f,11f,0f,brush)
                drawLine(2f,-9f,11f,0f,brush)
                drawLine(2f,9f,11f,0f,brush)
                restore()
            }
        }
    }
    private fun Canvas.lanterns(){
        // Mark only the track the locomotive can actually reach. Quarter arcs
        // use the same centerline as the moving engine.
        for(j in approach.indices){
            val k=approach[j]
            if(k<0)break
            val entry=if(j==0)3 else Woods.DELTA.indexOf(approach[j-1]-k)
            val exit=Integer.numberOfTrailingZeros(Woods.MASK[Woods.kind(game.board,k)] xor (1 shl entry))
            val end=j==approach.lastIndex || approach[j+1]<0
            for(q in 1..3){
                val u=q*.25
                val straight=entry==(exit xor 2)
                val a=if(straight)u*2-1 else 1-cos(u*PI*.5)
                val b=if(straight)0.0 else 1-sin(u*PI*.5)
                val x=cx(k)+36*(a*dx[exit]+b*dx[entry]).toFloat()
                val y=cy(k)+36*(a*dy[exit]+b*dy[entry]).toFloat()
                val r=if(end&&q==3)5f+sin(clock*5).toFloat() else 2.65f
                dot(x,y,r+1f,dark);dot(x,y,r,gold)
            }
        }
    }
    private fun Canvas.train(){
        // Centerline uses the exact same quarter circles as the rail art.
        val j=floor(ride).toInt().coerceIn(0,count-1)
        val k=route[j]
        val entry=if(j==0)3 else Woods.DELTA.indexOf(route[j-1]-k)
        val exit=if(j==count-1)1 else Woods.DELTA.indexOf(route[j+1]-k)
        val t=(ride-j).coerceIn(0.0,1.0)
        var x=cx(k)
        var y=cy(k)
        var angle=0f
        if(ride<0){x=36f+ride.toFloat()*54}
        else if(ride>count){x=324f+(ride-count).toFloat()*48}
        else if(entry==(exit xor 2)){
            x+=dx[exit]*72*(t-.5).toFloat();y+=dy[exit]*72*(t-.5).toFloat()
            angle=(exit-1)*90f
        }else{
            val a=sin(t*PI/2).toFloat()
            val b=cos(t*PI/2).toFloat()
            x+=36*(dx[entry]*(1-a)+dx[exit]*(1-b))
            y+=36*(dy[entry]*(1-a)+dy[exit]*(1-b))
            angle=atan2(dy[exit]*a-dy[entry]*b,dx[exit]*a-dx[entry]*b)*180f/PI.toFloat()
        }
        art.engine(this,x,y,angle,clock,.87f)
    }
    private fun Canvas.controls(){
        button(2,"Ⅱ",283,14,56,51,dark,cream,20)
        panel(12,465,336,151,cream,19f)
        label(message,180,499,17,wood,heavy,314)
        if(page==Page.RIDE){
            for(pos in spec.animals.indices){
                val tile=spec.animals[pos]
                if(include and (1 shl tile)==0){
                    val u=((ride-route.indexOf(tile)-.5)/.82).toFloat().coerceIn(0f,1f)
                    val v=1f-u
                    val x=(cx(tile)+13)*v+(47f+pos*47)*u
                    val y=(cy(tile)-16)*v+558f*u-70f*u*v
                    art.pet(this,x,y,pos,.76f+.24f*u)
                }
            }
            button(9,if(fast)"1×" else "2×",198,518,132,73,gold,wood,21)
        }else{
            button(6,"↶  Undo",24,519,148,73,if(game.moves()==0)leaf else dark,if(game.moves()==0)wood else cream,19)
            button(7,"★  Hint",187,519,148,73,gold,wood,19)
        }
    }
    private fun Canvas.overlay(){
        panel(0,0,360,640,0x82071411.toInt(),0f)
        val paused=page==Page.PAUSE
        panel(15,87,330,464,cream,27f)
        for(j in spec.animals.indices)art.pet(this,180f+66*(j-(spec.animals.size-1)*.5f),126f,j,1.36f)
        label(if(paused)"Tea break" else "All aboard!",180,204,32,dark,heavy)
        label(if(paused)"Move the track into the gap." else stars[score()],180,245,if(paused)17 else 32,red,heavy)
        label(if(paused)"Bolted tracks stay put." else "Best ${best[game.level]} moves   •   Goal ${spec.par}",180,274,16,wood)
        button(if(paused)3 else 8,if(paused)"▶   Resume" else if(game.level==11)"Back to the woods" else "Next train   ▶",28,300,304,68,gold,wood,21)
        if(!paused && game.level==11){
            button(4,"Restart",28,385,304,58,dark,cream)
        }else{
            button(4,"Restart",28,385,146,58,dark,cream)
            button(5,"Routes",186,385,146,58,dark,cream)
        }
        sounds(472)
    }
}
