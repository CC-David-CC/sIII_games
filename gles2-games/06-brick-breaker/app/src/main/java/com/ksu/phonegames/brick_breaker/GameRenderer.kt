package com.ksu.phonegames.brick_breaker

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSE,RESULT}
    @Suppress("DEPRECATION")
    private var w=saved?.getSerializable("wall") as? Wall ?: Wall(0,false)
    private var page=when(saved?.getString("page")){
        "PAUSE","PLAY"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private var level=(saved?.getInt("level")?:prefs.getInt("level",0)).coerceIn(0,4)
    private val names=arrayOf("First light","Switchback","The vault","Twin towers","Crown")
    private val hues=intArrayOf(0xffa087ff.toInt(),0xffff709e.toInt(),0xffffba55.toInt(),0xff57ead9.toInt())
    private val gold=hues[2]
    private val aqua=hues[3]
    private val dark=0xff080f26.toInt()
    private val blue=0xff253861.toInt()
    private val ice=0xffe2f6ff.toInt()
    private val sky=LinearGradient(0f,0f,190f,640f,0xff251948.toInt(),dark,Shader.TileMode.CLAMP)
    private val tiles=Bitmap.createBitmap(720,252,Bitmap.Config.ARGB_8888)
    private val target=Rect(0,115,360,241)
    private val dust=FloatArray(32){1f}
    private val pathX=FloatArray(6)
    private val pathY=FloatArray(6)
    private var pathCount=0
    private var finger=-1
    private var initial=0.0
    private var down=0f
    private var moved=false
    private var readout=""
    private var update=true
    private var cue=-2
    private var flash=0f
    private var message=""
    private var stamp=0f
    private var preview=Wall(level,false)
    override val measuring get()=page==Page.PLAY && w.state==Wall.LIVE
    private fun best(i:Int)=prefs.getInt("wall_$i",0)
    private fun show(p:Page){
        finger=-1
        pathCount=0
        clearButtons()
        page=p
        update=true
        invalidate()
    }
    private fun start(i:Int,practice:Boolean){
        level=i
        w=Wall(i,practice)
        if(!practice)prefs.edit().putInt("level",i).apply()
        dust.fill(1f)
        stamp=0f
        flash=0f
        redraw()
        show(Page.PLAY)
    }
    private fun menu(){
        preview=Wall(level,false)
        show(Page.MENU)
    }
    override fun save(out:Bundle){
        out.putSerializable("wall",w)
        out.putString("page",page.name)
        out.putInt("level",level)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.RESULT->menu()
            else->return false
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            in 0..4->{level=id;preview=Wall(level,false);audio.play(Cue.RETURN_HIT)}
            5,6->start(level,id==6)
            7->pause()
            8->show(Page.PLAY)
            9->start(level,w.practice)
            10->menu()
            11->start(level+1,w.practice)
            12->{audio.effects=!audio.effects;audio.play(Cue.SMASH)}
            13->audio.music=!audio.music
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->if(finger<0 && y>=72){
                finger=e.getPointerId(e.actionIndex)
                down=x
                initial=w.paddle
                moved=false
                if(w.state==Wall.LIVE)w.drag(x.toDouble())
            }
            MotionEvent.ACTION_MOVE->{
                val index=e.findPointerIndex(finger)
                if(index>=0){
                    val px=e.getX(index)*360/width
                    if(abs(down-px)>9)moved=true
                    if(moved || w.state==Wall.LIVE)w.drag(px.toDouble())
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                if(w.state==Wall.LIVE || moved)w.drag(x.toDouble())
                if(!moved && abs(down-x)<10 && y>=72 && w.state==Wall.SERVE)w.launch()
                finger=-1
                update=true
            }
            MotionEvent.ACTION_CANCEL->{
                if(finger>=0 && w.state==Wall.SERVE)w.drag(initial)
                finger=-1
            }
        }
    }
    private fun redraw(){
        tiles.eraseColor(Color.TRANSPARENT)
        with(Canvas(tiles)){
            scale(2f,2f)
            translate(0f,-115f)
            for(i in 0..31)if(w.alive[i]){
                val x=Wall.cx(i)-19
                val y=Wall.cy(i)-11
                val hue=hues[(i/8+w.stage)%4]
                panel(x,y,38,22,hue,1f)
                panel(x+2,y+2,34,18,0x48080832,1f)
                panel(x+3,y+3,32,12,hue,2f)
                panel(x+2,y+1,34,2,0xb0ffffff.toInt())
                panel(x+5,y+5,10,2,0x75ffffff)
                panel(x+3,y+17,32,2,0x4cffffff)
                // Each hue has a different embossed edge, readable without color.
                repeat(1+(i/8+w.stage)%4){j->
                    panel(x+30-4*j,y+9,2,5,0x8824204f.toInt(),1f)
                }
            }
        }
    }
    private fun step(dt:Double){
        flash-=dt.toFloat()
        stamp-=dt.toFloat()
        for(i in dust.indices)dust[i]+=dt.toFloat()
        if(w.state==Wall.LIVE){
            for(i in min(5,pathCount) downTo 1){
                pathX[i]=pathX[i-1]
                pathY[i]=pathY[i-1]
            }
            pathX[0]=w.x.toFloat()
            pathY[0]=w.y.toFloat()
            pathCount=min(6,pathCount+1)
        }else pathCount=0
        w.step(dt)
        val ev=w.events
        if(ev==0)return
        update=true
        if(ev and Wall.LAUNCH!=0)audio.play(Cue.SERVE)
        if(ev and Wall.RETURN!=0){
            audio.play(Cue.RETURN_HIT)
            flash=.24f
            if(w.charged){message="Charged!";stamp=.44f}
        }
        if(ev and Wall.HIT!=0){
            val burst=ev and Wall.BURST!=0
            audio.play(if(burst)Cue.BLAST else Cue.SMASH)
            for(i in 0..31)if(w.broken and (1 shl i)!=0)dust[i]=0f
            val evTiles=w.broken
            if(burst || w.combo>=2){
                message=when{
                    burst && Integer.bitCount(evTiles)>1 -> "Pulse blast   •   ${Integer.bitCount(evTiles)} tiles"
                    burst -> "Pulse blast"
                    else -> "${w.combo} in a row!"
                }
                stamp=.54f
            }
            w.broken=0
            redraw()
        }
        if(ev and Wall.FALL!=0){
            audio.play(Cue.FALL)
            finger=-1
            message="Missed the paddle"
            stamp=1.2f
        }
        w.events=0
        if(w.state>=Wall.WON){
            if(w.state==Wall.WON){
                audio.play(Cue.CLEAR)
                if(!w.practice && w.score>best(level))prefs.edit().putInt("wall_$level",w.score).apply()
            }
            Log.i("Prism","stage=${level+1} practice=${w.practice} left=${w.left} lives=${w.lives} returns=${w.returns} points=${w.score}")
            show(Page.RESULT)
        }
    }
    private fun Canvas.settings(){
        button(12,if(audio.effects)"Sound on" else "Sound off",20,567,154,48,blue,ice)
        button(13,if(audio.music)"Music on" else "Music off",186,567,154,48,blue,ice)
    }
    private fun Canvas.home(){
        contentDescription="Brick Breaker "+names[level]
        label("BRICK BREAKER",180,57,35,ice,slant)
        for(i in 0..31)if(preview.alive[i]){
            val x=49+i%8*33
            val y=86+i/8*19
            panel(x,y,30,16,hues[(i/8+level)%4],3f)
            panel(x+2,y+2,26,3,0x85ffffff.toInt())
        }
        label(names[level],180,201,24,aqua,heavy)
        label("Best  ${best(level)} pts    •    3 lives",180,228,16,ice)
        for(i in 0..4)button(i,(i+1).toString(),17+66*i,250,62,52,if(level==i)gold else blue,if(level==i)dark else ice,21)
        label("Tap to serve. Drag below the paddle.",180,340,17,ice)
        label("Catch in the gold zone to blast nearby tiles.",180,366,16,gold)
        button(5,"Play wall ${level+1}",20,399,320,59,aqua,dark,20)
        button(6,"Practice   •   Slower, unlimited lives",20,473,320,54,blue,ice)
        settings()
    }
    private fun tiles()=if(w.left==1)"1 tile" else "${w.left} tiles"
    private fun Canvas.field(){
        if(update){
            val supply=when {
                w.practice->"Practice"
                w.lives==1->"1 life"
                else->"${w.lives} lives"
            }
            readout="${tiles()}     ${w.score} pts     $supply"
        }
        label(names[level],139,31,22,ice,heavy)
        label(readout,139,57,16,aqua)
        button(7,"Pause",275,10,78,48,blue,ice)
        panel(2,72,356,4,blue)
        panel(2,72,4,470,blue)
        panel(354,72,4,470,blue)
        drawBitmap(tiles,null,target,null)
        for(i in 0..31){
            val t=dust[i]
            if(t>.36f)continue
            for(j in -2..2){
                val x=Wall.cx(i)+j*t*57
                val y=Wall.cy(i)-t*(135-abs(j)*30)+t*t*370
                dot(x,y,4f-10*t,hues[(i/8+w.stage)%4])
            }
        }
        val px=w.paddle.roundToInt()
        val x=w.x.roundToInt()
        val y=w.y.roundToInt()
        val land=w.landing().roundToInt()
        if(land!=cue || update){
            cue=land
            contentDescription=readout+"|"+when{
                w.state==Wall.SERVE->"Serve"
                land>=0->"Catch $land"
                else->"In flight"
            }
            update=false
        }
        if(land>=0){
            val charge=abs(w.landing()-w.paddle)<=w.half*.30
            val color=if(charge)gold else aqua
            for(i in 0..2)panel(land-10+i*3,481+i*5,20-i*6,3,color)
            panel(land-2,531,4,13,color)
            if(charge)panel(px-14,531,28,3,gold)
        }
        if(w.state==Wall.SERVE){
            val i=w.target()
            val tx=Wall.cx(i)
            val ty=Wall.cy(i)
            for(side in -1..1 step 2){
                panel(tx+side*21-1,ty-11,2,22,ice,1f)
                panel(tx-19,ty+side*13-1,38,2,ice,1f)
            }
            for(j in 0..22){
                val t=j/24f
                dot(x+(Wall.cx(i)-x)*t,y+(Wall.cy(i)-y)*t,1.9f,0x90ffffff.toInt())
            }
            panel(59,335,242,63,dark)
            label(if(stamp>0)message else "Tap to serve",180,361,20,gold,heavy)
            label("Drag to aim, then tap to launch",180,386,15,ice)
        }else if(stamp>0)label(message,180,106,18,gold,heavy)
        panel(px-w.half,510,w.half*2,15,if(flash>0)ice else aqua,3f)
        panel(px-w.half+4,515,w.half*2-8,8,blue,2f)
        panel(px-w.half*3/10,510,w.half*6/10,15,gold,2f)
        panel(px-9,513,18,3,ice)
        if(w.state==Wall.LIVE){
            for(i in pathCount-1 downTo 0)dot(pathX[i],pathY[i],5.5f-i*.8f,
                if(w.charged)0x88ffca59.toInt() else 0x55aaffff)
            if(w.charged)dot(x.toFloat(),y.toFloat(),11f,0x44ffbc38)
        }
        panel(x-6,y-6,12,12,if(w.charged)gold else ice,0f)
        panel(x-3,y-3,6,6,if(w.charged)hues[1] else hues[0],1f)
        panel(8,551,344,79,blue)
        panel(px-20,560,40,4,aqua)
        label(if(w.left<=3)"Final tiles   •   Assisted aim" else "Drag here   •   Follow the arrow",180,593,17,ice,heavy)
        label("Gold catches charge your next hit",180,617,14,gold)
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        val won=w.state==Wall.WON
        val title=if(paused)"Paused" else if(won)"Wall cleared" else "Out of lives"
        contentDescription=title+"|"+w.left
        label(names[level],180,92,22,aqua)
        label(title,180,165,36,ice,heavy)
        label("${w.score} pts",180,225,29,gold,heavy)
        val returns=if(w.returns==1)"1 return" else "${w.returns} returns"
        label("$returns   •   ${tiles()} left",180,261,18,ice)
        label(if(w.practice)"Practice   •   Unranked" else "Best clear   ${best(level)} pts",180,300,16,aqua)
        if(paused)button(8,"Resume",34,346,292,51,aqua,dark)
        else if(won && level<4)button(11,"Next   •   "+names[level+1],34,346,292,51,aqua,dark)
        else if(!won)button(6,"Slow practice",34,346,292,51,aqua,dark)
        button(9,"Retry wall",34,410,292,51,gold,dark)
        button(10,"Choose wall",34,474,292,51,blue,ice)
        settings()
    }
    init{redraw()}
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==Page.PLAY)step(dt)
        brush.shader=sky
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 1..63)dot((i*67%360).toFloat(),(i*i*43%640).toFloat(),i%3*.45f+.45f,0x487adfff)
        when(page){
            Page.MENU->home()
            Page.PLAY->field()
            else->report()
        }
        page==Page.PLAY
    }
}
