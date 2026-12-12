package com.ksu.phonegames.top_down_space_shooter

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,PLAY,PAUSE,END}
    @Suppress("DEPRECATION")
    private var o=saved?.getSerializable("flight") as? Orbit ?: Orbit(0,false)
    private var page=when(saved?.getString("page")){
        "PLAY","PAUSE"->Page.PAUSE
        "END"->Page.END
        else->Page.MENU
    }
    private var selected=(saved?.getInt("pick")?:0).coerceIn(0,4)
    private var finger=-1
    private val names=arrayOf("Trackers","Beacon bay","Switchback","Orbit rings","The guardian")
    private val tips=arrayOf("Sweep to catch returning drones","Leave the marked line before the pulse",
        "Watch for formation changes","Two hits break a shell","Dodge the three-way pulse")
    private val ink=0xff10102b.toInt()
    private val pane=0xff302955.toInt()
    private val mint=0xff69f5d8.toInt()
    private val amber=0xffffc459.toInt()
    private val coral=0xffff826e.toInt()
    private val light=0xfff4f0ff.toInt()
    private val fleet=Fleet()
    private val bg=LinearGradient(0f,65f,185f,620f,0xff27234c.toInt(),0xff080c22.toInt(),Shader.TileMode.CLAMP)
    private var hud=""
    private var stars=0f
    private var flash=0f
    private var prev=-1
    private val cleared get()=prefs.getInt("cleared",0)
    private val best get()=prefs.getInt("score",0)
    private val count get()=Orbit.COUNT[o.stage]
    private fun show(p:Page){
        page=p
        clearButtons()
        finger=-1
        prev=-1
        flash=0f
        invalidate()
    }
    private fun start(practice:Boolean){
        o=Orbit(if(practice)selected else 0,practice)
        show(Page.PLAY)
    }
    override fun save(out:Bundle){
        out.putString("page",page.name)
        out.putSerializable("flight",o)
        out.putInt("pick",selected)
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->show(Page.PLAY)
            Page.END->show(Page.MENU)
        }
        return true
    }
    override fun activate(id:Int){
        when(id){
            0->start(false)
            1->start(true)
            2->pause()
            3->show(Page.PLAY)
            4->{
                if(o.practice)selected=o.stage
                start(o.practice)
            }
            5->show(Page.MENU)
            6->{
                o.next(o.stage+1)
                if(o.practice)selected=o.stage
                show(Page.PLAY)
            }
            7->{audio.effects=!audio.effects;audio.play(Cue.CHIME)}
            8->audio.music=!audio.music
            in 10..14->{selected=id-10;audio.play(Cue.CHIME)}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(y>73){
                finger=e.getPointerId(0)
                o.steer(x.toDouble())
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(finger)
                if(i>=0)o.steer(e.getX(i)*360.0/width)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                o.steer(x.toDouble());finger=-1
            }
            MotionEvent.ACTION_CANCEL->{o.steer(o.x);finger=-1}
        }
    }
    private fun update(dt:Double){
        stars=(stars+dt.toFloat()*46)%630
        flash-=dt.toFloat()
        o.advance(dt)
        val ev=o.signal
        if(ev and Orbit.DAMAGE!=0){flash=.28f;audio.play(Cue.HIT)}
        if(ev and Orbit.BURST!=0)audio.play(Cue.BURST)
        if(ev and Orbit.WARN!=0)audio.play(Cue.WARN)
        if(ev and Orbit.FIRE!=0)audio.play(Cue.ZAP)
        o.signal=0
        if(o.won || o.lost){
            if(o.won){
                audio.play(Cue.WIN)
                o.points+=o.lives*50+max(0,300-(o.time*10).toInt())
            }
            if(!o.practice){
                val edit=prefs.edit().putInt("score",max(best,o.points))
                if(o.won)edit.putInt("cleared",max(cleared,o.stage+1))
                edit.apply()
            }
            Log.i("Orbit","stage=${o.stage+1} cleared=${o.cleared} lives=${o.lives} practice=${o.practice} seconds=${o.time} won=${o.won}")
            show(Page.END)
        }
    }
    private fun Canvas.settings(){
        button(7,if(audio.effects)"Sound on" else "Sound off",18,569,156,48,pane,light)
        button(8,if(audio.music)"Music on" else "Music off",186,569,156,48,pane,light)
    }
    private fun Canvas.menu(){
        contentDescription="Space Shooter"
        label("SPACE SHOOTER",180,58,33,mint,slant)
        for(i in 1..3)fleet.draw(this,i,48.0+66*i,106.0+if(i==2)15 else 0,17)
        fleet.draw(this,0,180.0,176.0,21)
        label("Drag below your ship. It fires automatically.",180,227,16,light)
        label("Protect the bright core   •   Three lives",180,250,15,amber)
        button(0,"Launch all five waves",18,274,324,58,mint,ink,19)
        label("Best $best   •   $cleared / 5 cleared",180,358,16,light)
        for(i in 0..4)button(i+10,(i+1).toString(),18+i*66,391,60,47,if(selected==i)amber else pane,if(selected==i)ink else light)
        label(tips[selected],180,469,16,light)
        button(1,"Slow practice   •   "+names[selected],18,487,324,54,pane,mint,17)
        settings()
    }
    private val planets=intArrayOf(0xff343370.toInt(),0xff472954.toInt(),0xff26476b.toInt(),
        0xff2d4452.toInt(),0xff482748.toInt())
    private fun Canvas.planet(index:Int){
        // Low-contrast backdrop, kept away from the steering strip.
        val x=if(index%2==0)302f else 42f
        val y=284f+index*23f
        save()
        translate(x,y)
        rotate(if(index%2==0)-16f else 21f)
        dot(0f,0f,77f,0x26545cb8)
        dot(0f,0f,72f,planets[index])
        dot(16f,8f,62f,0x5913183c)
        panel(-55,-38,104,7,0x157cb4de,3f)
        panel(-61,-27,72,4,0x167cb4de,2f)
        panel(-69,8,133,8,0x167cb4de,4f)
        panel(-118,18,236,6,0x328984cc,3f)
        panel(-103,27,206,2,0x369c9be3,1f)
        dot(-92f,-55f,9f,planets[index])
        dot(-89f,-53f,7f,0x5913183c)
        restore()
    }
    private fun Canvas.warning(x:Float,soon:Boolean){
        if(x !in 0f..360f)return
        val c=if(soon)coral else amber
        panel(x.toInt()-15,540,30,4,c,2f)
        panel(x.toInt()-3,534,6,6,c,2f)
    }
    private fun Canvas.field(){
        val key=o.lives*100000+o.points
        if(key!=prev){
            hud="Lives ${o.lives}   •   ${o.cleared} / $count   •   ${o.points} pts"
            contentDescription="Wave ${o.stage+1}|$hud"
            prev=key
        }
        label(names[o.stage]+if(o.practice)"   •   Practice" else "   ${o.stage+1}/5",135,30,19,light,heavy,245)
        label(hud,135,56,16,mint)
        button(2,"Pause",276,10,76,48,pane,light)
        if(o.time<2.6)label(tips[o.stage],180,85,15,amber)
        if(o.stage==4 && o.spawned>0)
            for(i in 0 until 14)panel(48+i*19,93,16,5,if(i<o.drones[0].hp)coral else pane,2f)
        else if(o.stage<4)
            for(i in 0 until count)panel(14+i*245/count,62,245/count-3,4,if(i<o.cleared)mint else pane,2f)
        for(b in o.drones)if(b.live){
            val x=b.x.toFloat();val y=b.y.toFloat()
            if(b.alarm>0){
                val aim=b.aim.toFloat()
                for(j in 1..16)dot(x+(aim-x)*j/16,y+(505-y)*j/16,2f,coral)
                warning(aim,false)
                dot(x,y,o.radius()+5f+sin(b.alarm*22).toFloat()*2,amber)
            }
            fleet.draw(this,o.stage+1,b.x,b.y,o.radius())
            if(o.stage==3 && b.hp>1)dot(x,y-18,3f,light)
        }
        for(b in o.orbs)if(b.live){
            // Project the released pulse, including both sides of the guardian fan.
            val remaining=(Orbit.LINE-b.y)/b.vy
            if(remaining>=0)warning((b.x+b.vx*remaining).toFloat(),remaining<.6)
            fleet.draw(this,7,b.x,b.y,9)
        }
        for(b in o.rays)if(b.live)fleet.draw(this,6,b.x,b.y,9)
        for(b in o.stars)if(b.live)dot(b.x.toFloat(),b.y.toFloat(),2f,amber)
        val x=o.x.toFloat()
        if(o.shield>0){
            dot(x,505f,25f,if(flash>0)coral else mint)
            dot(x,505f,23f,ink)
        }
        dot(x,526f,5+2*sin(stars),amber)
        fleet.draw(this,0,o.x,505.0,21)
        dot(x,505f,9f,mint)
        dot(x,505f,5f,light)
        panel(9,548,342,81,pane)
        panel(21,556,318,2,ink,1f)
        if(finger!=-1 || abs(o.target-o.x)>4){
            val target=o.target.roundToInt()
            panel(target-5,551,10,11,light,2f)
            panel(target-2,553,4,7,pane,1f)
        }
        panel(x.roundToInt()-15,554,30,5,mint)
        label(if(flash>0)"Core hit" else "Drag to steer",180,586,18,light,heavy)
        label(when{
            o.shield>0->"Shield active"
            o.stage==0->"Keep the bright core clear"
            else->"Stay clear of the marked zones"
        },180,610,14,amber)
        if(o.shield>0){
            val span=if(o.time<1)1.0 else 1.6
            panel(100,617,160,4,ink,2f)
            panel(100,617,(160*o.shield/span).roundToInt().coerceIn(0,160),4,mint,2f)
        }
    }
    private fun Canvas.report(){
        val paused=page==Page.PAUSE
        val title=when{
            paused->"Paused"
            o.lost->"Ship lost"
            o.stage==4 && !o.practice->"Sector clear"
            else->"Wave clear"
        }
        contentDescription="$title|${o.stage+1}"
        label(names[o.stage],180,73,20,mint)
        fleet.draw(this,if(o.lost)o.stage+1 else 0,180.0,147.0,36)
        label(title,180,239,32,light,heavy)
        label("${o.points} points   •   ${o.lives} lives",180,278,20,amber)
        label(if(o.practice)"Practice   •   No score saved" else "Best   $best",180,308,16,light)
        when{
            paused->button(3,"Resume",30,345,300,54,mint,ink)
            o.won && o.stage<4->button(6,"Next   •   "+names[o.stage+1],30,345,300,54,mint,ink)
            else->label(tips[o.stage],180,379,16,light)
        }
        button(4,if(o.practice)"Retry practice" else "Restart from wave 1",30,416,300,54,amber,ink)
        button(5,"Wave menu",30,487,300,54,pane,light)
        settings()
    }
    override val measuring get()=page==Page.PLAY
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(page==Page.PLAY)update(dt)
        brush.shader=bg
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        planet(if(page==Page.MENU)selected else o.stage)
        for(i in 0..75)dot((i*71%360).toFloat(),(i*i*13+stars)%630,
            if(i%3==0)1.4f else .8f,0x687b96d5)
        when(page){
            Page.MENU->menu()
            Page.PLAY->field()
            else->report()
        }
        page==Page.PLAY
    }
}
