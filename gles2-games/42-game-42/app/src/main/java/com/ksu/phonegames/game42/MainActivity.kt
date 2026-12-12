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
    private var quiet=pref.getBoolean("quiet",false)
    private val guide=Guide()
    private var ghostOn=pref.getBoolean("ghost",true)
    private var lesson=if(pref.getBoolean("learned",false))-1 else 0
    private val lessonText=arrayOf("Hold DRIVE to get moving","Slide STEER as you roll","Hold BRAKE until stopped","Hold Look back","Pause and tap Recover")
    private var feedback=""
    private var until=0L
    private var lastGate=0
    private var lastPenalty=0
    private var startPractice=false
    private var detail=0
    private var totalCaption=""
    private var lastSplit=""
    private var currentRecord=Int.MAX_VALUE
    private var oldRecord=Int.MAX_VALUE
    private var fromMenu=1
    private var settingsFrom=1
    private var mapOpen=false
    private val city=Routes.streets()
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
    private var lastInstruments=0L
    init{
        d.garage(selected)
        if(!quiet)d.traffic(42)
        d.ghost.visible=ghostOn
    }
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
                if(lesson>=0)teach()
                if(d.race.done)finishRace()
            }
            d.simUs+=(System.nanoTime()-start)/1000
            if(ns<next-4_000_000L)return
            next=ns+33_333_333L
            if(ns-lastStatus>=180_000_000L){
                lastStatus=ns
                val p=d.player
                val r=d.race
                if(r.id==0){
                    val wheel=p.supported.indexOfFirst { it }
                    nav=if(wheel<0)"Airborne" else {
                        val road=d.world.roads[p.hits[wheel].id]
                        when{
                            p.deck==0&&abs(p.x)<9&&abs(p.z+150)<24->"Lower Quay"
                            else->road.name
                        }
                    }
                    timer=when(p.material){
                        World.LOOSE->"Loose"
                        World.DAMP->"Wet"
                        World.CURB->"Kerb"
                        else->if(wheel<0)"–" else "Dry"
                    }
                }else{
                    timer=if(r.practice)"Practice" else time(r.total())
                    guide.update(p,r)
                    val u=guide.x-p.x;val v=guide.z-p.z
                    val angle=Chase.wrap(atan2(u,-v)-p.yaw)
                    val arrow=when{abs(angle)>2.45->"↶";angle<-.23->"←";angle>.23->"→";else->"↑"}
                    nav=if(r.hold>0)"Hold still   ${r.hold * 100 / 60}%"
                        else "$arrow  ${guide.label}   ${hypot(u,v).roundToInt()} m"
                    if(lastPenalty<r.penalty){
                        note("Contact   +"+time(r.penalty-lastPenalty))
                        lastPenalty=r.penalty
                    }else if(lastGate<r.index){
                        lastGate=r.index
                        val t=r.splits[lastGate-1]
                        val prior=pref.getInt("${recordKey()}.${lastGate-1}",0)
                        val delta=if(prior>0)"   "+signed(t-prior) else ""
                        note("Gate $lastGate/${r.size}    "+time(t)+delta)
                    }
                }
                if(d.screen==2||d.mode==2)diagnostics()
            }
        }
        // Inputs invalidate immediately. Refresh numeric instruments at ten Hz,
        // avoiding a second full-screen surface transaction on every city frame.
        if(ns-lastInstruments>=94_000_000L||mapOpen){
            invalidate()
            lastInstruments=ns
        }
        scene.vsync=ns
        gl.requestRender()
    }
    private fun recordKey()="v1.${d.race.id}.${d.model}"
    private fun time(t:Int):String{
        val h=(t.toLong()*100+30)/60
        return "${h/100}.${h/10%10}${h%10}s"
    }
    private fun signed(t:Int)=(if(t>0)"+" else if(t<0)"−" else "±")+time(abs(t))
    private fun note(s:String){feedback=s;until=d.ticks+145}
    private fun taught(){
        lesson=-1
        pref.edit().putBoolean("learned",true).apply()
    }
    private fun teach(){
        val p=d.player
        when(lesson){
            0->if(p.gas>.12&&p.speed()>1)lesson++
            1->if(abs(p.steering)>.22&&abs(p.speed())>.5)lesson++
            2->if(p.brake>.25&&abs(p.speed())<.24)lesson++
            3->if(pad.look&&d.cam.back>1.3)lesson++
        }
    }
    private fun diagnostics(){
        val p=d.player
        val sensor=when(p.material){1->"Loose";2->"Damp";3->"Curb";else->"Asphalt"}
        fun mat(i:Int)=if(!p.supported[i])"air" else when(p.hits[i].material){1->"grit";2->"wet";3->"lip";else->"dry"}
        fun one(x:Double)=(x*10).roundToInt()/10.0
        when(detail){
            0->{
                line1="Drive    ${one(p.speed())} m/s    Side ${one(p.lateralSpeed())} m/s"
                line2="Yaw ${(p.yawRate*57).toInt()}°/s    Wheel ${(p.steer*57).toInt()}°    Slip ${(100*p.slip).toInt()}%"
                line3="Gas ${(p.gas*100).toInt()}%    Brake ${(p.brake*100).toInt()}%    Hand ${(p.hand*100).toInt()}%"
            }
            1->{
                line1="Deck ${p.deck}    $sensor    Wheels ${p.supported.count { it }}/4"
                line2="Front  L ${mat(0)}   R ${mat(1)}        Rear  L ${mat(2)}   R ${mat(3)}"
                line3="X ${one(p.x)}    Y ${one(p.y)}    Z ${one(p.z)}    Air ${one(p.airtime)} s"
            }
            2->{
                line1="${p.candidates} nearby    ${p.contacts} contacts    ${d.queue} waiting"
                val id=p.contactId[0]
                val hit=if(p.contacts==0)"No contact" else if(id<0)"Vehicle ${-id-1}" else d.world.solids[id].name
                line2="$hit    Impact ${one(p.impact)} m/s"
                val wall=d.cam.blocked
                val view=when(wall){-1->"clear";-2->"ground";else->d.world.solids[wall].name}
                line3="Camera   $view    ${one(d.cam.arm)} m"
            }
            else->{
                line1="Tick ${d.ticks}    60 Hz    Elapsed ${d.ticks/60}s"
                line2="Discarded ${d.clock.dropped/1000000} ms    Blend ${one(d.blend)}"
                line3="Event ${d.race.id}    Gates ${d.race.index}/${d.race.size}    ${d.count-1} cars"
            }
        }
    }
    private fun begin(i:Int){
        if(lesson>=0)taught()
        d.event(i,selected,practice)
        if(i==0&&!quiet)d.traffic(42)
        lastGate=0;lastPenalty=0;until=0;startPractice=practice;mapOpen=false;nav="";timer=""
        val k=recordKey()
        oldRecord=pref.getInt(k,Int.MAX_VALUE)
        if(i!=0&&!practice){
            val encoded=pref.getString("$k.ghost",null)
            if(encoded!=null)try{
                d.ghost.load(android.util.Base64.decode(encoded,android.util.Base64.NO_WRAP),i,selected,oldRecord)
            }catch(_:IllegalArgumentException){ /* damaged image, keep the time */ }
            val gold=Medals.target(i,selected,3)/60
            note("Gold ${gold}s   •   "+if(d.ghost.ready()&&ghostOn)"Ghost on" else Race.TITLE[i])
        }
        page(0)
        lastStatus=0L
        scene.perf.event("drive id=$i car=$selected practice=$practice")
    }
    private fun finishRace(){
        val r=d.race
        val score=r.total()
        val k=recordKey()
        val best=pref.getInt(k,Int.MAX_VALUE)
        val rank=Medals.rank(r.id,d.model,score)
        totalCaption=if(r.practice)"Practice" else Medals.NAME[rank]
        currentRecord=if(r.practice)best else min(best,score)
        result=when{
            r.practice->r.why.ifEmpty { "Untimed run" }
            score<best->"Personal best"+if(best==Int.MAX_VALUE)"" else "   "+signed(score-best)
            else->"Best "+time(best)+"   "+signed(score-best)
        }
        lastSplit=if(r.practice)"Try a timed run" else if(rank==3)"Gold target   "+time(Medals.target(r.id,d.model,3))
            else "${Medals.NAME[rank+1]}   "+signed(score-Medals.target(r.id,d.model,rank+1))+" over"
        if(!r.practice&&score<best){
            val edit=pref.edit().putInt(k,score)
            for(i in 0 until r.size)edit.putInt("$k.$i",r.splits[i])
            val bytes=d.ghost.save(r.id,d.model,score)
            edit.putString("$k.ghost",android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP))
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
        when(d.screen){
            0->page(1)
            1->page(0)
            2->{d.resetView();page(1)}
            3->page(fromMenu)
            4->{fromMenu=4;page(3)}
            5->page(settingsFrom)
            6->page(4)
            else->page(1)
        }
        true
    }
    private fun act(id:Int){
        when(id){
            1->{if(d.screen==2)d.resetView();page(if(d.screen==3)fromMenu else 1)}
            2->page(0)
            3->begin(0)
            4->{
                if(d.recover()){
                    if(lesson==4){taught();note("Ready   •   Explore the harbor")}
                    else note(if(d.race.id==0)"Back on the road" else "Recovered   •   Practice only")
                    page(0)
                }else {note("No safe spot yet");page(0)}
            }
            5->if(!pad.shift(d.player))note("Stop to shift")
            6->pad.look=false
            7->{d.race.invalidate("Inspection");diagnostics();page(2)}
            8->{d.advance(pad);d.blend=1.0;diagnostics()}
            9->d.through=!d.through
            10->d.overlay=!d.overlay
            11->{mirror=!mirror;pref.edit().putBoolean("mirror",mirror).apply()}
            12->{gain=if(gain<.9)1.3 else if(gain>1.1)1.0 else .72;pref.edit().putFloat("gain",gain.toFloat()).apply()}
            13->{taught();until=0;d.start(selected,-170.0,0.0,45.0,Math.PI*.5);page(0)}
            14->{fromMenu=d.screen;page(3)}
            15->{mute=!mute;pref.edit().putBoolean("mute",mute).apply();sound()}
            16->practice=!practice
            17->{quiet=!quiet;pref.edit().putBoolean("quiet",quiet).apply()}
            18->{selected=d.model;practice=startPractice;begin(d.race.id)}
            19->{settingsFrom=d.screen;page(5)}
            24->{ghostOn=!ghostOn;d.ghost.visible=ghostOn;pref.edit().putBoolean("ghost",ghostOn).apply()}
            25->{begin(0);lesson=0}
            26->taught()
            27->{detail=(detail+1)%4;diagnostics()}
            28->page(settingsFrom)
            29->page(6)
            37->page(4)
            38->mapOpen=!mapOpen
            in 30..36->begin(id-30)
            in 40..42->{selected=id-40;pref.edit().putInt("car",selected).apply()}
            in 20..23->{d.mode=id-20;diagnostics()}
        }
    }
    private fun control(id:Int,x:Float,y:Float){
        if(left==id)pad.steer=Chase.clip((x-origin)*gain/66.0,1.0)
        if(right==id){
            val rx=if(mirror)360-x else x
            pad.hand=if(rx in 181f..224f)1.0 else 0.0
            pad.gas=if(rx<225)0.0 else ((520-y)/56.0).coerceIn(0.0,1.0)
            pad.brake=if(rx<225)0.0 else ((y-534)/62.0).coerceIn(0.0,1.0)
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
        txt(s,x+w/2,y+h/2+5,15,if(c==mint||c==orange||n==target)navy else cream)
    }
    private fun Canvas.data(){
        rect(8,71,344,77,navy)
        txt(line1,180,92,14);txt(line2,180,114,14,mint);txt(line3,180,136,14)
    }
    private fun Canvas.map(){
        save()
        rect(16,116,328,294,navy,18f)
        translate(180f,319f)
        scale(.53f,.53f)
        paint.strokeCap=Paint.Cap.ROUND
        for(links in city)for(i in 1 until links.size){
            val a=links[i-1];val b=links[i]
            paint.strokeWidth=7f;paint.color=if(a[1]>1)orange else 0xff6890a3.toInt()
            drawLine(a[0].toFloat(),a[2].toFloat(),b[0].toFloat(),b[2].toFloat(),paint)
        }
        paint.strokeCap=Paint.Cap.BUTT
        paint.color=cream
        drawCircle(0f,-282f,9f,paint)
        val g=d.race.next()
        if(d.race.id!=0){
            paint.color=0xffffd059.toInt()
            drawCircle((g?.x?:d.race.bx).toFloat(),(g?.z?:d.race.bz).toFloat(),11f,paint)
        }
        val p=d.player
        translate(p.x.toFloat(),p.z.toFloat());rotate(Math.toDegrees(p.yaw).toFloat())
        paint.color=mint;drawCircle(0f,0f,10f,paint)
        paint.strokeWidth=5f;drawLine(0f,0f,0f,-23f,paint)
        restore()
        txt("N ↑",42,145,13,mint)
        txt("Tower",180,156,12)
        txt("Quay",180,400,12)
    }
    override fun onDraw(c:Canvas)=with(c){
        scale(width/360f,height/640f)
        for(b in buttons)b.setEmpty()
        val p=d.player
        if(d.screen==0){
            rect(9,12,101,48,navy)
            txt(speedText[(abs(p.speed())*3.6).roundToInt().coerceIn(0,219)],41,46,30)
            txt("km/h",83,51,12,mint)
            txt(if(pad.reverse)"R" else "D",83,33,19,if(pad.reverse)orange else mint)
            btn(6,"Look back",125,12,108,48)
            btn(1,"Pause",258,12,94,48)
            if(lesson>=0){
                rect(9,70,342,59,navy)
                txt("START HERE    •    ${lesson+1} / 5",134,91,12,orange)
                txt(lessonText[lesson],134,115,16)
                btn(26,"Skip",262,78,80,43,fade)
            }else if(d.mode==2)data()
            else if(d.race.id!=0){
                rect(24,71,312,39,navy)
                txt(nav,134,96,16,mint);txt(timer,285,96,15)
            }
            if(lesson<0&&d.mode!=2&&d.race.id==0&&d.ticks>=until&&!mapOpen&&nav.isNotEmpty()){
                rect(68,71,224,31,navy)
                txt(nav,151,92,15,cream)
                txt(timer,255,92,14,if(p.material==World.ASPHALT)mint else orange)
            }
            if(d.ticks<until&&lesson<0&&d.mode!=2){
                val y=if(d.race.id==0)71 else 115
                rect(48,y,264,33,navy);txt(feedback,180,y+22,14,orange)
            }
            if(lesson<0){
                if(mapOpen)map()
                btn(38,if(mapOpen)"Close" else "Map",9,365,68,44)
            }
            val sx=if(mirror)270 else 90
            val px=if(mirror)72 else 288
            val bar=if(left<0)sx else if(mirror)origin.roundToInt().coerceIn(262,280) else origin.roundToInt().coerceIn(80,98)
            rect(bar-77,497,154,63,fade,31f)
            rect(bar-65,526,130,5,0x77ffffff,3f)
            rect(bar-2,511,4,35,cream)
            val v=(pad.steer*62).toInt()
            rect(bar+v-17,511,34,35,mint,17f)
            txt("STEER",sx,585,15,if(lesson==1)orange else cream)
            rect(px-60,437,120,84,if(pad.gas>0)mint else fade)
            rect(px-60,535,120,84,if(pad.brake>0)orange else fade)
            if(pad.gas>0)rect(px-51,506,(102*pad.gas).roundToInt(),5,navy)
            if(pad.brake>0)rect(px-51,601,(102*pad.brake).roundToInt(),5,navy)
            txt(if(pad.reverse)"REVERSE" else "DRIVE",px,483,18,if(pad.gas>0)navy else cream)
            txt("BRAKE",px,584,18,if(pad.brake>0)navy else cream)
            val hx=if(mirror)153 else 207
            rect(hx-17,437,34,182,if(pad.hand>0)orange else fade)
            txt("H",hx,532,17)
            btn(5,if(pad.reverse)"R • REV" else "D • DRIVE",sx-48,433,96,48,if(pad.reverse)orange else navy)
        }else if(d.screen==1){
            rect(15,28,330,580,navy,21f)
            txt(if(lesson==4)"Tap Recover" else "GAME 42",180,79,30,orange)
            btn(2,"Continue",32,100,296,50,mint)
            btn(3,"Garage",32,161,142,49,fade);btn(4,"Recover",184,161,144,49,if(lesson==4)mint else fade)
            btn(7,"Freeze & inspect",32,224,296,49,fade)
            for(i in 0..3)btn(20+i,modes[i],32+i%2*152,288+i/2*60,144,49,if(d.mode==i)mint else fade)
            btn(19,"Settings",32,415,142,49,fade)
            btn(25,"First drive",184,415,144,49,fade)
            btn(14,"Drives & cars",32,478,144,49,mint)
            btn(18,"Restart",184,478,144,49,fade)
            txt(if(d.race.id!=0&&!d.race.practice)"Recover or inspect ends a timed attempt" else "Hold H to slide   •   Tap D / R to shift",180,568,14)
        }else if(d.screen==3){
            rect(9,8,342,624,navy,20f)
            for(i in 0..2)btn(40+i,names[i],19+i*109,26,104,47,if(i==selected)mint else fade)
            btn(16,if(practice)"Practice" else "Timed",19,85,152,44,fade)
            btn(17,if(quiet)"Quiet free drive" else "Busy free drive",179,85,162,44,fade)
            for(i in 0..6){
                val b=pref.getInt("v1.$i.$selected",0)
                if(i==0)btn(30,"Free Drive",19,143,322,48,mint)
                else{
                    val title=Race.TITLE[i]
                    val subtitle=if(b>0)"${Medals.NAME[Medals.rank(i,selected,b)]}   ${time(b)}" else "Gold   ${Medals.target(i,selected,3)/60}s"
                    val y=143+i*56
                    btn(30+i,"",19,y,322,48,fade)
                    paint.textAlign=Paint.Align.LEFT;txt(title,32,y+30,16)
                    paint.textAlign=Paint.Align.RIGHT;txt(subtitle,329,y+30,14,orange)
                    paint.textAlign=Paint.Align.CENTER
                }
            }
            btn(13,"Apron",19,544,101,52,fade)
            btn(19,"Settings",129,544,101,52,fade)
            btn(1,"Back",239,544,101,52,fade)
        }else if(d.screen==4){
            val r=d.race
            rect(18,87,324,468,navy,20f)
            txt(Race.TITLE[r.id],180,136,27)
            txt(totalCaption,180,174,21,orange)
            txt(if(r.practice)"Complete" else time(r.total()),180,226,39,mint)
            txt(result,180,264,18)
            txt(lastSplit,180,293,15)
            txt("Contact penalty  +"+time(r.penalty),180,322,15,orange)
            btn(18,"Retry",40,350,280,57,mint)
            btn(14,"Drives & cars",40,425,280,54,fade)
            btn(29,"Splits & medals",40,490,280,46,fade)
        }else if(d.screen==5){
            rect(16,45,328,550,navy,20f)
            txt("Driver settings",180,98,25)
            btn(11,if(mirror)"Steer right" else "Steer left",34,130,142,52,fade)
            btn(12,when{gain<.9->"Gentle";gain>1.1->"Quick";else->"Standard"},184,130,142,52,fade)
            btn(15,if(mute)"Muted" else "Sound on",34,200,142,52,fade)
            btn(24,if(ghostOn)"Ghost on" else "Ghost off",184,200,142,52,fade)
            txt("Slide farther to steer harder.",180,298,16)
            txt("Drag up for power, down to brake.",180,327,16)
            txt("H locks the rear wheels.",180,356,16)
            txt("D / R changes gear after a stop.",180,385,16)
            btn(25,"Repeat first drive",34,435,292,50,fade)
            btn(28,"Done",34,510,292,52,mint)
        }else if(d.screen==6){
            val r=d.race
            rect(16,45,328,550,navy,20f)
            txt(Race.TITLE[r.id],180,93,24)
            for(rank in 1..3){
                val x=82+(rank-1)*98
                txt(Medals.NAME[rank],x,135,15,orange)
                txt(time(Medals.target(r.id,d.model,rank)),x,161,17)
            }
            txt(if(currentRecord==Int.MAX_VALUE)"No timed best" else "Personal best   "+time(currentRecord),180,202,18,mint)
            for(i in 0 until r.size){
                txt(r.gates[i].name,108,250+i*34,15)
                txt(time(r.splits[i]),252,250+i*34,15,orange)
            }
            btn(37,"Done",34,510,292,52,mint)
        }else{
            data()
            btn(2,"Chase",8,10,100,49,mint)
            btn(8,"Tick +1",127,10,105,49)
            btn(1,"Pause",250,10,102,49)
            btn(27,"Data   ${detail+1} / 4",104,462,152,46)
            btn(9,if(d.through)"X-ray" else "Hidden lines",9,521,165,48)
            btn(10,if(d.overlay)"Probes on" else "Probes off",185,521,166,48)
            for(i in 0..3)btn(20+i,modes[i],4+i*89,581,86,49,if(d.mode==i)mint else navy)
        }
    }
}
