package com.ksu.phonegames.one_button_platformer

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MENU, PLAY, PAUSE, RESULT }
    private var level=saved?.getInt("level")?:prefs.getInt("level",0)
    @Suppress("DEPRECATION")
    private var r=saved?.getSerializable("runner") as? Run ?: Run(level,false)
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "RESULT"->Page.RESULT
        else->Page.MENU
    }
    private val ink=0xff14283b.toInt()
    private val blue=0xff25465d.toInt()
    private val berry=0xffff8da8.toInt()
    private val cream=0xfffff5d7.toInt()
    private val gold=0xffffc142.toInt()
    private val mint=0xff81eabc.toInt()
    private val cyan=0xff8aeaff.toInt()
    private val tail=0xffac3a27.toInt()
    private val fur=0xffff7136.toInt()
    private val tops=intArrayOf(0xff5bc7d7.toInt(),0xff7968bf.toInt(),0xff228dc3.toInt(),
        0xff5599b5.toInt(),0xffee868d.toInt(),0xff303c81.toInt())
    private val bases=intArrayOf(0xffffe7ad.toInt(),0xffffb79e.toInt(),0xffb9f5f6.toInt(),
        0xff9ddcca.toInt(),0xffffdcab.toInt(),0xffdca0be.toInt())
    private val sky=Array(6){LinearGradient(0f,65f,0f,500f,tops[it],bases[it],Shader.TileMode.CLAMP)}
    private val shape=Path()
    private var accumulator=0.0
    private var countdown=0.0

    private var pulse=0f
    private var sunBurst=0f
    private var puff=0f
    private var status=""
    private var cue=""
    private var hint=""
    private var goal=""
    private var checkpoint=false
    private fun score(i:Int)=prefs.getInt("suns_$i",-1)
    override val measuring get()=page==Page.PLAY
    private fun show(p:Page){
        page=p
        clearButtons()
        cue=""
        contentDescription=when(p){
            Page.MENU->"Mountain Mail | "+Run.COURSES[level].name
            Page.PAUSE->"Paused"
            Page.RESULT->if(r.state==Run.SAFE)"Flag reached | "+r.course().name else "Missed landing"
            Page.PLAY->"Ready"
        }
        invalidate()
    }
    private fun begin(){
        accumulator=0.0
        pulse=0f;sunBurst=0f;puff=0f
        countdown=1.05
        refresh()
        show(Page.PLAY)
    }
    private fun start(l:Int,practice:Boolean){
        level=l
        checkpoint=false
        r=Run(l,practice)
        if(!practice)prefs.edit().putInt("level",l).apply()
        begin()
    }
    private fun refresh(){
        status=r.course().name+if(r.practice)"   •   Practice" else ""
        goal="${r.suns} / ${r.course().available}"
    }
    private fun finish(){
        if(r.state==Run.SAFE && !r.practice && r.suns>score(level))
            prefs.edit().putInt("suns_$level",r.suns).apply()
        Log.i("Mail","course=${level+1} practice=${r.practice} state=${r.state} jumps=${r.jumps} flowers=${r.bounces} suns=${r.suns} x=${r.x}")
        audio.play(if(r.state==Run.SAFE)Cue.FLAG else Cue.FALL)
        show(Page.RESULT)
    }
    override fun save(out:Bundle){
        out.putInt("level",level)
        out.putString("page",page.name)
        out.putSerializable("runner",r)
    }
    override fun pause(){
        if(page==Page.PLAY)show(Page.PAUSE)
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->begin()
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            in 0..5->{level=id;audio.play(Cue.STEP);show(Page.MENU)}
            6,7->start(level,id==7)
            8->pause()
            9->begin()
            10->start(level,r.practice)
            11->show(Page.MENU)
            12->start(level+1,false)
            13->{audio.effects=!audio.effects;audio.play(Cue.SUN)}
            14->audio.music=!audio.music
            15->{r.retry();checkpoint=true;begin()}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        if(e.actionMasked==MotionEvent.ACTION_CANCEL){r.buffer=0;return}
        if(e.actionMasked!=MotionEvent.ACTION_DOWN || countdown>0 || y<74f)return
        r.tap()
        pulse=.13f
    }
    private fun advance(dt:Double){
        pulse-=dt.toFloat()
        sunBurst-=dt.toFloat()
        puff-=dt.toFloat()
        countdown-=dt
        if(countdown>0)return
        accumulator+=dt*if(r.practice)84 else 120
        while(accumulator>=1 && r.state==Run.RUNNING){
            r.step()
            accumulator-=1
        }
        val e=r.events
        if(e!=0){
            if(e and Run.HOP!=0)audio.play(Cue.HOP)
            if(e and Run.BOUNCE!=0)audio.play(Cue.SPRING)
            if(e and Run.SUN!=0){sunBurst=.34f;audio.play(Cue.SUN);refresh()}
            if(e and Run.LAND!=0){puff=.22f;audio.play(Cue.STEP)}
            r.events=0
        }
        if(r.state!=Run.RUNNING)finish()
    }
    private fun Canvas.triangle(x:Float,y:Float,w:Float,h:Float,color:Int){
        shape.reset();shape.moveTo(x,y)
        shape.lineTo(x-w,y+h);shape.lineTo(x+w,y+h);shape.close()
        brush.color=color;drawPath(shape,brush)
    }
    // Rasterize the mountain panorama and foreground once per course. Hardware
    // Canvas on the S III otherwise re-tessellates dozens of moving paths.
    private val panorama=Bitmap.createBitmap(650,540,Bitmap.Config.ARGB_8888)
    private val woodland=Bitmap.createBitmap(920,200,Bitmap.Config.ARGB_8888)
    private val backdrop=Canvas(panorama)
    private val trees=Canvas(woodland)
    private val imagePaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private var cached=-1
    private fun prepareSky(){
        if(cached==level)return
        cached=level
        with(backdrop){
            brush.shader=sky[level]
            drawRect(0f,0f,650f,540f,brush)
            brush.shader=null
            val sun=if(level==5)cream else 0xffffe59b.toInt()
            dot(275f,176f,50f,0x37fff9ce)
            dot(275f,176f,38f,sun)
            if(level==5){
                for(i in 0..63)dot((i*71%650).toFloat(),(98+i*67%136).toFloat(),1f,cream)
            }
            for(i in 0..6){
                val u=(i*137%650).toFloat()
                val v=(105+i*73%138).toFloat()
                dot(u,v,17f,0x9cffffff.toInt())
                dot(u+21,v+5,12f,0x9cffffff.toInt())
                panel(u.toInt()-29,v.toInt()+3,77,16,0xa2ffffff.toInt())
            }
            for(i in 0..4){
                val u=i*183f
                val v=236f+44f*(i%2)
                triangle(u,v,205f,252f,0x580e3a60)
                triangle(u,v,41f,50f,0xadf3fff7.toInt())
            }
            // The distant mail tram moves with the mountain layer.
            val cable=0x8a21445a.toInt()
            brush.color=cable
            brush.strokeWidth=1.5f
            drawLine(0f,193f,650f,116f,brush)
            drawLine(0f,197f,650f,120f,brush)
            for(i in 0..2){
                val x=74+208*i
                val y=193-x*77/650
                panel(x-2,y,4,12,cable,1f)
                panel(x-14,y+10,28,21,0xffab5158.toInt(),5f)
                panel(x-15,y+9,30,3,cream,1f)
                for(j in 0..2)panel(x-11+8*j,y+14,6,8,cyan,1f)
                panel(x-9,y+25,18,2,gold,1f)
            }
            brush.strokeWidth=0f
        }
        woodland.eraseColor(Color.TRANSPARENT)
        with(trees){
            for(i in 0..10)triangle(i*100f,25f+24*(i%3),140f,155f,0x62555970)
            for(i in 0..30){
                val u=i*32f
                val v=95f+12*((i+2)%4)
                triangle(u,v,20f,42f,0x80315d64.toInt())
                triangle(u,v+17,27f,53f,0x80315d64.toInt())
            }
        }
    }
    private fun Canvas.scenery(x:Int){
        prepareSky()
        drawBitmap(panorama,-x/9f,0f,imagePaint)
        drawBitmap(woodland,-x/4f,340f,imagePaint)
    }
    private fun Canvas.panda(x:Float,y:Float,size:Float,running:Boolean){
        save();translate(x,y);scale(size,size)
        val stride=if(running)sin(r.x*.19f)*3.1f else 1f
        val bob=if(running)abs(stride)*.4f else 0f
        // Ringed tail, boots, backpack and flying scarf.
        for(i in 0..5)dot(-5f-2.7f*i,-8f-i*.83f+stride*i*.21f,4.5f-i*.34f,if(i%2==0)tail else fur)
        panel(-7+stride.toInt(),-6,6,6,ink,2f)
        panel(1-stride.toInt(),-6,6,6,ink,2f)
        translate(0f,-bob)
        panel(-10,-15,16,11,ink,5f)
        panel(-5,-13,11,9,tail,4f)
        panel(-12,-14,7,9,gold,2f)
        panel(-17,-18,22,5,0xff008e95.toInt(),2f)
        dot(-6f,-25f,4f,tail)
        dot(6f,-25f,4f,tail)
        dot(-6f,-25f,2f,cream)
        dot(6f,-25f,2f,cream)
        panel(-9,-26,19,13,fur,6f)
        dot(-4f,-17f,3.4f,cream)
        dot(6f,-17f,3.4f,cream)
        panel(-2,-21,3,4,ink)
        panel(6,-21,3,4,ink)
        dot(3.5f,-15.9f,2.4f,cream)
        dot(4f,-17f,1.4f,ink)
        restore()
    }
    private fun Canvas.token(x:Float,y:Float){
        dot(x,y,12f,0x59ffce44)
        dot(x,y,10f,0xffce6e31.toInt())
        dot(x,y-1,8f,gold)
        dot(x-2,y-4,2f,cream)
        panel(x.toInt()-1,y.toInt()-4,3,8,cream)
    }
    private fun Canvas.island(p:Run.Island,i:Int){
        val x=p.left-r.x+70
        val end=p.right-r.x+70
        val w=end-x
        val y=p.top
        if(x>365 || end< -80)return
        panel(x,y,w,31,ink,4f)
        panel(x+2,y+4,w-4,21,0xff804855.toInt(),4f)
        for(j in 0 until w/29){
            val u=x+9+j*29
            panel(u,y+12,14,9,0xffa95a4d.toInt(),2f)
            panel(u+5,y+24,11,4,blue,1f)
        }
        panel(x,y,w,8,0xff138275.toInt(),1f)
        panel(x,y,w,4,mint,1f)
        if(p.kind==Run.JUMP){
            panel(end-Run.CUE,y,Run.CUE,10,gold,1f)
            for(j in 0..3)panel(end-36+j*10,y+1,4,8,ink,1f)
            if(i==r.platform && r.cue())panel(end-Run.CUE,y,Run.CUE,10,gold,1f)
        }else if(p.kind==Run.FLOWER){
            panel(end-27,y,27,10,berry,2f)
            for(j in 0..4)dot(end-23f+j*5,y-2f-4*abs(2-j),6f,berry)
            dot(end-13f,y-3f,7f,gold)
        }else if(p.kind==Run.DROP){
            panel(end-30,y,30,8,cyan,1f)
            for(j in 0..1)triangle(end-22f+j*14,y+6f,5f,-5f,blue)
        }
        if((p.kind==Run.JUMP || p.kind==Run.FLOWER) && r.mask and (1 shl i)==0)
            token((p.sunX()-r.x+70).toFloat(),p.sunY().toFloat())
        if(p.kind==Run.GOAL){
            val fx=r.course().finish-r.x+70
            panel(fx-2,y-79,4,79,cream)
            dot(fx.toFloat(),y-80f,4f,gold)
            panel(fx,y-76,37,23,0xffef4c42.toInt(),3f)
            panel(fx+6,y-70,15,10,cream,1f)
        }
    }
    // A sample jump from the centre of the band. Stop showing it as
    // soon as the runner takes off. The actual tap always owns the jump.
    private fun Canvas.practiceArc(){
        val p=r.current()
        if(!r.practice || p.kind!=Run.JUMP || !r.grounded || r.remaining()>225)return
        val takeoff=p.right-Run.GUIDE
        val next=r.course().islands[r.platform+1]
        for(t in 0..160 step 8){
            val x=takeoff+t-r.x+70f
            val y=p.top+Run.jumpHeight(t).toFloat()
            if(t>60 && y>=next.top)break
            if(x in 0f..360f && x>=70f){
                dot(x,y-2f,3.3f,blue)
                dot(x,y-2f,1.9f,gold)
            }
        }
    }
    private fun prompts(){
        val p=r.current()
        val next=when{
            countdown>0->"Ready"
            r.cue()->"Jump!"
            r.buffer>0->"Queued"
            !r.grounded->"Airborne"
            p.kind==Run.GOAL->"To the flag"
            p.kind==Run.DROP->"Walk off"
            p.kind==Run.FLOWER->"Auto bounce"
            r.remaining()<120->"Get ready"
            else->"Run"
        }
        if(next==cue)return
        cue=next
        hint=when(next){
            "Ready"->when{
                checkpoint->"Restarting at your last landing"
                r.practice && level==0->"The dots show a jump from the gold band."
                else->r.course().lesson
            }
            "Jump!"->"Tap once now"
            "Queued"->"Jump if you land in time"
            "Walk off"->"Blue edge   •   No tap needed"
            "Auto bounce"->"Run onto the flower"
            "To the flag"->"Stay on the last ledge"
            "Airborne"->"Wait for the next landing"
            else->"Tap when the stripes turn gold"
        }
        contentDescription=next+" | "+hint
    }
    private fun Canvas.field(){
        scenery(r.x)
        practiceArc()
        for(i in r.course().islands.indices)island(r.course().islands[i],i)
        val y=r.feet.toFloat()
        if(puff>0)for(i in 1..4)dot(70f-i*5,y-i*(.22f-puff)*12,1f+puff*8,cream)
        if(sunBurst>0)for(i in 0..7){
            val rad=55-110*sunBurst
            dot(70+cos(i*.785f)*rad,y-14+sin(i*.785f)*rad,sunBurst*10,gold)
        }
        panda(70f,y,1f,r.grounded && countdown<=0)
        panel(0,0,360,74,ink,0f)
        label(status,104,31,18,cream,heavy,197)
        panel(14,48,169,7,blue)
        panel(14,48,min(169,r.x*169/r.course().finish),7,mint)
        for((i,p) in r.course().islands.withIndex()){
            val u=14f+p.left*169f/r.course().finish
            dot(u,51f,5.5f,ink)
            dot(u,51f,3.7f,when{ i<r.platform->mint;i==r.platform->gold;else->cream })
        }
        token(207f,39f)
        label(goal,244,44,15,gold)
        button(8,"Pause",275,10,77,50,blue,cream)
        panel(0,520,360,120,ink,0f)
        prompts()
        val tint=when(cue){"Jump!"->gold;"Walk off"->cyan;"Auto bounce"->berry;else->mint}
        if(r.current().kind==Run.JUMP && r.ready()){
            // Meter and gold band share the same clock as the world above.
            val remaining=r.remaining()
            val span=Run.CUE+Run.HALF+Run.GRACE
            panel(20,524,320,6,blue)
            panel(340-span*2,524,span*2,6,gold)
            val mark=(340-2*(remaining+Run.HALF+Run.GRACE)).coerceIn(20,340)
            panel(mark-3,522,6,10,cream,2f)
        }
        panel(20,535,320,51,if(pulse>0)cream else tint)
        label(cue,180,569,24,ink,heavy)
        label(hint,180,615,17,cream)
    }
    private fun Canvas.settings(){
        button(13,if(audio.effects)"Sound on" else "Sound off",19,566,156,49,blue,cream)
        button(14,if(audio.music)"Music on" else "Music off",185,566,156,49,blue,cream)
    }
    private fun Canvas.menu(){
        scenery(0)
        // Keep the lettering legible against every course, including the night sky.
        panel(21,12,318,82,mint,14f)
        panel(23,14,314,78,ink,12f)
        label("MOUNTAIN MAIL",180,52,35,cream,slant)
        label("One-Button Platformer",180,81,17,gold,heavy)
        panda(165f,191f,3.1f,false)
        panel(0,191,360,449,ink,0f)
        panel(0,191,360,6,mint,0f)
        label("Tap to jump. Reach the flag. Collect suns.",180,227,16,cream)
        for(i in 0..5){
            val n=score(i)
            val text=if(n<0)"${i+1}   •   —" else "${i+1}   ✓   $n/${Run.COURSES[i].available}"
            button(i,text,17+110*(i%3),246+(i/3)*54,105,47,
                if(i==level)gold else blue,if(i==level)ink else if(n>=0)mint else cream,17)
        }
        label(Run.COURSES[level].name,180,388,23,gold,heavy)
        label(Run.COURSES[level].lesson,180,413,16,cream)
        button(6,"Run course ${level+1}",19,433,322,52,mint,ink,19)
        button(7,"Practice   •   Slower with checkpoints",19,496,322,49,blue,cream,16)
        settings()
    }
    private fun Canvas.report(){
        scenery(r.x)
        val paused=page==Page.PAUSE
        val success=r.state==Run.SAFE
        val title=when{
            paused->"Paused"
            success->"Flag reached!"
            r.state==Run.SHORT->"Short landing"
            else->"Missed the ledge"
        }
        panel(22,25,316,58,cream,25f)
        label(title,180,67,32,ink,heavy)
        panda(181f,185f,2.9f,false)
        if(success){
            panel(215,120,54,38,tail,6f)
            panel(218,123,48,32,cream,4f)
            brush.color=tail
            brush.strokeWidth=2f
            drawLine(219f,126f,242f,142f,brush)
            drawLine(242f,142f,265f,126f,brush)
            brush.strokeWidth=0f
            dot(242f,142f,5f,tail)
            dot(242f,142f,3f,gold)
        }
        panel(0,185,360,455,ink,0f)
        panel(0,185,360,6,mint,0f)
        label(status,180,230,20,cream,heavy)
        label("Suns   $goal",180,270,22,gold,heavy)
        label(when{
            paused->"Resume after a short countdown."
            success && r.practice->"Practice runs keep your records intact."
            success && r.suns==r.course().available->"Perfect delivery!"
            success->"Aim for the middle of each striped band."
            r.current().kind==Run.FLOWER->"Skip the tap and let the flower launch you."
            r.current().kind==Run.DROP->"Keep running over the blue edge."
            r.current().kind==Run.GOAL->"Run to the flag without jumping."
            else->"Tap as the stripes turn gold."
        },180,308,16,mint)
        when{
            paused->button(9,"Resume",26,339,308,53,gold,ink,18)
            !success && r.practice->button(15,"Retry from last ledge",26,339,308,53,gold,ink)
            !success->button(10,"Try again",26,339,308,53,gold,ink,18)
            r.practice->button(6,"Play at full speed",26,339,308,53,gold,ink)
            level<5->button(12,"Next   •   "+Run.COURSES[level+1].name,26,339,308,53,gold,ink)
            else->label("Last stop   •   Check your course records",180,374,16,cream)
        }
        if(!paused && !success && !r.practice)button(7,"Slow practice",26,406,308,53,mint,ink)
        else button(10,"Restart course",26,406,308,53,mint,ink)
        button(11,"Course map",26,473,308,53,blue,cream)
        settings()
    }
    init{refresh();show(page)}
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==Page.PLAY)advance(dt)
        when(page){
            Page.MENU->menu()
            Page.PLAY->field()
            else->report()
        }
        page==Page.PLAY
    }
}
