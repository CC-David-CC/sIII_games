package com.ksu.phonegames.keeper41

import android.app.Activity
import android.graphics.*
import android.os.Bundle
import android.view.*
import kotlin.math.*

@Suppress("DEPRECATION")
class MainActivity:Activity(){
    private lateinit var deck:Dial
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        deck=Dial(this)
        setContentView(deck)
    }
    override fun onWindowFocusChanged(focus:Boolean){
        super.onWindowFocusChanged(focus)
        if(focus)window.decorView.systemUiVisibility=5894
        else if(::deck.isInitialized)deck.hold()
    }
    override fun onPause(){deck.hold();deck.listen(false);super.onPause()}
    override fun onResume(){super.onResume();deck.listen(true)}
    override fun onDestroy(){deck.chimes.release();super.onDestroy()}
    override fun onBackPressed(){deck.back()}
}

internal class Dial(val host:MainActivity):View(host),Choreographer.FrameCallback{
    val choreo=Choreographer.getInstance()
    val store=Locker(host)
    val restored=store.read()
    var s=restored?:Session(1)
    val chimes=Chimes(host)
    private fun flag(name:String)=host.packageName.endsWith(".tour")&&java.io.File(host.cacheDir,name).exists()
    private val measuring=if(flag("measure"))java.io.File(host.cacheDir,"measure").readText().trim() else ""
    val quality=if(flag("flat"))0 else if(flag("iron"))1 else 2
    private var repeats=0
    private var serial=0
    private var pending=0
    private var request=0L
    private fun trace(line:String){android.util.Log.i("K41Perf",line)}
    val clock=RoomClock()
    var focus=0
    var node=-1
    var cursor=-1
    var seeking=false
    var replay=false
    var details=false
    var confirm=0
    var hint=1
    var assist=store.flag("assist",true)
    var motion=store.flag("motion",true)
    var sound=store.flag("sound",true)
    var sea=store.flag("sea",true)
    var msg=""
    var follow=""
    var help=""
    var heading=""
    var nextFrame=0L
    var saveAt=0L
    var dirty=false
    var ask=-1
    var lastSeek=-1
    val stamps=Array(901){"${it/30}.${it%30/3} s"}
    val reviewing get()=page==2||page==5&&confirm==9
    val shown get()=if(reviewing)s.review else s.world
    fun timeLabel(t:Int)=stamps[t.coerceIn(0,900)]


