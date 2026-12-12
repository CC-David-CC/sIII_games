package com.ksu.phonegames.tinker_treehouse

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val ink=0xff43283a.toInt()
private const val fir=0xff194448.toInt()
private const val pine=0xff256259.toInt()
private const val leaf=0xff75ab64.toInt()
private const val cream=0xfffff1cc.toInt()
private const val gold=0xffffce54.toInt()
private const val glow=0xfffff5a4.toInt()
private const val bark=0xff743f33.toInt()
private const val wood=0xffac6441.toInt()
private const val plank=0xffd79755.toInt()
private const val blue=0xff68dcd9.toInt()
private const val rose=0xffff856c.toInt()
private const val green=0xfface574.toInt()
private enum class Page { MAP, PLAY, PAUSE, WIN }

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private var g=saved?.getSerializable("machine") as? Workshop?:Workshop(0)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private var beat=saved?.getFloat("beat")?:0f
    private var clock=0f
    private var linger=0f
    private var prompt=""
    private var heading=""
    private var note=""
    private var timer=0f
    private var suggestion=-1
    private var finger=-1
    private var down=-1
    private var highlighted=0
    private val plan get()=g.plan()
    private val tools=arrayOf("","Roll","Jump","Split","Erase")
    private val colors=intArrayOf(cream,blue,rose,green,cream)
    private val stocks=Array(4){""}
    private val completed=IntArray(11){prefs.getInt("best$it",0)}
    private val stars=BooleanArray(11){prefs.getBoolean("star$it",false)}
    private val numbers=Array(11){(it+1).toString()}
    private val sky=LinearGradient(0f,0f,0f,640f,0xff214665.toInt(),0xffdb9274.toInt(),Shader.TileMode.CLAMP)
    private val canopy=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
    private val screen=Rect(0,0,360,640)
    private val star=Path().apply{
        for(i in 0..9){
            val a=i*PI/5
            val r=if(i%2==0)64f else 30.72f
            val x=sin(a).toFloat()*r
            val y=-cos(a).toFloat()*r
            if(i==0)moveTo(x,y)else lineTo(x,y)
        }
        close()
    }
    override val measuring get()=page==Page.PLAY
    override fun save(out:Bundle){
        out.putSerializable("machine",g)
        out.putInt("page",page.ordinal)
        out.putFloat("beat",beat)
    }
    override fun pause(){
        finger=-1
        if(page==Page.PLAY)show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.MAP->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.WIN->show(Page.MAP)
        }
        return true
    }
    private fun show(p:Page){
        page=p
        finger=-1
        timer=0f
        clearButtons()
        refresh()
        invalidate()
    }
    private fun open(level:Int){
        g=Workshop(level)
        g.load(prefs.getString("board$level","")?:"")
        beat=0f
        show(Page.PLAY)
    }
    private fun saveBoard(){
        prefs.edit().putString("board${g.level}",g.layout()).apply()
    }
    private fun refresh(){
        val n=Integer.bitCount(g.lit)
        val total=Integer.bitCount(plan.homes)
        heading=plan.name+"   $n / $total"
        suggestion=g.suggestion()
        highlighted=if(suggestion<0)0 else if(suggestion%16==0)4 else suggestion%16/4
        val doneHint=g.hint&&suggestion<0
        prompt=when{
            g.state==Workshop.WON->"The village is awake!"
            g.state==Workshop.RUN->"Follow the glowing acorn…"
            doneHint->"Press GO!"
            suggestion>=0->when{
                highlighted!=g.tool->"Pick ${tools[highlighted]} below."
                highlighted==4->"Take back the outlined piece."
                g.tiles[suggestion/16]/4==highlighted->"Tap again to turn the arrow."
                else->"Tap the glowing square."
            }
            g.state==Workshop.STOPPED->when(g.stopReason()){
                Workshop.EMPTY->"Add a gadget at the red mark."
                Workshop.ROCK->"Jump over the rock or go around."
                Workshop.EDGE->"Turn the arrow back onto the board."
                Workshop.REPEATED->"One turn per gadget. Try a new path."
                else->"Split the path to light more homes."
            }
            else->when(g.tool){
                1->"Roll one square. Tap again to turn."
                2->"Jump two squares, even over rocks."
                3->"Send two acorns along the arrows."
                else->"Tap a gadget to take it back."
            }
        }
        for(i in 1..3)stocks[i]=if(g.level==10)"∞" else g.left(i).toString()
        contentDescription=when(page){
            Page.MAP->"Tinker Treehouse"
            Page.PAUSE->"Paused"
            Page.WIN->"Village ${g.level+1}|${g.star()}"
            Page.PLAY->when(g.state){
                Workshop.RUN->"Running $n"
                Workshop.STOPPED->"Stopped $n"
                Workshop.WON->"Lights on"
                else->"Build ${g.level+1}|${g.count()}|${tools[g.tool]}"
            }
        }
    }
    private fun note(s:String){note=s;timer=1.65f}
    private fun change(){
        timer=0f
        saveBoard()
        refresh()
        audio.play(Cue.PLACE)
    }
    override fun activate(id:Int){
        finger=-1
        when(id){
            in 20..30->open(id-20)
            in 10..13->{
                if(g.select(id-9)){
                    timer=0f
                    refresh()
                    audio.play(Cue.PLACE)
                }
            }
            1->pause()
            2->show(Page.PLAY)
            3->show(Page.MAP)
            4->{
                if(g.state==Workshop.WON||g.state==Workshop.RUN)g.edit()
                g.reset()
                change()
                show(Page.PLAY)
            }
            5->{timer=0f;g.hint=!g.hint;refresh()}
            6->if(g.undo())change() else note("Nothing to undo yet.")
            7->{
                if(g.state==Workshop.RUN){g.edit();refresh()}
                else if(g.state!=Workshop.WON){
                    timer=0f
                    beat=0f
                    g.go()
                    refresh()
                    audio.play(Cue.ROLL)
                }
            }
            8->open(g.level+1)
            9->{g.edit();show(Page.PLAY)}
            14->{audio.effects=!audio.effects;audio.play(Cue.LIGHT)}
            15->audio.music=!audio.music
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY||g.state==Workshop.RUN||g.state==Workshop.WON)return
        val t=if(x>=25&&x<335&&y>=123&&y<433)((x-25)/62).toInt()+5*((y-123)/62).toInt() else -1
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{finger=e.getPointerId(0);down=t}
            MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->finger=-1
            MotionEvent.ACTION_UP->{
                if(finger==e.getPointerId(0)&&t==down&&t>=0){
                    when{
                        g.tap(t)->change()
                        t==plan.start->note("Start here. Roll to the right.")
                        plan.homes and (1 shl t)!=0->note("Send an acorn here to light the lamp.")
                        plan.blocked and (1 shl t)!=0->note("Jump over the rock or go around.")
                        plan.fixed[t]!=0->note("The nailed roller stays here.")
                        g.tool==4->note("Tap a gadget to return it.")
                        else->note("All used. Pick Erase to get one back.")
                    }
                }
                finger=-1
            }
        }
    }
    private fun advance(dt:Double){
        clock=(clock+dt.toFloat())%360f
        timer=max(0f,timer-dt.toFloat())
        if(g.state==Workshop.WON){
            linger+=dt.toFloat()
            if(linger>1.15f)show(Page.WIN)
            return
        }
        if(g.state!=Workshop.RUN)return
        beat+=dt.toFloat()/.59f
        if(beat<1f)return
        beat-=1f
        val old=g.lit
        g.advance()
        refresh()
        if(g.state==Workshop.WON){
            val i=g.level
            if(completed[i]==0||completed[i]>g.count())completed[i]=g.count()
            stars[i]=stars[i]||g.star()
            prefs.edit().putInt("best$i",completed[i]).putBoolean("star$i",stars[i]).apply()
            audio.play(Cue.WIN)
            linger=0f
        }else if(g.state==Workshop.STOPPED)audio.play(Cue.STOP)
        else{
            var sound=Cue.ROLL
            for(i in 0..24)if(g.front and (1 shl i)!=0)when(g.tiles[i]/4){
                2->sound=Cue.BOING
                3->sound=Cue.FORK
            }
            audio.play(if(g.lit!=old)Cue.LIGHT else sound)
        }
        if(g.state!=Workshop.RUN)Log.i("Tinker","stage=${g.level+1} houses=${Integer.bitCount(g.lit)} pieces=${g.count()} state=${g.state} star=${g.star()} beats=${g.wave}")
    }

    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,c:Int){
        brush.color=c;brush.strokeWidth=w;brush.strokeCap=Paint.Cap.ROUND
        drawLine(x,y,u,v,brush)
    }
    private fun Canvas.spark(x:Float,y:Float,r:Float,c:Int){
        save();translate(x,y);scale(r/64f,r/64f)
        brush.color=c;drawPath(star,brush);restore()
    }
    private fun Canvas.forest(){
        scale(2f,2f)
        brush.shader=sky
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        dot(291f,63f,43f,0x25fdf2b1)
        dot(291f,63f,32f,glow)
        for(i in 1..42)dot(i*83%360f,i*i*73%395f,if(i%3==0)1.2f else .65f,cream)
        for(i in 0..12){
            val y=310f+i*53%98
            dot(i*30f,y,57f,pine)
            panel(i*30-28,y.toInt(),60,340,fir)
        }
        for(side in 0..1){
            save()
            if(side==1){translate(360f,0f);scale(-1f,1f)}
            line(4f,645f,21f,60f,56f,ink)
            line(4f,645f,21f,60f,48f,bark)
            line(22f,606f,34f,88f,5f,wood)
            line(0f,241f,83f,106f,27f,bark)
            for(i in 1..82){
                val x=i*79%64f-19
                val y=i*169%640f
                dot(x,y,14f+i%13,fir)
                dot(x,y-5,10f+i%9,if(i%3==0)leaf else pine)
                line(x-4,y-7,x+4,y-11,2f,0x886bc975.toInt())
            }
            restore()
        }
    }
    private fun Canvas.acorn(x:Float,y:Float,r:Float){
        save();translate(x,y);scale(r/10,r/10)
        dot(0f,0f,16f,0x55ffdb50)
        dot(0f,2f,9f,ink)
        dot(0f,2f,7.4f,gold)
        dot(-2f,2f,3f,glow)
        line(0f,-6f,3f,-12f,3f,ink)
        panel(-10,-7,20,7,bark,4f)
        line(-6f,-6f,4f,-6f,2f,plank)
        restore()
    }
    private fun Canvas.squirrel(){
        // A curled tail, copper coat, cream muzzle and a tiny green scarf.
        dot(-27f,4f,25f,ink)
        dot(-27f,4f,22f,wood)
        dot(-28f,0f,15f,plank)
        dot(-23f,4f,11f,wood)
        dot(-28f,5f,6f,bark)
        dot(3f,17f,19f,ink)
        dot(3f,16f,17f,0xffdd7844.toInt())
        dot(8f,18f,12f,cream)
        for(i in -1..1 step 2){
            dot(i*15f,-20f,10f,ink)
            dot(i*15f,-20f,8f,wood)
            dot(i*15f,-20f,5f,rose)
        }
        dot(1f,-5f,23f,ink)
        dot(1f,-5f,21f,0xffed9149.toInt())
        for(i in -1..1 step 2){
            dot(4+i*8f,-5f,8f,cream)
            val follow=if(g.front!=0)Integer.numberOfTrailingZeros(g.front) else -1
            val dx=if(follow<0)2f else follow%5*.9f-1.8f
            val dy=if(follow<0)0f else 1f+follow/5*.32f
            if(g.state==Workshop.WON){
                line(1+i*8f,-5f,4+i*8f,-7f,2.8f,ink)
                line(4+i*8f,-7f,7+i*8f,-5f,2.8f,ink)
            }else{
                dot(4+i*8f+dx,-5f+dy,4f,ink)
                dot(5+i*8f+dx,-7f+dy,1.5f,cream)
            }
        }
        dot(6f,4f,9f,cream)
        dot(8f,1f,4f,ink)
        panel(4,7,6,5,cream)
        panel(-14,12,32,6,leaf)
        dot(-7f,15f,5f,green)
        acorn(20f,18f,11f)
        dot(12f,21f,5f,wood)
    }
    private fun Canvas.house(lit:Boolean){
        if(lit)dot(0f,0f,30f,0x6affdc72)
        panel(-20,-8,40,32,ink,5f)
        panel(-18,-6,36,27,if(lit)plank else wood,4f)
        panel(8,-22,7,17,ink,2f)
        for(i in 0..6)panel(-20+i*3,-8-i*3,40-i*6,5,bark,2f)
        for(side in -1..1 step 2){
            line(0f,-24f,side*23f,-5f,8f,ink)
            line(0f,-24f,side*23f,-5f,5f,if(lit)gold else rose)
        }
        panel(-13,-5,26,22,ink,3f)
        for(i in 0..1)panel(-10+i*11,-2,9,16,if(lit)glow else fir,2f)
        panel(-22,19,44,5,bark)
        if(lit){
            spark(0f,-11f,6f,glow)
            for(i in 0..2){
                val phase=(clock*.73f+i/3f)%1f
                val rise=sin(PI.toFloat()*phase)
                spark(11f+phase*12f,-20f-phase*12f,1f+rise*3f,gold)
            }
        }
    }
    private fun Canvas.arrow(dir:Int,offset:Float){
        save()
        rotate(dir*90f)
        line(offset,0f,18f,0f,5f,ink)
        line(12f,-6f,19f,0f,4f,ink)
        line(12f,6f,19f,0f,4f,ink)
        restore()
    }
    private fun Canvas.device(part:Int,active:Boolean){
        val kind=part/4
        val tint=colors[kind]
        val dir=part%4
        save()
        rotate(dir*90f)
        val jump=if(active)sin(beat*PI.toFloat())else 0f
        when(kind){
            1->{
                panel(-24,-15,48,32,ink,15f)
                panel(-22,-13,44,26,tint,13f)
                for(i in -1..1 step 2){
                    dot(i*11f,0f,8.5f,cream)
                    save();translate(i*11f,0f)
                    if(active)rotate(beat*300)
                    line(0f,-6f,0f,6f,3f,pine)
                    restore()
                }
                arrow(0,-15f)
            }
            2->{
                for(i in 0..4){
                    val px=-19f+i*(4+jump)
                    line(px,if(i%2==0)-9f else 9f,px+4+jump,if(i%2==0)9f else -9f,4f,ink)
                }
                panel(-23,-15,6,30,rose)
                panel((jump*5).toInt(),-18,7,36,rose)
                arrow(0,0f)
            }
            3->{
                dot(0f,0f,21f,ink)
                dot(0f,0f,19f,tint)
                arrow(0,0f);arrow(1,0f)
                dot(0f,0f,5f,ink)
                dot(0f,0f,3f,if(active)gold else cream)
            }
        }
        restore()
    }
    private fun Canvas.settings(){
        button(14,if(audio.effects)"Sound on" else "Sound off",16,569,159,54,pine,cream)
        button(15,if(audio.music)"Music on" else "Music off",185,569,159,54,pine,cream)
    }
    private fun Canvas.menu(){
        save();translate(186f,43f);squirrel();restore()
        panel(14,82,332,61,bark)
        label("Tinker Treehouse",180,112,28,cream,heavy)
        label("Send glowing acorns to the cottages.",180,133,15,glow)
        for(i in 0..9){
            val a=15+i%2*170
            val b=153+i/2*61
            button(20+i,"",a,b,160,54,if(completed[i]>0)green else cream,plank)
            dot(a+21f,b+27f,15f,bark)
            if(stars[i])spark(a+21f,b+27f,13f,gold)
            else label(numbers[i],a+21,b+33,17,cream,heavy)
            label(Workshop.PLANS[i].name,a+97,b+33,17,ink,heavy,116)
        }
        button(30,"My workshop",15,466,330,54,gold,ink,20)
        label("Endless parts. Build your own machine!",180,545,15,cream)
        settings()
    }
    private fun x(t:Int)=56+t%5*62
    private fun y(t:Int)=154+t/5*62
    private fun Canvas.board(){
        panel(14,112,332,332,ink,15f)
        panel(17,115,326,326,bark,13f)
        for(t in 0..24){
            val a=x(t)
            val b=y(t)
            val bit=1 shl t
            val hit=g.seen and bit!=0
            val selected=t==suggestion/16&&suggestion>=0
            val error=g.state==Workshop.STOPPED&&g.stuck and bit!=0
            if(selected||error)panel(a-31,b-31,62,62,if(error)rose else glow,8f)
            val tint=when{
                error->rose
                selected->if(sin(clock*5)>0)gold else cream
                hit->gold
                else->if(t%2==0)plank else 0xffe4a964.toInt()
            }
            panel(a-28,b-28,56,56,tint,6f)
            line(a-20f,b-19f,a+7f,b-21f,1.8f,0x40ffffbe)
            line(a+3f,b+20f,a+19f,b+19f,2f,0x55603315)
            save();translate(a.toFloat(),b.toFloat())
            when{
                t==plan.start->{acorn(-8f,0f,16f);arrow(0,5f)}
                plan.homes and bit!=0->house(g.lit and bit!=0)
                plan.blocked and bit!=0->{
                    dot(0f,3f,20f,ink)
                    dot(-2f,1f,18f,0xff657a7b.toInt())
                    dot(-7f,-6f,8f,0xffa7b6a0.toInt())
                    panel(-13,14,27,6,pine)
                }
                g.tiles[t]!=0->{
                    device(g.tiles[t],g.front and bit!=0)
                    if(plan.fixed[t]>0)dot(-21f,-21f,4f,ink)
                }
                else->{
                    dot(0f,0f,7f,bark)
                    dot(0f,2f,5f,wood)
                    if(selected){
                        line(-10f,0f,10f,0f,4f,ink)
                        line(0f,-10f,0f,10f,4f,ink)
                    }
                }
            }
            // Hint chevrons point along the intended outputs, including both arms of a fork.
            if(selected && highlighted!=4 && highlighted==g.tool){
                for(branch in 0 until if(highlighted==3)2 else 1){
                    save()
                    rotate(((suggestion+branch) and 3)*90f)
                    val tip=27f+sin(clock*5)
                    for(side in -1..1 step 2){
                        line(tip-5,side*6f,tip,0f,6f,ink)
                        line(tip-5,side*6f,tip,0f,3f,cream)
                    }
                    restore()
                }
            }
            if(t==plan.star){
                dot(19f,-18f,10f,bark)
                spark(19f,-18f,9f,if(hit)glow else gold)
            }
            if(error){dot(-17f,-17f,10f,ink);label("!",-17,-11,17,rose,heavy)}
            restore()
        }
        if(g.state==Workshop.RUN)for(t in 0..24)if(g.front and (1 shl t)!=0){
            val spring=g.tiles[t]/4==2
            for(j in 0..1){
                val next=g.destination(t,j)
                if(next<0)continue
                val a=x(t)+(x(next)-x(t))*beat
                val b=y(t)+(y(next)-y(t))*beat
                val bounce=sin(PI.toFloat()*beat)
                if(spring){
                    dot(a,b+7f,8-4*bounce,0x77452423)
                    for(i in 1..3){
                        val u=beat-i*.085f
                        if(u<0)break
                        spark(x(t)+(x(next)-x(t))*u,
                            y(t)+(y(next)-y(t))*u-40*sin(PI.toFloat()*u),6f-i,glow)
                    }
                }
                acorn(a,b-bounce*(if(spring)40 else 10),10+4*bounce)
            }
        }
    }
    private fun Canvas.play(){
        panel(15,10,330,98,fir)
        save();translate(61f,42f);scale(.78f,.78f);squirrel();restore()
        label(heading,171,43,18,cream,heavy,173)
        button(1,"Pause",263,18,75,50,pine,cream)
        label(if(timer>0)note else prompt,180,91,17,glow,body,315)
        board()
        if(g.state==Workshop.RUN||g.state==Workshop.WON){
            for(i in 0..24)if(plan.homes and (1 shl i)!=0){
                val n=Integer.bitCount(plan.homes)
                val j=Integer.bitCount(plan.homes and ((1 shl i)-1))
                save()
                translate(180+(j-(n-1)*.5f)*69,498f)
                scale(1.27f,1.27f)
                house(g.lit and (1 shl i)!=0)
                restore()
            }
            if(g.state==Workshop.RUN)button(7,"Stop and build",24,557,312,61,cream,ink,20)
            return
        }
        for(k in 1..4){
            val a=15+(k-1)*84
            val enabled=k==4||plan.limit[k-1]>0
            if(!enabled){
                panel(a,455,78,84,bark)
                dot(a+39f,496f,5f,wood)
                continue
            }
            if(k==highlighted)panel(a-3,452,84,90,glow)
            button(9+k,"",a,455,78,84,if(k==g.tool)gold else cream,plank)
            save();translate(a+38f,486f)
            if(k==4){
                rotate(-30f)
                panel(-17,-12,34,24,ink)
                panel(-15,-10,30,20,rose)
                panel(-15,-10,15,20,pine)
            }else device(k*4,false)
            restore()
            if(k<4){dot(a+64f,468f,11f,ink);label(stocks[k],a+64,473,15,cream)}
            label(tools[k],a+39,530,16,ink,heavy)
        }
        button(6,"Undo",15,554,87,65,pine,cream,17)
        button(5,if(g.hint)"Hint on" else "Hint",110,554,95,65,if(g.hint)blue else pine,if(g.hint)ink else cream,17)
        button(7,"GO!",213,554,132,65,if(g.hint&&suggestion<0)glow else green,ink,26)
    }
    private fun Canvas.overlay(){
        val won=page==Page.WIN
        panel(14,50,332,500,fir)
        save();translate(196f,125f);scale(1.67f,1.67f);squirrel();restore()
        label(if(won)"Lights on!" else "Paused",180,233,32,cream,heavy)
        label(if(won)"${g.count()} gadgets   /   Best ${completed[g.level]}" else plan.name,180,266,18,gold)
        if(won&&g.star())spark(265f,126f,27f,gold)
        if(!won)button(2,"Resume",31,298,298,51,green,ink,19)
        else if(g.level<9)button(8,"Next machine",31,298,298,51,green,ink,19)
        if(won)button(9,"Keep building",31,359,298,51,cream,ink)
        button(4,"Clear board",31,420,298,51,cream,ink)
        button(3,"Village map",31,481,298,51,pine,cream)
        settings()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(measuring)advance(dt)
        c.drawBitmap(canopy,null,screen,null)
        when(page){
            Page.MAP->c.menu()
            Page.PLAY->c.play()
            else->c.overlay()
        }
        return measuring
    }
    init{
        Canvas(canopy).forest()
        show(if(page==Page.PLAY)Page.PAUSE else page)
    }
}
