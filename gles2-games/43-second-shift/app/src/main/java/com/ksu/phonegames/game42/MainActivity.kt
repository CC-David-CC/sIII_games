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
        val drive=Shift(this)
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
    override fun onDestroy(){hud.close();super.onDestroy()}
    override fun onBackPressed(){if(!hud.back())super.onBackPressed()}
}

internal class Dash(val host:MainActivity,val gl:GLSurfaceView,val d:Shift,val scene:Scene):View(host),Choreographer.FrameCallback {
    val motor=Motor(host)
    private val pref=host.getSharedPreferences("second",0)
    private var mute=pref.getBoolean("mute",false)
    private val pump=Choreographer.getInstance()
    private val c get()=d.city
    private var running=false
    private var next=0L
    private var last=0L
    private var stats=""
    private var extras=false
    private var text=""
    private var counts=LongArray(88)
    private var timing=LongArray(60)
    private var samples=0
    private var prev=0L
    private var records=listOf<CityStore.Entry>()
    private var page=0
    private var compare=-1
    private var installing=0
    private var grab=-1
    private var gas=-1
    private var orbit=-1
    private var hand=-1
    private var rear=-1
    private var tap=-1
    private var key=-1
    private var ox=0f
    private var oy=0f
    private val rect=Array(60){RectF()}
    private val cream=0xfffff2d3.toInt()
    private val navy=0xf1102335.toInt()
    private val dark=0xee183649.toInt()
    private val mint=0xff7ce6cf.toInt()
    private val orange=0xffffa35e.toInt()
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
        textAlign=Paint.Align.CENTER
    }
    private lateinit var g:Canvas
    init{d.quiet=pref.getBoolean("quiet",false)}
    private fun audio(){motor.active(running&&!mute&&d.screen==0)}
    fun run(on:Boolean){
        running=on;audio();pump.removeFrameCallback(this);next=0
        if(on)pump.postFrameCallback(this) else scene.perf.flush()
    }
    fun close(){motor.release();d.store.close()}
    fun interrupt()=synchronized(d){
        if(d.screen==0)show(1)
        d.persist()
    }
    private var blockedUntil=0
    private fun cancel(){
        blockedUntil=0
        grab=-1;gas=-1;orbit=-1;hand=-1;rear=-1;tap=-1;key=-1
        d.input.clear();d.input.reverse=d.driving&&d.player.reverse;d.footX=0.0;d.footY=0.0
        d.clock.input(System.nanoTime(),d.input)
    }
    private fun show(screen:Int){
        cancel()
        d.screen=screen;d.reset();audio()
        if(screen!=0)d.persist()
        invalidate();gl.requestRender()
    }
    fun back():Boolean=synchronized(d){
        when(d.screen){
            0->show(1)
            1->return false
            3->show(2)
            else->show(1)
        }
        true
    }
    override fun doFrame(ns:Long){
        if(!running)return
        pump.postFrameCallback(this)
        if(d.screen!=0)return
        synchronized(d){
            val start=System.nanoTime()
            d.clock.pump(ns,d)
            d.simUs+=(System.nanoTime()-start)/1000
            if(ns<next-4_000_000L)return
            next=ns+33_333_333
            motor.update(d)
            if(prev>0)timing[samples++%60]=(ns-prev)/1000
            prev=ns
            if(ns-last>=1_000_000_000){
                val b=c.policies
                val audit=StringBuilder(880)
                var active=0;var total=0L;var age=0;var vehicles=0L
                for(i in counts.indices){
                    val n=b.passes(i)-counts[i];counts[i]+=n
                    if(n>0){
                        audit.append(' ').append(i).append('/').append(b.observe(i).role).append('/').append(n).append('/').append(c.tick-b.lastTick(i))
                        active++;total+=n;age=max(age,c.tick-b.lastTick(i));if(i>=64)vehicles+=n}
                }
                val p95=timing.sorted()[56]/1000
                stats="Offline   $active nets   ${total-vehicles} people / $vehicles motor   p95 $p95 ms"
                scene.perf.event("AI ${c.tick} $active $total $vehicles $age ${d.store.queueDepth} ${d.store.lastMillis} ${c.stage} ${c.shift} ${c.player}")
                scene.perf.event("PASSES ${c.tick}$audit")
                last=ns
            }
            scene.vsync=ns
            // A late GL callback already consumes this latest tick. Posting
            // again before it takes the lock can submit the same pose twice.
            if(!scene.drawPending){
                scene.drawPending=true
                gl.requestRender()
            }
            invalidate()
        }
    }
    private fun slab(x:Int,y:Int,w:Int,h:Int,color:Int=navy){
        ink.color=color
        g.drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),10f,10f,ink)
    }
    private fun label(s:String,x:Int,y:Int,size:Int=15,color:Int=cream,w:Int=336){
        ink.color=color;ink.textSize=size.toFloat()
        val length=ink.measureText(s)
        if(length>w)ink.textSize*=w/length
        g.drawText(s,x.toFloat(),y.toFloat(),ink)
    }
    private fun btn(id:Int,s:String,x:Int,y:Int,w:Int,h:Int=43,color:Int=dark){
        rect[id].set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        val fill=if(key==id)cream else color
        slab(x,y,w,h,fill)
        label(s,x+w/2,y+h/2+5,16,if(fill==dark||fill==navy)cream else navy,w-10)
    }
    private fun paragraph(s:String,y:Int,n:Int=4){
        ink.textSize=14f
        var rest=s.replace('\n',' ')
        for(i in 0 until n){
            if(rest.isEmpty())break
            var stop=ink.breakText(rest,true,316f,null)
            if(stop<rest.length)stop=max(1,rest.lastIndexOf(' ',stop).takeIf{it>0}?:stop)
            label(rest.take(stop),180,y+i*17,14)
            rest=rest.drop(stop).trimStart()
        }
    }
    override fun onDraw(canvas:Canvas){
        g=canvas
        g.scale(width/360f,height/640f)
        for(r in rect)r.setEmpty()
        when(d.screen){
            0->play()
            1->menu()
            2->replay()
            3->ledger()
            4->options()
            5->map()
            6->finish()
            7->roles()
        }
        d.store.error?.let{slab(6,200,348,52);label("Save failed • $it",180,230,16,orange)}
    }
    private fun menu(){
        slab(12,22,336,112)
        label("H A R B O R    /    4 3",180,48,12,mint)
        label("SECOND SHIFT",180,90,40)
        label("SHIFT ${c.shift+1}    •    ${City.TITLES[c.shift]}    /    ${d.person.name}",180,117,16,orange)
        slab(12,323,336,302)
        label(d.task(),180,350,16,mint,310)
        label(if(d.original!=null)"Alternate shift • unsaved" else if(d.recovery)"Previous save unreadable • recovery slot" else c.bulletin,180,373,14,cream,310)
        btn(1,if(c.tick==0)"Start at the quay" else "Resume",24,388,312,50,mint)
        btn(2,"Street Replay",24,447,152)
        btn(3,"Switch role",184,447,152)
        btn(4,"Harbor map",24,498,152)
        btn(5,"Controls & audio",184,498,152)
        btn(6,if(d.original!=null)"Return to saved city" else "End shift",24,549,312,46,orange)
        label("Local save   /   ${max(0,d.store.durableTick)/60}s     •     Offline",180,615,12,mint)
    }
    private fun play(){
        val p=d.person
        if(c.tick<c.flashUntil&&!d.quiet){
            slab(0,0,4,640,orange);slab(356,0,4,640,orange)
        }
        val v=p.car
        slab(7,8,289,65)
        label("${p.name}    /    ${p.job}     •     ${City.TITLES[c.shift]}    +${c.score}",151,29,14,mint,270)
        label(d.task(),151,55,17,cream,273)
        btn(9,"II",302,8,51,65)
        val x=d.goalX-p.x; val z=d.goalZ-p.z
        val bearing=Chase.wrap(atan2(x,-z)-if(v>=0)d.cam.heading+d.cam.orbit+d.cam.back else d.heading)
        val arrow=when{abs(bearing)>2.55->"↓";bearing<-.24->"←";bearing>.24->"→";else->"↑"}
        btn(4,"$arrow  ${hypot(x,z).roundToInt()} m",7,80,86,42)
        if(v>=0){
            slab(261,80,92,42)
            slab(217,80,40,42,if(d.player.reverse)orange else mint)
            label(if(d.player.reverse)"R" else "D",237,108,21,navy)
            label("${(abs(d.player.speed())*3.6).roundToInt()} km/h",307,107,17)
        }
        if(c.player==3){
            slab(10,219,340,145)
            label("HARBOR DESK   /   INCIDENT "+c.incident,180,244,16,mint)
            val desk=when(c.stage){
                0->"No calls waiting"
                1->"Unit 1 available • assign"
                2->"Assigned • awaiting acknowledgment"
                3->"Unit 1 responding"
                4->"Unit 1 on scene"
                5->"Assistance complete"
                6->if(c.disputed)"Deck checked • approve" else "Review the statement"
                else->c.bulletin
            }
            label(desk,180,274,17)
            label(if(c.stage==0)"Ferry and garage open" else if(c.corrected)"Lower Quay • corrected" else "First caller • Sail Bridge",180,304,15,orange)
            label(if(c.secondCaller>=0&&!c.corrected)"Caller reports Lower Quay • tap Act" else "Use Replay for statements and unit history",180,336,14)
        }
        if(extras){
            slab(6,128,348,68)
            label(stats,180,147,13,mint)
            label("SQL ${d.store.queueDepth} queued • ${d.store.lastMillis} ms   /   ${c.policies.modelBytes()/1024} KiB • deck ${p.deck}",180,167,13)
            label("v${c.policies.generation()}  #${d.selected}   ${c.policies.passes(d.selected)} decisions   last tick ${c.policies.lastTick(d.selected)}",180,186,13)
        }
        val hint=c.approach(hypot(x,z),d.goalY-p.y)
        if(hint.isNotEmpty()){
            slab(52,339,256,35,navy)
            label(hint,180,362,17,mint,244)
        }else if(v<0&&p.pace<.1&&p.door==0&&c.player!=3&&!c.completed){
            val q=c.neighbor(p)
            if(q!=null){
                slab(52,339,256,35,navy)
                label("Nearby  •  ${q.name}   /   ${q.job}",180,362,15,mint,244)
            }
        }
        slab(14,390,332,33)
        if(d.driving&&c.tick<blockedUntil)label("Stop to shift",180,412,16,orange)
        else label(c.notice,180,412,15,cream,317)
        btn(10,c.prompt(),9,431,92)
        btn(11,if(c.completed)"End shift" else if(c.player==3)"Desk • Act" else "Act • talk",233,431,118,43,mint)
        if(d.driving){
            btn(12,if(d.player.reverse)"R • REVERSE" else "D • DRIVE",108,431,118,43,if(d.player.reverse)orange else dark)
            slab(9,502,162,90)
            label("‹    STEER    ›",90,529,15,mint)
            slab(20,552,140,5,cream);slab(84+(d.input.steer*63).toInt(),545,12,19,orange)
            btn(13,"Rear",9,598,162,37)
            btn(14,"Hold",178,484,51,146)
            slab(236,484,115,70,if(gas>=0&&d.input.gas>0)cream else mint)
            label(if(d.player.reverse)"GAS • R" else "GAS  ↑",293,524,18,navy)
            slab(236,560,115,70,orange)
            label("BRAKE  ↓",293,601,18,navy)
            if(d.input.gas>0)slab(245,541,(97*d.input.gas).roundToInt(),5,navy)
            if(d.input.brake>0)slab(245,617,(97*d.input.brake).roundToInt(),5,navy)
        }else{
            ink.color=dark;g.drawCircle(86f,552f,69f,ink)
            ink.color=mint;g.drawCircle(86f+48*d.footX.toFloat(),552f-48*d.footY.toFloat(),20f,ink)
            label("MOVE",86,513,13)
            label("RUN",86,609,13)
            slab(197,516,152,64)
            label("↔   Turn view",273,543,16)
            label("Drag across street",273,563,12,mint)
        }
    }

    private fun roles(){
        slab(10,80,340,486)
        label("WHOSE SHIFT?",180,122,25,mint)
        label("Keep the city moving",180,161)
        val names=arrayOf("Courier","Officer","Desk")
        for(i in 0..2)btn(20+i,names[i],20+108*i,176,104)
        label("Replay from the beginning of this shift",180,261,15,orange)
        label("The saved city waits while you try another role.",180,282,13)
        for(i in 0..2)btn(23+i,names[i],20+108*i,302,104,45,orange)
        label("Pick a resident in Street Replay",180,390)
        btn(26,"Take over • ${c.people[min(63,d.selected)].name}",32,410,296)
        btn(9,"Back",32,491,296)
    }
    private fun options(){
        slab(8,36,344,570)
        label("FIELD GUIDE",180,76,25,mint)
        paragraph("Walk with the circle. Drag the street to turn. Stand beside a stopped vehicle to enter. Tap Act near a destination or a neighbor. The arrow opens the map.",106)
        paragraph("Slide left or right to steer. Press higher for more gas, lower for more brake. Hold pulls the handbrake. Switch D / R when stopped.",182)
        btn(30,if(mute)"Muted" else "Sound on",18,247,158)
        btn(31,if(d.quiet)"Reduced motion" else "Full motion",184,247,158)
        btn(32,"View • "+d.modes[d.mode],18,298,158)
        btn(33,if(extras)"Hide telemetry" else "Telemetry",184,298,158)
        label("Offline lessons   /   generation ${c.policies.generation()}",180,377,16,mint)
        btn(34,"Export ${c.people[min(63,d.selected)].name}",18,392,158)
        btn(35,arrayOf("Keep model","Apply update","Roll back")[installing],184,392,158)
        label("Policy changes apply at the next shift.",180,465,14)
        paragraph(text.ifBlank{d.models.status()},493,3)
        btn(9,"Back",18,547,324,44,mint)
    }
    private fun map(){
        slab(7,54,346,532)
        label("BEACON HEIGHTS    /    N ↑",180,89,17,mint)
        fun x(n:Double)=(180+n*.66).toFloat()
        fun z(n:Double)=(355+n*.66).toFloat()
        for(s in c.world.solids)if(s.kind==World.BUILDING){
            ink.color=0xff40576b.toInt()
            g.drawRect(x(s.x-s.width/2),z(s.z-s.length/2),x(s.x+s.width/2),z(s.z+s.length/2),ink)
        }
        ink.color=0xffd0b57d.toInt()
        for(m in c.world.marks)g.drawLine(x(m.x0),z(m.z0),x(m.x1),z(m.z1),ink)
        ink.color=orange;g.drawCircle(x(d.goalX),z(d.goalZ),7f,ink)
        ink.color=mint;g.drawCircle(x(d.person.x),z(d.person.z),5f,ink)
        label("Ferry quay     •     orange destination",180,464,15,orange)
        label("Use the outer roads to reach Lower Quay.",180,491,14)
        btn(1,"Resume",20,514,320,48,mint)
    }
    private fun finish(){
        slab(10,116,340,426)
        label("SHIFT ${c.shift+1}  /  ${City.TITLES[c.shift]}",180,161,23,mint)
        label(if(c.completed)"Job complete" else "Leave this job unfinished?",180,198,19)
        label("${Integer.bitCount(c.completedMask)} / 12 complete     •     ${c.score} points",180,227)
        paragraph(c.bulletin,263)
        btn(2,"Street Replay",23,338,314)
        btn(7,"Start • ${City.TITLES[(c.shift+1)%12]}",23,396,314,50,orange)
        btn(1,"Stay in the city",23,464,314)
    }
    private fun replay(){
        val h=c.history
        val i=d.selected
        val f=d.frame
        slab(6,6,348,86)
        label("STREET REPLAY   /   ${if(f>=0)h.tick(f)/6/10.0 else 0}s",180,29,17,mint)
        btn(40,"‹",15,40,46)
        btn(41,"›",299,40,46)
        label(if(i<64)"${c.people[i].name}   •   ${c.people[i].job}" else "Vehicle ${i-64}",180,67,18,cream,223)
        slab(6,365,348,268)
        if(f>=0&&compare>=0){
            paragraph(h.detail(f,i),386,3)
            val other=if(compare<64)c.people[compare].name else "Vehicle "+(compare-64)
            paragraph(other+"  /  "+h.detail(f,compare),438,3)
        }else if(f>=0)paragraph(h.detail(f,i),389,6) else label("Play for a few seconds to record the street.",180,420)
        slab(23,501,314,6,dark)
        if(f>=0)slab(17+314*f/max(1,h.size-1),492,14,24,orange)
        btn(42,if(d.overhead)"Local" else "Overhead",14,529,106)
        btn(43,"Records",127,529,106)
        btn(44,"Seat / car",240,529,106)
        btn(45,"Roles",14,579,74)
        btn(49,if(compare<0)"Pin" else "Unpin",93,579,74)
        btn(50,"Impact",172,579,77)
        btn(9,"Back",254,579,92,43,mint)
    }
    private fun ledger(){
        slab(6,10,348,620)
        label("CITY LOG    /    ${records.size} events",180,48,20,mint)
        for(i in 0..7){
            val e=records.getOrNull(i+page*8)?:break
            val actor=if(e.actor in 0..63)c.people[e.actor].name else "City"
            label("S${e.shift+1}   ${e.tick/60}s     $actor   /   ${e.kind}    #${e.incident}",180,83+i*59,15,orange)
            paragraph(e.detail,102+i*59,2)
        }
        btn(46,"Newer",14,570,100)
        btn(47,"Older",121,570,100)
        btn(48,"Replay",228,570,118,43,mint)
    }
    private fun activate(id:Int){
        when(id){
            1->show(0)
            2->{compare=-1;d.selected=c.player;d.frame=c.history.size-1;show(2)}
            3,45->show(7)
            4->show(5)
            5->show(4)
            6->if(d.original==null)show(6)else{d.city=d.original!!;d.original=null;show(1)}
            7->{
                // Anchor the old shift and policy pair before touching the external update.
                d.persist();d.store.flush()
                if(d.store.error!=null)return
                c.nextShift()
                if(installing!=0&&d.original==null){
                    val bank=if(installing==1)d.models.adopt() else d.models.rollback()
                    d.city=City.restore(bank,c.save())
                    text=d.models.status();installing=0
                }
                d.persist();d.store.flush()
                show(1)
            }
            9->show(1)
            10->c.interact()
            11->if(c.completed)activate(6) else c.act()
            12->if(d.driving)blockedUntil=if(d.input.shift(d.player))0 else c.tick+90
            in 20..26->{
                val who=if(id==26)min(63,d.selected) else intArrayOf(0,1,3)[(id-20)%3]
                if(id in 23..25){
                    if(d.original==null)d.original=c
                    d.city=City.restore(d.original!!.policies.fork(),d.original!!.replay(who).save())
                }else c.role(who)
                show(0)
            }
            30->{mute=!mute;pref.edit().putBoolean("mute",mute).apply()}
            31->{d.quiet=!d.quiet;pref.edit().putBoolean("quiet",d.quiet).apply()}
            32->d.mode=(d.mode+1)%4
            33->extras=!extras
            34->text=try{
                host.openFileOutput("lesson.tsv",0).bufferedWriter().use{it.write(c.policies.lesson(min(63,d.selected)))}
                "Saved lesson.tsv in private files"
            }catch(e:java.io.IOException){"Lesson unavailable"}
            35->installing=(installing+1)%3
            40,41->{d.selected=(d.selected+(if(id==40)87 else 1))%88;d.reset()}
            42->{d.overhead=!d.overhead;d.reset()}
            43->{d.store.flush();records=d.store.history();page=0;show(3)}
            44->if(d.reviewing){
                val v=d.vehicle(d.selected)
                if(v>=0){
                    d.selected=if(d.selected<64)v+64 else (0..63).firstOrNull{d.vehicle(it)==v}?:d.selected
                    d.reset()
                }
            }
            46->page=max(0,page-1)
            47->if((page+1)*8<records.size)page++
            48->show(2)
            49->compare=if(compare<0)d.selected else -1
            50->if(d.reviewing){
                val closest=(0 until c.history.size).minByOrNull{abs(c.history.tick(it)-c.crash)}
                if(closest!=null&&c.history.tick(closest)==c.crash){
                    d.frame=closest;d.selected=4;d.reset()
                }else android.widget.Toast.makeText(host,"Impact outside this recording",0).show()
            }
        }
        invalidate()
        if(d.screen!=0)gl.requestRender()
    }

    private fun pick(x:Float,y:Float){
        val m=scene.pv
        val h=c.history;val f=d.frame
        if(f<0)return
        var best=42f*42f
        for(i in 0..87){
            val a=h.x(f,i);val b=h.y(f,i)+.94f;val z=h.z(f,i)
            val w=m[3]*a+m[7]*b+m[11]*z+m[15]
            if(w<.2)continue
            val u=180+180*(m[0]*a+m[4]*b+m[8]*z+m[12])/w-x
            val v=320-320*(m[1]*a+m[5]*b+m[9]*z+m[13])/w-y
            if(u*u+v*v<best){best=u*u+v*v;d.selected=i}
        }
        d.reset();gl.requestRender();invalidate()
    }
    private fun move(id:Int,x:Float,y:Float){
        val pad=d.input
        when(id){
            grab->if(d.driving)pad.steer=((x-90)/63.0).coerceIn(-1.0,1.0) else{
                val u=x-86.0;val v=552.0-y
                val r=max(55.0,hypot(u,v))
                d.footX=u/r;d.footY=v/r
            }
            gas->{pad.gas=((554-y)/48.0).coerceIn(0.0,1.0);pad.brake=((y-560)/46.0).coerceIn(0.0,1.0)}
            orbit->{
                if(d.screen==2&&c.history.size>0){
                    d.frame=(((x-23)/314).coerceIn(0f,1f)*(c.history.size-1)).roundToInt()
                    d.reset();gl.requestRender();invalidate()
                }else if(d.follow<0)d.heading=Chase.wrap(d.heading+(ox-x)*.012)
                else d.cam.orbit=Chase.wrap(d.cam.orbit+(ox-x)*.012)
                ox=x;oy=y
            }
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean=synchronized(d){
        val k=e.actionIndex
        val id=e.getPointerId(k)
        val x=e.getX(k)*360/width;val y=e.getY(k)*640/height
        val pad=d.input
        when(e.actionMasked){
            MotionEvent.ACTION_CANCEL->cancel()
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                val button=rect.indexOfFirst{it.contains(x,y)}
                when{
                    button==13->{rear=id;pad.look=true}
                    button==14->{hand=id;pad.hand=1.0}
                    button>=0&&tap<0->{tap=id;key=button;invalidate()}
                    d.screen==2&&y in 468f..526f&&orbit<0->orbit=id
                    d.screen==2&&y in 92f..365f->pick(x,y)
                    d.screen==0&&x<176&&y>477&&grab<0->grab=id
                    d.screen==0&&d.driving&&x>230&&y>477&&gas<0->gas=id
                    d.screen==0&&orbit<0->{orbit=id;ox=x;oy=y}
                }
                move(id,x,y)
            }
            MotionEvent.ACTION_MOVE->for(i in 0 until e.pointerCount)move(e.getPointerId(i),e.getX(i)*360/width,e.getY(i)*640/height)
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{
                when(id){
                    tap->{val old=key;key=-1;tap=-1;if(old>=0&&rect[old].contains(x,y))activate(old)}
                    grab->{grab=-1;pad.steer=0.0;d.footX=0.0;d.footY=0.0}
                    gas->{gas=-1;pad.gas=0.0;pad.brake=0.0}
                    rear->{rear=-1;pad.look=false}
                    hand->{hand=-1;pad.hand=0.0}
                    orbit->{move(id,x,y);orbit=-1;d.cam.orbit=0.0}
                }
            }
        }
        d.clock.input(System.nanoTime(),pad)
        true
    }
}
