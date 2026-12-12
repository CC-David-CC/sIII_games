package com.ksu.phonegames.switchyard

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

@Suppress("DEPRECATION")
internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page { MENU,PLAY,PAUSE,RESULT }
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var yard=(saved?.getSerializable("run") as? Yard) ?: Yard(0,false)
    private var practice=saved?.getBoolean("practice") ?: false
    private val names=arrayOf("Pine Valley","Summit Mail","Rush Hour","Copper Spur","Night Freight")
    private val shapes=arrayOf("Circle","Square","Triangle","Diamond")
    private val paint=intArrayOf(0xffff7362.toInt(),0xff75e0a3.toInt(),0xff81c4ff.toInt(),0xffffcf53.toInt())
    private val ink=0xff102035.toInt()
    private val slate=0xff253d55.toInt()
    private val gold=0xffffc268.toInt()
    private val paper=0xfffff7dd.toInt()
    private val sea=0xff7bdfc0.toInt()
    private val rail=0xffa9b9b8.toInt()
    private val wood=0xff816250.toInt()
    private val path=Path()
    private val arrowHead=Path().apply{
        moveTo(0f,-42f);lineTo(7f,-29f);lineTo(-7f,-29f);close()
    }
    private val triangleMark=Path().apply{
        moveTo(0f,-10f);lineTo(10f,8.4f);lineTo(-10f,8.4f);close()
    }
    // Two native-resolution layers. Draw the occupied one only inside
    // active track segments, keeping the same texture IDs as trains move.
    private val scene=Bitmap.createBitmap(720,774,Bitmap.Config.ARGB_8888)
    private val busy=Bitmap.createBitmap(720,774,Bitmap.Config.ARGB_8888)
    private val area=Rect(0,96,360,483)
    private var cachedShift=-1
    private val switchNames=arrayOf("","S1","S2","S3")
    private val captions=arrayOf("","","","")
    private var total=""
    private var flipCount=""
    private var guidance=""
    private var finger=-1
    private var selected=0
    private var lastKey=-1
    private var flash=0
    private var until=0.0
    private var par=yard.par()
    override val measuring get()=page==Page.PLAY && yard.state==Yard.RUN
    init{if(page==Page.PLAY)page=Page.PAUSE}

    override fun save(out:Bundle){
        out.putString("page",page.name)
        out.putSerializable("run",yard)
        out.putBoolean("practice",practice)
    }
    private fun show(next:Page){
        page=next
        clearButtons()
        finger=-1
        selected=0
        lastKey=-1
        invalidate()
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    private fun begin(i:Int){
        yard=Yard(i,practice)
        flash=0
        par=yard.par()
        show(Page.PLAY)
    }
    private fun flip(n:Int){
        if(page!=Page.PLAY)return
        if(yard.flip(n)){
            audio.play(Cue.LEVER)
            flash=0
        }else{
            audio.play(Cue.LOCK)
            flash=n
            until=yard.t+.85
            Log.i("Yard","shift=${yard.index+1} blocked=$n time=${yard.t}")
        }
    }
    override fun activate(id:Int){
        when(id){
            in 1..3->flip(id)
            4->{yard.start();audio.play(Cue.DEPART)}
            5->pause()
            6->show(Page.PLAY)
            7->begin(yard.index)
            8->show(Page.MENU)
            9->begin((yard.index+1)%5)
            in 10..14->begin(id-10)
            15->practice=!practice
            16->{audio.effects=!audio.effects;audio.play(Cue.LEVER)}
            17->audio.music=!audio.music
        }
    }
    private fun at(x:Float,y:Float):Int{
        for(n in 1..yard.switches)
            if(abs(x-Yard.X[n])<36 && abs(y-Yard.Y[n])<36)return n
        return 0
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                finger=e.getPointerId(0)
                selected=at(x,y)
            }
            MotionEvent.ACTION_CANCEL->{selected=0;finger=-1}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                if(selected>0 && at(x,y)==selected)flip(selected)
                selected=0
                finger=-1
            }
        }
    }
    private fun title()=when{
        page==Page.MENU->"Switchyard"
        page==Page.PAUSE->"Paused"
        yard.state==Yard.CLEAR->"Shift clear"
        yard.state==Yard.WRONG->"Wrong depot"
        yard.state==Yard.CRASH->"Track conflict"
        yard.state==Yard.READY->"Ready"
        else->"Running"
    }
    private fun update(dt:Double){
        val y=yard
        val before=y.delivered
        y.advance(dt)
        if(y.t>=until)flash=0
        if(y.state>Yard.RUN){
            val win=y.state==Yard.CLEAR
            audio.play(if(win)Cue.CLEAR else Cue.HALT)
            if(win && !practice){
                val key="shift${y.index}"
                prefs.edit().putInt(key,min(y.flips,prefs.getInt(key,Int.MAX_VALUE))).apply()
            }
            show(Page.RESULT)
            Log.i("Yard","shift=${y.index+1} outcome=${title()} practice=$practice delivered=${y.delivered} flips=${y.flips} blocked=${y.blocked}")
        }else if(y.delivered!=before)audio.play(Cue.BELL)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        drawColor(ink)
        if(page==Page.PLAY)update(dt)
        val y=yard
        var key=y.state+8*y.delivered+64*flash+256*y.flips
        for(n in 1..y.switches)if(y.locked(n))key+=1 shl (n+23)
        if(key!=lastKey){
            lastKey=key
            var s="${title()} • ${names[y.index]} • ${y.delivered} delivered • ${y.flips} flips"
            for(n in 1..y.switches)s+=" • S$n "+direction(n)+if(y.locked(n))" locked" else ""
            if(flash!=0)s+=" • S$flash held"
            contentDescription=s
            total="${y.delivered} / ${y.cars.size} in"
            flipCount="${y.flips} flips"
            for(n in 1..y.switches)captions[n]="S$n   ${direction(n)}"
            guidance=when{
                flash!=0->"S$flash held   •   Wait for the train to clear"
                y.index==0->"Tap a switch to change the arrow"
                else->"One train per track   •   Aim for $par flips"
            }
        }
        if(page==Page.MENU)menu() else{
            field()
            if(page==Page.PLAY)controls() else overlay()
        }
        measuring
    }

    private fun Canvas.soundBar(y:Int){
        button(16,if(audio.effects)"Sound on" else "Sound off",16,y,159,48,slate,paper)
        button(17,if(audio.music)"Music on" else "Music off",185,y,159,48,slate,paper)
    }
    private fun Canvas.menu(){
        label("SWITCHYARD",162,61,38,gold,slant,258)
        train(311f,49f,0,0f)
        label("Route each train to its matching symbol.",180,104,17,paper)
        label("Tap a switch before the train locks it.",180,128,16,sea)
        for(i in names.indices){
            val top=150+i*67
            val best=prefs.getInt("shift$i",0)
            val fg=if(i==0)ink else paper
            button(10+i,"",16,top,328,59,if(i==0)gold else slate,fg)
            label("${i+1}",41,top+37,20,fg,heavy)
            label(names[i],129,top+36,17,fg,heavy,132)
            label(if(best>0 && !practice)"Best $best flips" else "${Yard.SHIFTS[i].length} trains",266,top+35,16,fg)
        }
        button(15,if(practice)"Practice on  •  Slow trains" else "Practice off  •  Regular service",16,497,328,53,sea,ink)
        soundBar(566)
    }
    private fun Canvas.overlay(){
        panel(0,0,360,640,0x99000000.toInt(),0f)
        panel(11,95,338,454,ink,26f)
        val y=yard
        val pause=page==Page.PAUSE
        val win=y.state==Yard.CLEAR
        label(title(),180,161,32,if(win || pause)gold else paint[0],heavy)
        label("${names[y.index]}   •   ${y.delivered} / ${y.cars.size} delivered",180,202,18,paper)
        label(when{
            pause->"Arrows show where each switch leads."
            win && y.flips==par->"Perfect routing!  $par flips"
            win->"${y.flips} flips   •   Aim for $par next time"
            y.state==Yard.WRONG->"${shapes[y.cars[y.failedTrain].shape]} train at the ${shapes[y.failedTrack-4]} depot"
            else->"Two trains entered the same track."
        },180,239,17,sea,body,309)
        label(when{
            pause->"Striped rails are occupied."
            win && practice->"Practice   •   No score saved"
            win->"Personal best   •   ${prefs.getInt("shift${y.index}",0)} flips"
            else->"Check the points before train ${y.failedTrain+1} arrives."
        },180,267,16,paper,body,310)
        when{
            pause->button(6,"Resume",23,295,314,60,gold,ink)
            win->button(9,if(y.index==4)"First shift" else "Next shift",23,295,314,60,gold,ink)
            else->button(7,"Try again",23,295,314,60,gold,ink)
        }
        if(pause || win)button(7,if(pause)"Restart" else "Replay",23,372,150,54,slate,paper)
        else button(15,if(practice)"Practice on" else "Practice off",23,372,150,54,slate,paper)
        button(8,"Shifts",187,372,150,54,slate,paper)
        soundBar(466)
    }
    private fun direction(n:Int)=when(yard.target(n,yard.branch[n])){
        2,6,7->"Up"
        5->"Left"
        else->"Right"
    }
    private fun Canvas.controls(){
        val y=yard
        button(5,"Pause",272,11,78,46,slate,paper)
        val w=336/y.switches
        for(n in 1..y.switches){
            val locked=y.locked(n)
            val x=15+(n-1)*w
            button(n,captions[n],x,549,w-6,71,if(locked)paint[0] else gold,ink,18)
            if(locked){
                label("LOCKED",x+w/2-3,612,11,ink,heavy)
                var remaining=0.0
                for(car in y.cars)if(car.active()){
                    if(car.to==n && car.length()-car.distance<=Yard.LOCK)
                        remaining=max(remaining,Yard.LOCK+car.length()-car.distance)
                    if(car.from==n)remaining=max(remaining,Yard.LOCK-car.distance)
                }
                // Drain the lock bar as the train's rear clears the junction.
                panel(x+10,557,((w-26)*remaining/(2*Yard.LOCK)).roundToInt(),4,ink)
            }
        }
        if(y.state==Yard.READY)button(4,"Dispatch trains",14,488,332,50,sea,ink,18)
        else label(guidance,180,523,17,if(flash==0)paper else paint[0])
    }

    private fun Canvas.triangle(x:Float,y:Float,r:Float,c:Int){
        path.reset()
        path.moveTo(x,y-r)
        path.lineTo(x+r,y+r*.84f)
        path.lineTo(x-r,y+r*.84f)
        path.close()
        brush.color=c
        drawPath(path,brush)
    }
    private fun Canvas.badge(x:Int,y:Int,i:Int,s:Float){
        save()
        translate(x.toFloat(),y.toFloat())
        scale(s,s)
        dot(0f,0f,15f,ink)
        when(i){
            0->dot(0f,0f,9f,paint[0])
            1->panel(-8,-8,16,16,paint[1],2f)
            2->{brush.color=paint[2];drawPath(triangleMark,brush)}
            else->{rotate(45f);panel(-8,-8,16,16,paint[3],2f)}
        }
        restore()
    }
    private fun Canvas.depot(i:Int){
        val x=Yard.X[i+4]
        val y=Yard.Y[i+4]
        panel(x-27,y-19,54,43,ink,6f)
        panel(x-24,y-14,48,33,wood,5f)
        panel(x-25,y+14,50,6,paper)
        panel(x-21,y-9,42,16,gold,2f)
        panel(x+9,y-31,8,18,ink)
        panel(x-30,y-23,60,13,paint[i],4f)
        panel(x-29,y-13,58,3,ink)
        badge(x,y,i,1.16f)
    }
    private fun Canvas.train(x:Float,y:Float,i:Int,angle:Float){
        save();translate(x,y);rotate(angle)
        for(j in 0..2){
            val p=((yard.t*1.45+j/3.0)%1).toFloat()
            dot(6*p,15+24*p,3+6*p,0x60ffffff)
        }
        panel(-17,-17,34,34,ink,5f)
        panel(-14,-22,28,44,paint[i],6f)
        panel(-11,-20,22,4,ink)
        panel(-6,-23,12,5,paper)
        if(yard.index==4){
            dot(0f,-24f,15f,0x35ffcf53)
            dot(0f,-24f,8f,0x61ffcf53)
        }
        panel(-9,16,18,4,ink)
        rotate(-angle)
        badge(0,0,i,.91f)
        restore()
    }
    private fun Canvas.track(from:Int,to:Int,used:Boolean){
        val x=Yard.X[from]
        val y=Yard.Y[from]
        val dx=Yard.X[to]-x
        val dy=Yard.Y[to]-y
        val l=abs(dx)+abs(dy)
        save()
        translate(x.toFloat(),y.toFloat())
        rotate(if(dx>0)90f else if(dx<0)-90f else 0f)
        panel(-10,-l,20,l,ink,1f)
        for(d in 5 until l step 10)panel(-12,-d,24,4,if(used)gold else wood,1f)
        panel(-8,-l,3,l,rail,1f)
        panel(5,-l,3,l,rail,1f)
        restore()
    }
    private fun Canvas.arrow(n:Int){
        val x=Yard.X[n]
        val to=yard.target(n,yard.branch[n])
        save()
        translate(x.toFloat(),Yard.Y[n].toFloat())
        rotate(if(Yard.X[to]>x)90f else if(Yard.X[to]<x)-90f else 0f)
        panel(-3,-32,6,32,sea)
        brush.color=sea
        drawPath(arrowHead,brush)
        restore()
    }
    private fun Canvas.renderTerrain(used:Boolean){
        val y=yard
        scale(2f,2f)
        translate(0f,-96f)
        val night=y.index==4
        panel(0,96,360,398,if(night)0xff17223f.toInt() else slate,0f)
        if(night){
            for(i in 0..41)dot((i*149%360).toFloat(),(101+i*43%100).toFloat(),1.2f,paper)
            dot(305f,142f,39f,0x26fff7dd)
        }
        dot(305f,142f,32f,if(night)paper else 0xfff5c487.toInt())
        if(night)dot(292f,135f,28f,0xff17223f.toInt())
        for(i in 0..4){
            val x=i*105f
            triangle(x,205f,83f,0xff3b586b.toInt())
            triangle(x,141f,19f,rail)
        }
        panel(0,225,360,270,if(night)0xff122e3f.toInt() else 0xff224747.toInt(),0f)
        for(i in 0..26){
            val x=(i*71%356).toFloat()
            val v=(i*53%236+244).toFloat()
            triangle(x,v,14f,0xff18363e.toInt())
            triangle(x,v-10,10f,0xff31625a.toInt())
        }
        track(0,1,used)
        for(n in 1..y.switches){
            track(n,y.target(n,false),used)
            track(n,y.target(n,true),used)
        }
        for(i in 0..y.switches)depot(i)
    }
    private fun Canvas.field(){
        val y=yard
        label(names[y.index],78,31,18,gold,heavy,148)
        label(total,210,31,17,paper)
        label(if(practice)"Practice" else "Queue",43,76,15,sea)
        for(i in y.cars.indices){
            val x=103+i*36
            val car=y.cars[i]
            if(car.active())dot(x.toFloat(),71f,16f,paper)
            if(y.state==Yard.RUN && car.to<0){
                val delay=Yard.GAP[y.index]
                val progress=(1-(car.spawn-y.t)/delay).coerceIn(0.0,1.0)
                panel(x-13,88,(progress*26).roundToInt(),4,sea)
            }
            if(car.to!=0)badge(x,71,car.shape,1f)
            else label("✓",x,77,19,sea,heavy)
        }
        save()
        clipRect(0,96,360,483)
        if(cachedShift!=y.index){
            Canvas(scene).renderTerrain(false)
            Canvas(busy).renderTerrain(true)
            cachedShift=y.index
        }
        drawBitmap(scene,null,area,null)
        for(car in y.cars)if(car.active()){
            val x=Yard.X[car.from]
            val y0=Yard.Y[car.from]
            val x1=Yard.X[car.to]
            val y1=Yard.Y[car.to]
            save()
            clipRect(min(x,x1)-13,min(y0,y1)-13,max(x,x1)+13,max(y0,y1)+13)
            drawBitmap(busy,null,area,null)
            restore()
        }
        for(n in 1..y.switches)arrow(n)
        for(n in 1..y.switches){
            val x=Yard.X[n]
            val v=Yard.Y[n]
            val bg=if(y.locked(n))paint[0] else if(selected==n)paper else gold
            dot(x.toFloat(),v.toFloat(),23f,ink)
            dot(x.toFloat(),v.toFloat(),19f,bg)
            label(switchNames[n],x,v+5,15,ink,heavy)
        }
        if(y.state==Yard.READY){
            train(130f,464f,y.cars[0].shape,0f)
            // Follow the live switches before sending the first train.
            var node=1
            while(node<=y.switches)node=y.target(node,y.branch[node])
            panel(151,423,187,36,ink)
            label("First train goes to",222,446,15,paper)
            badge(311,441,node-4,.95f)
        }
        for(car in y.cars)if(car.active()){
            val dx=Yard.X[car.to]-Yard.X[car.from]
            train(car.x().toFloat(),car.y().toFloat(),car.shape,if(dx==0)0f else if(dx>0)90f else -90f)
        }
        restore()
        if(y.state!=Yard.READY)label(flipCount,292,466,15,paper)
    }
}