    val r get()=s.room
    var page=if(restored==null)8 else 1
    var last=0L
    var frame=0L
    var active=false
    var finger=-1
    var picked=-1
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=Paint.Align.CENTER
        typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
    }
    val ink=0xff102733.toInt()
    val slate=0xff224654.toInt()
    val cream=0xffffedc0.toInt()
    val teal=0xff71debf.toInt()
    val gold=0xffffbc50.toInt()
    val rust=0xffff8261.toInt()
    val actors=intArrayOf(gold,0xff76c9ff.toInt(),0xffde9cf7.toInt(),0xff9be1a4.toInt())
    val marks=arrayOf("I","II","III","IV")
    val ticks=Array(31){it.toString()}
    val buttons=Array(90){RectF()}
    val tile get()=min(49f,min(334f/(r.w-2),276f/(r.h-2)))
    val row get()=tile*.88f
    fun x(cell:Int)=180+(r.x(cell)-(r.w-1)*.5f)*tile
    fun y(cell:Int)=216+(r.y(cell)-(r.h-1)*.5f)*row
    init{chimes.options(sound,sea);refresh()}
    fun listen(on:Boolean){
        chimes.active(on&&page==0)
        active=on;last=0;clock.reset()
        choreo.removeFrameCallback(this)
        if(on)choreo.postFrameCallback(this)
    }
    private fun save(){store.record(s);dirty=false}
    fun switch(n:Int){
        chimes.active(active&&n==0);ask=-1;pending=0;repeats=0;finger=-1;picked=-1;last=0;page=n;seeking=false;clock.reset();nextFrame=0
        for(b in buttons)b.setEmpty()
        refresh()
        invalidate()
    }
    fun hold(){
        finger=-1;seeking=false;replay=false;if(page!=8)save()
        if(page==0)switch(1)
    }
    fun back(){
        when(page){
            8->host.finish()
            0->if(s.world.won||s.world.timeout)switch(3)else hold()
            1->switch(0)
            5->switch(if(confirm==9)2 else 4)
            4,2,6->switch(0)
            else->switch(1)
        }
    }
    private fun live(){
        chimes.rewind();node=-1;focus=0;details=false;cursor=-1;replay=false;save();switch(0)
    }
    private val guide=Tower.Guide()
    private val guiding get()=assist && !details && page==0 && r.floor<=2
    private fun refresh(){
        val g=shown
        heading=if(guiding)guide.prompt(s)
            else if(g.won)"Floor complete" else s.unfinished()
        if(node>=0){
            msg=s.status(g,node)
            val n=r.nodes[node]
            follow=if(n.inputs.isEmpty())"Tap a floor or station to walk" else n.inputs.joinToString("   +   "){r.nodes[it].name}
        }else{
            msg=s.describe(g,focus)
            follow=s.nextOrder(g,focus)
        }
        if(node<0&&focus==0){
            for(i in r.nodes.indices){
                val n=r.nodes[i]
                if(n.kind==Room.RELAY&&!g.power[i]&&g.lit(i)>0){
                    val left=(n.duration-g.charge[i]+2)/3
                    val hold="${n.id}   ${g.lit(i)}/${n.inputs.size} lit   •   ${g.charge[i]}/${n.duration} ticks   •   hold ${left/10}.${left%10} s"
                    if(details&&g.actors[0].cursor>=s.tapes[0].size)follow=hold
                    if(!details)heading=hold
                }
            }
        }
        if(measuring.isEmpty()&&host.packageName.endsWith(".tour"))contentDescription="Floor ${r.floor}|${page}|${g.tick}|${s.count}|${g.won}|${g.timeout}|${s.assisted}|${g.actors[1].blocked}|$msg"
    }
    private fun seek(to:Int){
        val index=to.coerceIn(0,900)
        if(index!=cursor){
            if((measuring=="seek"||measuring=="drag")&&request!=0L){
                pending=++serial
                trace("SEEK $pending $request $index")
            }
            cursor=index;s.seek(index);refresh();invalidate()
        }
        request=0
    }
    private fun review(){
        cursor=-1;replay=false;details=true;node=-1;switch(2);seek(s.world.tick)
    }
    override fun doFrame(t:Long){
        if(!active)return
        choreo.postFrameCallback(this)
        if(ask>=0){val at=ask;ask=-1;seek(at)}
        if(t<nextFrame-4_000_000L)return
        nextFrame=t+33_333_333L
        if(page==2&&replay){
            if(last==0L)last=t
            val dest=((t-last)*30/1000000000L).toInt()
            seek(min(s.world.tick,dest))
            if(dest>=s.world.tick)replay=false
        }
        if(page==0){
            if(s.world.timeout||s.world.won){
                if(motion&&s.world.won&&r.floor==12&&t-endingAt<3600000000L)invalidate()
                return
            }
            val before=s.world.tick
            val steps=clock.pump(t,s,chimes)
            if(steps>0){
                if(s.world.won)endingAt=System.nanoTime()
                if(s.world.won||s.world.timeout||before/150!=s.world.tick/150)save()
                if(s.world.won||s.world.timeout||before/3!=s.world.tick/3)refresh()
            }
            if(dirty&&t>saveAt)save()
            frame++
            invalidate()
        }
    }
    private fun confirm(n:Int){confirm=n;switch(5)}
    private fun action(n:Int){
        when(n){
            1->hold()
            2->switch(0)
            3->{s.retry();live()}
            4->s.start()
            5->s.waitHere()
            6->if(s.tapes[0].size>0){if(s.count==3)switch(4)else{s.keep();live()}}else switch(4)
            7->{s=s.select(r.floor);live()}
            8->review()
            9->if(s.canBranch(cursor))confirm(9)
            10->{seek(0);last=0;replay=true}
            11->{s.undo();live()}
            12->switch(4)
            13->{hint=1;help=s.hint(hint);switch(6)}
            14->{hint=hint%3+1;help=s.hint(hint);invalidate()}
            15->switch(3)
            16->{sound=!sound;store.set("sound",sound);chimes.options(sound,sea)}
            17->{sea=!sea;store.set("sea",sea);chimes.options(sound,sea)}
            18->{motion=!motion;store.set("motion",motion)}
            19->{assist=!assist;store.set("assist",assist)}
            20->{details=!details;node=-1;focus=0}
            21->{
                when(confirm){
                    9->s.branch(cursor)
                    in 31..33->s.remove(confirm-30)
                    in 41..43->s.keep(confirm-40)
                }
                live()
            }
            22->back()
            23->switch(7)
            24->{if(r.floor<12){s=s.select(r.floor+1);live()}else switch(3)}
            in 31..33,in 41..43->confirm(n)
            in 51..53->{s.mute(n-50);live()}
            in 60..63->{focus=n-60;node=-1;details=true}
            in 71..82->{if(n-70!=r.floor)s=s.select(n-70);live()}
            in 100..299->if(page==0||page==2){
                val i=n-100
                if(details&&r.at[i]>=0&&node!=r.at[i])node=r.at[i]
                else if(page==0){s.order(i);focus=0;node=-1}
            }
            in 300..399->{node=n-300;details=true}
        }
        if(page==0){dirty=true;saveAt=System.nanoTime()+140000000L}
        refresh();invalidate()
    }
    private fun pick(u:Float,v:Float):Int{
        val k=buttons.indexOfFirst{it.contains(u,v)}
        if(k>=0)return k
        if(page==0||page==2){
            if(page==0&&(s.world.won||s.world.timeout))return -1
            if(v in 387f..517f&&u<49f)return 60+((v-387)/32).toInt().coerceIn(0,3)
            for(i in r.nodes.indices){
                val n=r.nodes[i]
                if(n.other>=0){
                    if(abs((x(n.cell)+x(n.other))/2-u)<9&&abs((y(n.cell)+y(n.other))/2-v)<9)return 300+i
                }else if(n.kind==Room.RELAY&&abs(u-x(n.cell))<14&&abs(v-y(n.cell))<14)return 300+i
            }
            val a=((u-180)/tile+(r.w-1)*.5f).roundToInt()
            val b=((v-216)/row+(r.h-1)*.5f).roundToInt()
            if(a in 0 until r.w&&b in 0 until r.h&&r.walk[r.cell(a,b)])return 100+r.cell(a,b)
        }
        return -1
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val i=e.actionIndex;val id=e.getPointerId(i)
        val u=e.getX(i)*360/width;val v=e.getY(i)*640/height
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                finger=id;seeking=page==2&&v in 362f..521f&&u>=49
                if(seeking){request=System.nanoTime();replay=false;ask=((u-53)*900/282).roundToInt().coerceIn(0,900)}
                else picked=pick(u,v)
            }
            MotionEvent.ACTION_MOVE->{
                val j=e.findPointerIndex(finger)
                if(seeking&&j>=0)request=System.nanoTime()
                if(seeking&&j>=0)ask=((e.getX(j)*360/width-53)*900/282).roundToInt().coerceIn(0,900)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==id){
                finger=-1
                if(seeking){if(request==0L)request=System.nanoTime();seeking=false;ask=-1;seek(((u-53)*900/282).roundToInt())}
                else if(picked>=0&&pick(u,v)==picked)action(picked)
                picked=-1
            }
            MotionEvent.ACTION_CANCEL->{finger=-1;picked=-1;seeking=false;ask=-1}
        }
        if((!seeking&&page!=2)||picked>=0)invalidate()
        return true
    }
    fun Canvas.panel(x:Number,y:Number,w:Number,h:Number,col:Int,rad:Float=9f){
        p.color=col
        drawRoundRect(x.toFloat(),y.toFloat(),x.toFloat()+w.toFloat(),y.toFloat()+h.toFloat(),rad,rad,p)
    }
    fun Canvas.dot(x:Number,y:Number,r:Float,c:Int){p.color=c;drawCircle(x.toFloat(),y.toFloat(),r,p)}
    fun Canvas.label(a:String,x:Number,y:Number,size:Float,col:Int=cream){
        p.color=col;p.textSize=size;drawText(a,x.toFloat(),y.toFloat(),p)
    }
    fun Canvas.key(n:Int,text:String,x:Int,y:Int,w:Int,h:Int,c:Int=slate){
        buttons[n].set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        panel(x,y,w,h,if(n==picked)gold else c)
        label(text,x+w/2,y+h/2+5,15f,if(c==slate&&n!=picked)cream else ink)
    }
    fun Canvas.line(x:Float,y:Float,u:Float,v:Float,width:Float,c:Int){
        p.strokeWidth=width;p.color=c;drawLine(x,y,u,v,p)
    }
    private val ring=RectF()
    private val cape=Path().apply{moveTo(0f,-23f);lineTo(-10f,-2f);quadTo(0f,2f,10f,-2f);close()}
    private var floorImage:Bitmap?=null
    private var imageRoom:Room?=null
    private val deckRect=RectF(0f,90f,360f,366f)
    private fun Canvas.arc(x:Float,y:Float,r:Float,a:Float,span:Float,w:Float,c:Int){
        ring.set(x-r,y-r,x+r,y+r)
        p.color=c;p.strokeWidth=w;p.style=Paint.Style.STROKE
        drawArc(ring,a,span,false,p);p.style=Paint.Style.FILL
    }
    private fun Canvas.brass(x:Float,y:Float,r:Float){
        dot(x,y+2,r+1.5f,ink);dot(x,y,r,0xffac6b36.toInt())
        dot(x,y-1,r-.6f,0xfff8c572.toInt());dot(x,y-1,r-2.4f,ink)
    }
    private fun Canvas.deck(){
        if(r!==imageRoom){
            imageRoom=r
            val b=floorImage?:Bitmap.createBitmap(720,552,Bitmap.Config.ARGB_8888).also{floorImage=it}
            b.eraseColor(0)
            with(Canvas(b)){
                scale(2f,2f);translate(0f,-90f)
                if(quality>0){
                    p.shader=RadialGradient(170f,201f,234f,if(r.floor>8)0xff47888a.toInt() else 0xff225864.toInt(),0xff081b2c.toInt(),Shader.TileMode.CLAMP)
                    drawRect(deckRect,p);p.shader=null
                    for(i in 0..136){
                        val u=(i*59%357).toFloat();val v=92f+(i*121%271)
                        line(u,v,u+5+i%13,v,.7f,0x355cbcc6)
                    }
                    // Plated clock housing, rivets and weathered seams are baked once.
                    for(j in 0..11){
                        val a=j*PI/6
                        val dx=cos(a).toFloat()
                        val dy=sin(a).toFloat()
                        arc(180f,220f,130f,j*30f+2,26f,7f,0x70477678)
                        dot(180f+130*dx,220f+130*dy,3.6f,ink)
                        dot(180f+130*dx,219f+130*dy,2.4f,0xffcb9966.toInt())
                    }
                    for(j in 0..2)arc(180f,220f,114f+j*6,-90f,360f,if(j==1)7f else 1.4f,if(j==1)0xff142d38.toInt() else 0xffae8151.toInt())
                    save()
                    for(j in 0..59){
                        rotate(6f,180f,220f);line(180f,96f,180f,if(j%5==0)110f else 102f,2f,0xffc6a365.toInt())
                    }
                    restore()
                    for(i in 0..1){
                        val u=21f+318*i
                        for(j in 0..5)arc(u,112f,5f+j*2.1f,17f,337f,1.6f,0xffb17e4a.toInt())
                        line(u+6,116f,u+10,148f,2f,0xffe3ab6d.toInt())
                    }
                }
                for(i in r.walk.indices)if(r.walk[i]){
                    val u=x(i);val v=y(i);val left=u-tile*.49f;val top=v-row*.49f
                    if(quality>0){
                        panel(left-1,top+2,tile+1,row+7,0xff081825.toInt(),4f)
                        panel(left,top+1,tile*.98f,row+5,0xff223843.toInt(),4f)
                        panel(left,top,tile*.98f,row*.98f,0xff91b6ac.toInt(),4f)
                    }
                    panel(left+1,top+1,tile*.98f-2,row*.98f-2,if(i%3==1)0xff42616c.toInt() else 0xff4a6a72.toInt(),3f)
                    if(quality>0){
                        for(j in -1..1 step 2)for(k in -1..1 step 2)dot(u+tile*.402f*j,v+row*.39f*k,1f,0xff284351.toInt())
                        line(left+6,top+3,left+tile*.5f,top+3,1f,0x63dffefc)
                        line(left+5,top+row-3,left+tile-5,top+row-3,1.4f,0x7020323f)
                        if(!r.floorCell(i+r.w)){
                            for(j in 0..3)line(left+6+10*j,v+row*.5f+2,left+4+10*j,v+row*.5f+6,3f,0xff96734a.toInt())
                        }
                    }
                }
                val cx=x(r.entry);val cy=y(r.entry)
                brass(cx,cy,16f)
                for(j in 0..11)dot(cx+11*cos(j*PI/6).toFloat(),cy-1+11*sin(j*PI/6).toFloat(),1f,cream)
                line(cx,cy,cx-5,cy-3,2f,gold);line(cx,cy,cx+3,cy-9,1.5f,cream)
            }
        }
        drawBitmap(floorImage!!,null,deckRect,p)
        if(quality>1&&motion&&page==0){
            for(j in 0 until 34){
                val u=(j*157+frame*357).rem(360).toFloat()
                val v=93f+(j*103+frame*8).rem(258)
                line(u,v,u-4,v+11,.8f,0x52b4eafb)
            }
        }
        if(picked>=100&&picked<200)dot(x(picked-100),y(picked-100),17f,teal)
    }
    private fun nx(n:Room.Node)=if(n.other<0)x(n.cell) else (x(n.cell)+x(n.other))*.5f
    private fun ny(n:Room.Node)=if(n.other<0)y(n.cell) else (y(n.cell)+y(n.other))*.5f
    private fun Canvas.cables(g:Loop){
        for(i in r.nodes.indices){
            val n=r.nodes[i];val u=nx(n);val v=ny(n)
            for(k in n.inputs){
                val src=r.nodes[k];val a=nx(src);val b=ny(src)
                val active=g.power[k]
                val lit=if(active)teal else if(node==i||node==k)gold else 0xff946e4e.toInt()
                val j=if(abs(v-b)>32)b+if(v>b)19 else -19 else b
                for(pass in 0..1){
                    val size=if(pass==0)4f else if(node==i||node==k)2.7f else 1.6f
                    val col=if(pass==0)ink else lit
                    line(a,b,a,j,size,col);line(a,j,u,j,size,col);line(u,j,u,v,size,col)
                }
                if(active&&motion&&quality>1){
                    // The entire cable lights on the committed tick. The sparkle
                    // follows its real bends to show which end feeds the other.
                    val start=abs(j-b)
                    val across=abs(u-a)
                    val end=abs(v-j)
                    val d=(start+across+end)*(g.tick%45)/45f
                    when{
                        d<start->dot(a,b+(j-b)*d/start,2.1f,cream)
                        d<start+across->dot(a+(u-a)*(d-start)/across,j,2.1f,cream)
                        end>0->dot(u,j+(v-j)*(d-start-across)/end,2.1f,cream)
                    }
                }
                if(node==i)arc(a,b,18f,-90f,360f,2f,gold)
            }
        }
    }
    private fun Canvas.works(g:Loop,i:Int){
        val n=r.nodes[i];val u=nx(n);val v=ny(n)
        val on=g.power[i];val col=if(on)teal else cream
        if(n.other>=0){
            val tide=n.kind==Room.TIDE
            val open=on||g.clearance[i]>0
            val paint=if(on)teal else if(tide)actors[1] else rust
            save();translate(u,v)
            if(r.x(n.cell)==r.x(n.other))rotate(90f)
            for(side in -1..1 step 2){
                val j=row*.38f*side
                panel(-6,j-4,12,9,ink,2f)
                if(quality>0){
                    line(-5f,j+side*4,-5f,j-side*3,1.4f,gold)
                    line(5f,j+side*4,5f,j-side*3,1.4f,gold)
                }
                dot(0,j,3.2f,paint)
            }
            if(!open){
                panel(-5,-row*.34f,10,row*.68f,ink,2f)
                for(j in -2..2)line(-3f,j*5f+2,3f,j*5f-1,3.8f,paint)
            }else if(!on)dot(0,0,3f,rust)
            else if(quality>0){
                // Recessed slats leave the admitted crossing completely clear.
                for(side in -1..1 step 2){
                    val j=row*.38f*side
                    line(-4f,j-5*side,4f,j-5*side,2f,teal)
                }
            }
            restore()
            if(tide){
                val phase=(g.tick+n.phase)%n.period
                val left=if(on)n.duration-phase else n.period-phase
                dot(u,v-16,9f,ink)
                arc(u,v-16,9f,-90f,360f*left/if(on)n.duration else n.period-n.duration,2f,paint)
                label(ticks[((left+29)/30).coerceAtMost(30)],u,v-12,11f,paint)
            }
            return
        }
        val plate=n.kind==Room.PLATE
        if(node==i)arc(u,v,19f,0f,360f,2f,gold)
        if(guiding&&guide.target==i){
            val radius=20f+if(motion)sin(frame*.16).toFloat()*1.4f else 0f
            for(j in 0..3){
                arc(u,v,radius,j*90f-27,54f,4.5f,ink)
                arc(u,v,radius,j*90f-27,54f,2.5f,cream)
            }
        }
        if(plate){
            panel(u-15,v-12,30,28,ink,6f)
            panel(u-13,v-13+if(on)3 else 0,26,24,if(on)teal else gold,4f)
            panel(u-10,v-10+if(on)3 else 0,20,18,if(on)0xff317d72.toInt() else 0xff976337.toInt(),3f)
        }else{
            brass(u,v,15f)
            if(n.kind==Room.WINCH){
                val phase=if(motion&&g.occupied[i])g.tick*.18 else 0.0
                val count=if(n.decay==0)12 else 4
                for(j in 0 until count){
                    val a=phase+j*PI*2/count
                    dot(u+cos(a).toFloat()*14,v+sin(a).toFloat()*14,if(count==4)3f else 1.6f,gold)
                }
            }
            if(n.kind==Room.RELAY||n.kind==Room.WINCH){
                val f=if(n.decay>1&&on)g.remaining[i].toFloat()/n.decay else g.charge[i].toFloat()/n.duration
                arc(u,v,11f,-90f,360f*f,3f,if(on)teal else gold)
                if(n.kind==Room.WINCH && n.duration>1 && g.occupied[i]){
                    // A working keeper covers the inner dial. Leave a second
                    // gauge around the feet until the winch is released.
                    arc(u,v,18.5f,2f,176f,4.8f,ink)
                    arc(u,v,18.5f,2f,176f*f,3f,if(on)teal else gold)
                }
            }else{
                panel(u-11,v-12,22,22,if(on)teal else slate,4f)
                if(n.kind==Room.BEACON){
                    for(j in -1..1)line(u-9,v+6*j,u+9,v+6*j,1f,cream)
                    if(on){
                        val phase=if(motion)3f*g.tick else 0f
                        for(j in 0..3)arc(u,v,18.5f,phase+j*90,43f,3f,gold)
                    }
                }
            }
        }
        label(n.id,u,v+4,14f,if(on&&n.kind>=Room.LIFT)ink else cream)
        for(j in n.inputs.indices){
            val a=u+(j-(n.inputs.size-1)*.5f)*8
            dot(a,v+14,4f,ink);dot(a,v+14,2.6f,if(g.power[n.inputs[j]])teal else 0xff986455.toInt())
        }
    }
    private fun Canvas.room(g:Loop){
        deck()
        cables(g)
        for(a in g.actors)if(a.enabled&&a.goal>=0){
            var j=a.cell
            var dashed=false
            var guard=r.walk.size
            while(j!=a.goal&&guard-->0){
                val k=if(j==a.cell&&a.step>0)a.to else r.next(j,a.goal)
                if(k<0)break
                val door=r.door(j,k)
                if(door>=0&&!g.power[door]&&(a.step==0||j!=a.cell))dashed=true
                val f=if(dashed).45f else 1f
                line(x(j),y(j),x(j)+(x(k)-x(j))*f,y(j)+(y(k)-y(j))*f,if(details&&focus==a.slot)5f else 2.4f,actors[a.slot])
                j=k
            }
        }
        for(i in r.nodes.indices)works(g,i)
        for(a in g.actors)if(a.enabled){
            var rank=0;var total=0
            for(b in g.actors)if(b.enabled&&a.cell==b.cell&&a.step==b.step){if(b.slot<a.slot)rank++;total++}
            val u=x(a.cell)+(x(a.to)-x(a.cell))*a.step/Loop.STEP+(rank-(total-1)*.5f)*16
            val v=y(a.cell)+(y(a.to)-y(a.cell))*a.step/Loop.STEP
            val color=actors[a.slot]
            val tape=s.tapes[a.slot]
            if(a.goal>=0&&a.cell!=a.goal)arc(x(a.goal),y(a.goal),17.5f,-90f,360f,1.8f,color)
            if(a.cursor<tape.size&&tape.cell[a.cursor]>=0&&tape.tick[a.cursor]-g.tick<65){
                val target=tape.cell[a.cursor]
                arc(x(target),y(target),17.5f,-90f,165f,2f,0xaffff6dd.toInt())
            }
            save();translate(u,v+5)
            if(total>1)scale(.76f,.76f)
            val stride=if(motion&&a.step>0)sin(a.step*PI/6).toFloat()*2 else 0f
            p.color=0x88041221.toInt()
            drawOval(-12f,-4f,12f,4f,p)
            for(j in -1..1 step 2)panel(j*4-2,-5+stride*j,5,6,ink,2f)
            p.color=ink;p.style=Paint.Style.STROKE;p.strokeWidth=3f;drawPath(cape,p)
            p.style=Paint.Style.FILL;p.color=color;drawPath(cape,p)
            val dx=if(a.facing==1)4 else if(a.facing==3)-4 else 0
            val hand=if(a.mode==Loop.WORK&&motion)sin(g.tick*.42).toFloat()*4 else 0f
            val lantern=if(dx<0)-10 else 10
            line(0f,-10f,lantern.toFloat(),-9f+hand,4f,ink)
            dot(lantern,-9+hand,5.5f,0x55ffbc50)
            panel(lantern-2,-12+hand,5,6,cream,1f)
            dot(0,-18,9f,ink);dot(0,-18,7.8f,color)
            if(a.facing!=0){
                dot(dx,-17,5.5f,ink)
                dot(dx+1,-18,1.3f,cream);dot(dx-2,-18,1.3f,cream)
            }
            panel(-10,-24,20,4,color)
            when(a.slot){
                1->dot(0,-27,3.5f,color)
                2->panel(-5,-30,10,7,color,1f)
                3->{dot(-4,-26,3f,color);dot(4,-26,3f,color)}
            }
            label(marks[a.slot],0,-3,9f,ink)
            val id=r.at[a.cell]
            if(id>=0&&a.step==0&&rank==0){
                dot(13,1,7.5f,ink)
                label(r.nodes[id].id,13,5,11f,if(g.power[id])teal else cream)
            }
            if(a.blocked>=0){panel(-6,-41,12,12,rust,2f);line(-3f,-38f,-3f,-32f,2f,ink);line(3f,-38f,3f,-32f,2f,ink)}
            restore()
        }
    }
    private fun Canvas.reader(g:Loop){
        panel(6,368,348,150,slate)
        for(i in 0..6)label(ticks[i*5],53+i*47,384,12f)
        for(n in r.nodes)if(n.kind==Room.TIDE){
            var t=-n.phase
            while(t<900){
                if(t+n.duration>0)line(53+max(0,t)*282f/900,388f,53+min(900,t+n.duration)*282f/900,388f,3f,actors[1])
                t+=n.period
            }
        }
        for(i in 0..3){
            val ty=403+31*i
            val color=if(s.muted[i])0xff89a0ac.toInt() else actors[i]
            if(i==focus&&details)dot(28,ty,13f,ink)
            label(if(s.muted[i])"×" else marks[i],28,ty+4,14f,color)
            panel(53,ty-8,282,16,ink,4f)
            val tape=s.tapes[i]?:continue
            if(tape.size>0)line(53+tape.tick[0]*282f/900,ty.toFloat(),335f,ty.toFloat(),2f,color)
            var start=0
            val history=s.history[i]
            while(start<s.world.tick){
                val kind=history[start].toInt()
                var end=start+1
                while(end<s.world.tick&&history[end]==history[start])end++
                val u=53+start*282f/900
                val v=53+end*282f/900
                when(kind){
                    Loop.WORK->line(u,ty.toFloat(),v,ty.toFloat(),10f,color)
                    Loop.WALK->{var k=u;while(k<v){line(k,ty.toFloat(),min(v,k+3),ty.toFloat(),5f,color);k+=6}}
                    Loop.BLOCKED->{
                        line(u,ty.toFloat(),v,ty.toFloat(),10f,rust)
                        var k=u;while(k<v){line(k,ty+5f,k+3,ty-5f,2f,ink);k+=7}
                    }
                }
                start=end
            }
            for(j in 0 until tape.size){
                val u=53+tape.tick[j]*282f/900
                val cell=tape.cell[j]
                val symbol=if(cell<0)"Ⅱ" else if(r.at[cell]>=0)r.nodes[r.at[cell]].id else "•"
                dot(u,ty,8.5f,color)
                label(symbol,u,ty+4,11f,ink)
            }
        }
        val now=53+g.tick*282f/900
        line(now,389f,now,512f,1.5f,cream);dot(now,389,3.7f,cream)
    }
    fun Canvas.paragraph(text:String,baseline:Int){
        var line="";var y=baseline
        p.textSize=16f
        for(word in text.split(' ')){
            if(p.measureText(line+" "+word)>280){label(line,180,y,16f);line="";y+=22}
            line=if(line.isEmpty())word else "$line $word"
        }
        label(line,180,y,16f)
    }
    private var endingAt=0L
    private fun Canvas.harbor(x:Float,y:Float,lit:Boolean){
        save();translate(x,y)
        val f=if(!lit||!motion)1f else ((System.nanoTime()-endingAt)/3400000000f).coerceIn(0f,1f)
        val sweep=-132f+f*264f
        for(j in 0..13){
            val a=-132f+j*20
            val h=(j*19%32).toFloat()
            panel(a-9,17-h,18,10+h,0xff183742.toInt(),2f)
            panel(a+2,11-h,4,10,0xff183742.toInt(),1f)
            if(lit&&a<sweep){
                panel(a-5,21-h,3,4,gold,1f)
                panel(a+1,21-h,3,4,cream,1f)
            }
        }
        for(j in 0..6)line(-139f,26f+4*j,139f,26f+4*j,3.5f,if(j%2==0)slate else 0xff244f60.toInt())
        for(j in 0..19){
            val a=-129f+(j*31+f*25)%245
            val b=30f+j*11%20
            line(a,b,a+5+j%7,b,1.6f,0x744fadb1)
        }
        for(j in -1..1 step 2){
            val a=j*(100f-f*26)
            val answer=lit&&sweep>=a
            val bob=if(lit&&motion)sin(f*21+j)*1.4f else 0f
            save();translate(a,bob)
            panel(-15,27,30,7,0xff081823.toInt())
            panel(-14,27,28,2,rust)
            panel(-5,21,12,6,cream,1.5f)
            panel(-3,22,7,3,slate,1f)
            line(0f,26f,0f,9f,1.7f,cream)
            line(0f,12f,j*7f,14f,3f,rust)
            if(answer){
                dot(0,9,10f,0x45ffde71)
                for(k in 0..3)line(-6f+k,37f+k*3,6f-k,37f+k*3,1.6f,gold)
            }
            dot(0,9,if(answer)4f else 2f,if(answer)cream else gold)
            restore()
        }
        for(i in 0..5)panel(-13-i,-13+i*7,26+i*2,8,if(i%2==0)rust else cream,1f)
        panel(-21,-18,42,5,slate)
        brass(0f,-29f,15f)
        for(j in -2..2)line(-9f,-29f+3*j,9f,-29f+3*j,1f,teal)
        if(lit){
            for(j in -4..4)line(0f,-29f,sweep,10f+4*j,4f,0x53ffe788)
            for(j in 0..3)arc(0f,-29f,17f,f*180+j*90,53f,2f,gold)
            dot(0,-29,10f,0x78ffdb6a)
        }
        dot(0,-29,5f,gold)
        restore()
    }
    fun Canvas.menus(g:Loop){
        for(b in buttons)b.setEmpty()
        drawColor(0xc207151e.toInt())
        panel(12,46,336,551,ink,20f)
        when(page){
            8->{
                label("GAME 41",180,86,17f,teal)
                label("The Fourth Keeper",180,124,32f,cream);harbor(180f,190f,false)

                label("Thirty seconds to light the coast.",180,263,16f)
                key(2,"Enter the clock room",35,284,290,52,gold)
                key(15,"Choose floor",35,344,290,52)
                key(23,"How to play",35,404,290,52)
            }
            0->{
                if(g.won&&r.floor==12){
                    label("The coast is alight",180,86,25f,gold)
                    harbor(180f,153f,true)
                }else label(if(g.won)"Lift ready" else "Thirty seconds",180,129,27f,gold)
                paragraph(if(g.won)"${s.playing()} ${if(s.playing()==1)"echo" else "echoes"}   •   ${timeLabel(g.tick)}" else s.unfinished(),if(g.won&&r.floor==12)229 else 186)
                if(g.won)key(24,if(r.floor==12)"All floors" else "Next floor",35,253,290,53,gold)
                else key(6,"Keep & rewind",35,253,290,53,gold)
                key(8,"Review",35,320,290,51)
                key(3,"Retry",35,387,290,51)
                key(15,"Floors",35,454,290,51)
            }
            1->{
                label("THE FOURTH KEEPER",180,101,25f,gold)
                label("Floor ${r.floor}   •   ${r.title}",180,132,16f)
                key(2,"Continue",28,158,304,48,teal)
                key(15,"Floors",28,218,147,48)
                key(13,"Hint",185,218,147,48)
                key(7,"Reset room",28,279,147,48)
                key(23,"How to play",185,279,147,48)
                key(16,if(sound)"Music & cues" else "Cues off",28,340,147,48)
                key(17,if(sea)"Rain on" else "Rain off",185,340,147,48)
                key(18,if(motion)"Full motion" else "Less motion",28,401,147,48)
                key(19,if(assist)"Guide on" else "Guide off",185,401,147,48)
                key(8,"Review attempt",28,471,304,50)
            }
            3->{
                label("The lighthouse",180,109,24f,gold)
                for(i in 0..11)key(71+i,(i+1).toString()+if(s.solved(i+1))" ✓" else "",31+101*(i%3),149+77*(i/3),94,62,if(r.floor==i+1)teal else slate)
                for(i in 0..1){
                    val f=r.floor
                    if(s.fastest[i][f]>=0)label((if(i==0)"Best" else "Assisted")+"   •   "+s.fewest[i][f]+" echoes   •   "+timeLabel(s.fastest[i][f]),180,470+22*i,14f)
                }
                key(1,"Back",32,516,296,54)
            }
            4->{
                label("Echo tapes",180,105,26f,gold)
                for(i in 1..3){
                    val y=149+(i-1)*102
                    label("Keeper "+marks[i],180,y,15f,actors[i])
                    if(s.tapes[i]!=null){
                        key(50+i,if(s.muted[i])"Enable" else "Mute",22,y+12,89,48)
                        key(30+i,"Delete",118,y+12,92,48)
                        if(s.tapes[0].size>0)key(40+i,"Replace",218,y+12,116,48)
                    }else label("Empty",180,y+46,15f)
                }
                key(11,"Undo echo",22,456,150,50)
                key(2,"Return",180,456,150,50,teal)
                label("Changes restart this loop.",180,548,15f)
            }
            5->{
                label("Confirm",180,164,25f,gold)
                paragraph(when(confirm){9->"Keep live orders before ${timeLabel(cursor)} and resume as assisted practice?"
                    in 31..33->"Delete keeper ${marks[confirm-30]} and retry?"
                    else->"Replace keeper ${marks[confirm-40]} with this walk and rewind?"},219)
                key(21,"Confirm",35,334,290,54,teal);key(22,"Cancel",35,406,290,54)
            }
            6->{
                label("Hint $hint / 3",180,145,25f,gold);paragraph(help,208)
                key(14,"Next hint",35,403,290,52)
                key(2,"Return",35,471,290,52,teal)
            }
            7->{
                label("Wind back time",180,121,24f,gold)
                paragraph("Tap a floor or winch. Wait releases a job. Keep saves your orders. Your echo keeps its last order until the clock ends.",182)
                paragraph("Start lets echoes go first. Tap a portrait to see its path. Drag the ruler in Review to change a decision.",295)
                label("Dots walk   •   Bars work   •   Stripes wait",180,410,14f,teal)
                label("Blue marks show low tide",180,434,14f,actors[1])
                key(2,"Play",35,466,290,52,teal)
            }
        }
    }
    override fun onDraw(c:Canvas)=with(c){
        scale(width/360f,height/640f);drawColor(ink)
        for(b in buttons)b.setEmpty()
        val g=shown
        label(r.title,122,33,19f)
        key(1,"Pause",269,9,82,42)
        val blurb=if(details)msg else heading
        p.textSize=14f
        label(blurb,180,66,min(14f,4648f/max(1f,p.measureText(blurb))),gold)
        val sub=if(details)follow else if(s.assisted)"Assisted practice   •   "+timeLabel(g.tick) else timeLabel(g.tick)
        p.textSize=13f
        label(sub,180,85,min(13f,4316f/max(1f,p.measureText(sub))),cream)
        if(page!=8){room(g);reader(g)}
        if(page==2){
            key(2,"Return",8,526,98,46);key(10,"Replay",115,526,101,46)
            label(timeLabel(g.tick),282,555,19f,gold)
            if(s.canBranch(cursor))key(9,"Practice from here",8,581,344,48,teal)
            else{
                panel(8,581,344,48,slate)
                label(if(cursor>s.world.tick)"Preview only" else "Slide back to practice",180,610,15f)
            }
        }else{
            key(4,"Start",8,525,76,46);key(5,"Wait",89,525,76,46)
            key(3,"Retry",170,525,80,46);key(8,"Review",255,525,97,46)
            if(guiding&&guide.keep)panel(5,578,184,54,cream,11f)
            key(6,"Keep & rewind",8,581,178,48,gold);key(12,"Tapes",192,581,76,48);key(20,if(details)"Done" else "Inspect",273,581,79,48)
        }
        if(page==8)drawColor(ink)
        if(page!=2&&(page!=0||g.won||g.timeout))menus(g)
        if(measuring=="pace"&&page==0)trace("F ${System.nanoTime()} ${r.floor} ${s.playing()+1} ${g.tick}")
        if(pending>0){
            trace("DRAW $pending ${System.nanoTime()} ${g.tick}")
            pending=0
            // Some Nougat display drivers publish the previous release fence.
            // Repeat the same review frame for a conservative display-time bound.
            if(measuring=="seek"){repeats=3;postInvalidateOnAnimation()}
        }else if(repeats>0){
            trace("REDRAW $serial ${System.nanoTime()} ${g.tick}")
            if(--repeats>0)postInvalidateOnAnimation()
        }
    }
}
