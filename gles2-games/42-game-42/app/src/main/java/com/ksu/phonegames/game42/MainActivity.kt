package com.ksu.phonegames.game42

import android.app.Activity
import android.os.Bundle
import android.opengl.GLSurfaceView
import android.view.*
import android.graphics.*
import kotlin.math.*

@Suppress("DEPRECATION")
class MainActivity:Activity(){
    private lateinit var gl:GLSurfaceView
    internal lateinit var hud:Dash
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        val drive=Drive()
        val scene=Scene(drive)
        gl=GLSurfaceView(this).apply{
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8,8,8,0,24,0)
            setRenderer(scene)
            renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        setContentView(gl)
        hud=Dash(this,gl,drive,scene)
        addContentView(hud,WindowManager.LayoutParams(-1,-1))
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus)window.decorView.systemUiVisibility=5894
        else if(::hud.isInitialized)hud.interrupt()
    }
    override fun onResume(){super.onResume();gl.onResume();hud.run(true)}
    override fun onPause(){hud.interrupt();hud.run(false);gl.onPause();super.onPause()}
    override fun onDestroy(){hud.motor.release();super.onDestroy()}
    override fun onBackPressed(){if(!hud.back())super.onBackPressed()}
}

internal class Dash(val host:MainActivity,val gl:GLSurfaceView,val d:Drive,val scene:Scene):View(host),Choreographer.FrameCallback{
    val motor=Motor(host)
    private val pref=host.getSharedPreferences("harbor",0)
    private var mute=pref.getBoolean("mute",false)
    private var quiet=false
    private var practice=false
    private val names=arrayOf("Compact","Coupe","Van")
    private var selected=pref.getInt("car",0)
    private var nav=""
    private var timer=""
    private var result=""
    private val pump=Choreographer.getInstance()
    private var next=0L
    private var running=false
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
        textAlign=Paint.Align.CENTER
    }
    private val cream=0xfffff2d5.toInt()
    private val navy=0xef102738.toInt()
    private val mint=0xff6fedd3.toInt()
    private val orange=0xffffa459.toInt()
    private val fade=0xc320384d.toInt()
    private val buttons=Array(80){RectF()}
    private var left=-1;private var right=-1;private var key=-1;private var target=-1
    private var origin=0f;private var dragX=0f;private var dragY=0f
    private var mirror=pref.getBoolean("mirror",false)
    private var gain=pref.getFloat("gain",1f).toDouble()
    private val pad=d.controls
    private val speedText=Array(220){it.toString()}
    private val modes=arrayOf("Road test","Wireframe","Collision","Finished")
    private var line1="";private var line2="";private var line3=""
    private var lastStatus=0L
    init{d.garage(selected);d.traffic(42)}
    private fun sound(){motor.active(running&&!mute&&d.screen==0)}
    fun run(on:Boolean){
        running=on;sound();pump.removeFrameCallback(this);next=0
        if(on)pump.postFrameCallback(this)else scene.perf.flush()
    }
    override fun doFrame(ns:Long){
        if(!running)return
        pump.postFrameCallback(this)
        synchronized(d){
            val start=System.nanoTime()
            d.pump(ns)
            if(d.screen==0){
                motor.update(d.player)
                if(d.race.done)finishRace()
            }
            d.simUs+=(System.nanoTime()-start)/1000
            if(ns<next-4_000_000L)return
            next=ns+33_333_333L
            if(ns-lastStatus>=180_000_000L){
                lastStatus=ns
                val p=d.player
                val r=d.race
                val gate=r.next()
                if(r.id!=0){
                    timer=if(r.practice)"Practice" else time(r.total())
                    val u=(gate?.x?:r.bx)-p.x;val v=(gate?.z?:r.bz)-p.z
                    val angle=Chase.wrap(atan2(u,-v)-p.yaw)
                    val arrow=when{abs(angle)>2.45->"Turn back";angle<-.23->"←";angle>.23->"→";else->"↑"}
                    val name=gate?.name?:when{
                        r.id==5&&r.inbound==r.outbound->"Use another road"
                        r.hold>0->"Hold still"
                        r.id==2->"Reverse into bay"
                        else->"Park inside"
                    }
                    nav="$arrow  $name   ${hypot(u,v).roundToInt()} m"
                }
                if(d.screen==2||d.mode==2){
                    line1="Deck "+p.deck+"    Ground "+p.material+"    Contacts "+p.contacts+" / "+p.candidates
                    line2="Yaw "+(p.yawRate*57).toInt()+"°/s    Side "+(p.lateralSpeed()*10).toInt()/10.0+"    Slip "+(100*p.slip).toInt()+"%"
                    line3="Wheel "+(p.steer*57).toInt()+"°    Gas "+(p.gas*100).toInt()+"    Brake "+(p.brake*100).toInt()
                }
            }
        }
        invalidate()
        gl.requestRender()
    }
    private fun time(t:Int)="${t/60}.${(t%60)*10/60}s"
    private fun begin(i:Int){
        d.event(i,selected,practice)
        if(i==0&&!quiet)d.traffic(42)
        page(0)
        lastStatus=0L
        scene.perf.event("drive id=$i car=$selected practice=$practice")
    }
    private fun finishRace(){
        val r=d.race
        val score=r.total()
        val k="v1.${r.id}.${d.model}"
        val best=pref.getInt(k,Int.MAX_VALUE)
        result=if(r.practice)"Practice • ${r.why}" else if(score<best)"Personal best" else "Best "+time(best)
        if(!r.practice&&score<best){
            val edit=pref.edit().putInt(k,score)
            for(i in 0 until r.size)edit.putInt("$k.$i",r.splits[i])
            edit.apply()
        }
        scene.perf.event("result id=${r.id} ticks=$score practice=${r.practice} contact=${r.marks} out=${r.outbound} back=${r.inbound}")
        page(4)
    }
    private fun clear(){
        left=-1;right=-1;key=-1;target=-1
        pad.clear();pad.reverse=d.player.reverse
    }
    private fun page(n:Int){
        clear();d.page(n);sound();for(b in buttons)b.setEmpty()
        invalidate()
    }
    fun interrupt()=synchronized(d){if(d.screen==0)page(1)else clear()}
    fun back():Boolean=synchronized(d){
        when(d.screen){0->page(1);1->page(0);4->page(3);else->page(1)}
        true
    }
    private fun act(id:Int){
        when(id){
            1->page(1)
            2->page(0)
            3->begin(0)
            4->{if(d.recover())page(0)}
            5->pad.reverse=!pad.reverse
            6->pad.look=false
            7->{d.race.invalidate("Inspection");page(2)}
            8->{d.advance(pad);d.blend=1.0}
            9->d.through=!d.through
            10->d.overlay=!d.overlay
            11->{mirror=!mirror;pref.edit().putBoolean("mirror",mirror).apply()}
            12->{gain=if(gain<.9)1.3 else if(gain>1.1)1.0 else .72;pref.edit().putFloat("gain",gain.toFloat()).apply()}
            13->{d.start(d.model,-170.0,0.0,45.0,Math.PI*.5);page(0)}
            14->page(3)
            15->{mute=!mute;pref.edit().putBoolean("mute",mute).apply();sound()}
            16->practice=!practice
            17->quiet=!quiet
            18->begin(d.race.id)
            in 30..36->begin(id-30)
            in 40..42->{selected=id-40;pref.edit().putInt("car",selected).apply()}
            in 20..23->d.mode=id-20
        }
    }
    private fun control(id:Int,x:Float,y:Float){
        if(left==id)pad.steer=Chase.clip((x-origin)*gain/66.0,1.0)
        if(right==id){
            val rx=if(mirror)360-x else x
            pad.hand=if(rx<216)1.0 else 0.0
            pad.gas=if(rx<216)0.0 else ((520-y)/56.0).coerceIn(0.0,1.0)
            pad.brake=if(rx<216)0.0 else ((y-534)/62.0).coerceIn(0.0,1.0)
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean=synchronized(d){
        val a=e.actionIndex;val id=e.getPointerId(a)
        val x=e.getX(a)*360/width;val y=e.getY(a)*640/height
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                val hit=buttons.indexOfFirst{it.contains(x,y)}
                if(hit>=0 && key<0){
                    key=id;target=hit
                    if(hit==6)pad.look=true
                }else if(hit<0&&d.screen==0&&y>=416){
                    if((x<180)!=mirror){
                        if(left<0){left=id;origin=x}
                    }else if(right<0)right=id
                    control(id,x,y)
                }else if(hit<0&&d.screen==2&&left<0){left=id;dragX=x;dragY=y}
            }
            MotionEvent.ACTION_MOVE->{
                for(i in 0 until e.pointerCount){
                    val p=e.getPointerId(i);val u=e.getX(i)*360/width;val v=e.getY(i)*640/height
                    if(d.screen==0)control(p,u,v)
                    if(d.screen==2&&p==left){
                        d.cam.orbit+=(u-dragX)*.014
                        d.cam.tilt=(d.cam.tilt+(v-dragY)*.027).coerceIn(-1.5,5.0)
                        d.cam.update(d.world,d.player,false,true);dragX=u;dragY=v
                    }
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                if(id==left){left=-1;pad.steer=0.0}
                if(id==right){right=-1;pad.gas=0.0;pad.brake=0.0;pad.hand=0.0}
                if(id==key){
                    val n=target;key=-1;target=-1
                    if(n==6)pad.look=false
                    if(n>=0&&buttons[n].contains(x,y)){
                        if(d.screen==2&&n==2)d.resetView()
                        act(n)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL->clear()
        }
        if(d.screen==0)d.clock.input(e.eventTime*1_000_000L,pad)
        invalidate();true
    }
    private fun Canvas.rect(x:Int,y:Int,w:Int,h:Int,c:Int,r:Float=10f){
        paint.color=c;drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r,r,paint)
    }
    private fun Canvas.txt(s:String,x:Int,y:Int,size:Int,c:Int=cream){
        paint.color=c;paint.textSize=size.toFloat();drawText(s,x.toFloat(),y.toFloat(),paint)
    }
    private fun Canvas.btn(n:Int,s:String,x:Int,y:Int,w:Int,h:Int,c:Int=navy){
        buttons[n].set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        rect(x,y,w,h,if(n==target)orange else c)
        txt(s,x+w/2,y+h/2+5,15,if(c==mint||n==target)navy else cream)
    }
    private fun Canvas.data(){
        rect(8,71,344,75,navy)
        txt(line1,180,93,14);txt(line2,180,114,14,mint);txt(line3,180,136,14)
    }
    override fun onDraw(c:Canvas)=with(c){
        scale(width/360f,height/640f)
        for(b in buttons)b.setEmpty()
        val p=d.player
        if(d.screen==0){
            rect(9,12,101,48,navy)
            txt(speedText[(abs(p.speed())*3.6).roundToInt().coerceIn(0,219)],41,46,30)
            txt("km/h",83,43,14,mint)
            btn(6,"Look back",125,12,108,48)
            btn(1,"Pause",258,12,94,48)
            if(d.mode==2)data()
            else if(d.race.id!=0){
                rect(24,71,312,39,navy)
                txt(nav,146,96,16,mint);txt(timer,287,96,16)
            }
            val sx=if(mirror)270 else 90
            val px=if(mirror)72 else 288
            rect(sx-77,497,154,63,fade,31f)
            rect(sx-65,526,130,5,0x77ffffff,3f)
            rect(sx-2,511,4,35,cream)
            val v=(pad.steer*62).toInt()
            rect(sx+v-17,511,34,35,mint,17f)
            txt("STEER",sx,585,15)
            rect(px-60,437,120,84,if(pad.gas>0)mint else fade)
            rect(px-60,535,120,84,if(pad.brake>0)orange else fade)
            txt(if(pad.reverse)"REVERSE" else "DRIVE",px,483,18,if(pad.gas>0)navy else cream)
            txt("BRAKE",px,584,18,if(pad.brake>0)navy else cream)
            val hx=if(mirror)153 else 207
            rect(hx-16,437,32,182,if(pad.hand>0)orange else fade)
            txt("H",hx,532,17)
            btn(5,if(pad.reverse)"R  →  D" else "D  →  R",sx-48,433,96,48,if(pad.reverse)mint else navy)
        }else if(d.screen==1){
            rect(15,28,330,580,navy,21f)
            txt("GAME 42",180,80,33,orange)
            btn(2,"Continue",32,100,296,50,mint)
            btn(3,"Garage",32,161,142,49,fade);btn(4,"Recover",184,161,144,49,fade)
            btn(7,"Freeze & inspect",32,224,296,49,fade)
            for(i in 0..3)btn(20+i,modes[i],32+i%2*152,288+i/2*60,144,49,if(d.mode==i)mint else fade)
            btn(11,if(mirror)"Steer right" else "Steer left",32,415,142,49,fade)
            btn(12,when(gain){1.0->"Standard";.72->"Gentle";else->"Quick"},184,415,144,49,fade)
            btn(14,"Drives & cars",32,478,144,49,mint)
            btn(18,"Restart",184,478,144,49,fade)
            txt("Hold H to slide   •   Tap D / R to shift",180,568,15)
        }else if(d.screen==3){
            rect(9,8,342,624,navy,20f)
            for(i in 0..2)btn(40+i,names[i],19+i*109,26,104,47,if(i==selected)mint else fade)
            btn(16,if(practice)"Practice" else "Timed",19,85,152,44,fade)
            btn(17,if(quiet)"Quiet free drive" else "Busy free drive",179,85,162,44,fade)
            for(i in 0..6){
                val b=pref.getInt("v1.$i.$selected",0)
                btn(30+i,Race.TITLE[i]+if(b>0)"   •   "+time(b) else "",19,143+i*56,322,48,if(i==0)mint else fade)
            }
            btn(13,"Apron",19,544,101,52,fade)
            btn(15,if(mute)"Muted" else "Sound on",129,544,101,52,fade)
            btn(1,"Back",239,544,101,52,fade)
        }else if(d.screen==4){
            val r=d.race
            rect(18,135,324,385,navy,20f)
            txt(Race.TITLE[r.id],180,191,28)
            txt(time(r.total()),180,248,40,mint)
            txt(result,180,285,18)
            txt("Contact penalty  +"+time(r.penalty),180,318,15,orange)
            btn(18,"Retry",40,350,280,57,mint)
            btn(14,"Drives & cars",40,425,280,54,fade)
        }else{
            data()
            btn(2,"Chase",8,10,100,49,mint)
            btn(8,"Tick +1",127,10,105,49)
            btn(1,"Pause",250,10,102,49)
            btn(9,if(d.through)"X-ray" else "Hidden lines",9,521,165,48)
            btn(10,if(d.overlay)"Probes on" else "Probes off",185,521,166,48)
            for(i in 0..3)btn(20+i,modes[i],4+i*89,581,86,49,if(d.mode==i)mint else navy)
        }
    }
}
