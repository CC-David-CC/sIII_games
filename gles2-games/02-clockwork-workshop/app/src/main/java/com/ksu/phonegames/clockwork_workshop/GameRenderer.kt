package com.ksu.phonegames.clockwork_workshop

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                            private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Screen { LOBBY, WORK, PAUSE, RECEIPT }
    private var replay=saved?.getBoolean("replay")?:false
    private var shop=saved?.getSerializable("shop") as? Shop ?: loadShop()
    private var screen=if(saved==null || !saved.containsKey("shop")) Screen.LOBBY
        else if(shop.complete)Screen.RECEIPT else Screen.PAUSE
    private var selected=shop.level
    private var feedback=""
    private var duration=0.0
    private var swing=.0
    private var made=0
    private val cream=0xffffedcc.toInt()
    private val ink=0xff30212a.toInt()
    private val wood=0xff633c34.toInt()
    private val sea=0xff185858.toInt()
    private val deep=0xff10393f.toInt()
    private val gold=0xffffbd55.toInt()
    private val brass=0xffb97039.toInt()
    private val mint=0xff9bf2c5.toInt()
    private val steel=0xff90a7ac.toInt()
    private var lastStock=-1
    private var stockLabel=""
    private var partsLabel=""
    private var speedLabel=""
    private var lastSecond=-1
    private var timeLabel=""
    private val open get()=min(4,shop.level+if(shop.complete)1 else 0)
    // Production uses the whole foreground interval, even across slow frames.
    override val maxDelta=Double.POSITIVE_INFINITY
    override val measuring get()=screen==Screen.WORK

    private fun loadShop()=Shop().apply {
        level=(prefs.getInt("shiftN",1)-1).coerceIn(0,4)
        balance=prefs.getInt("balance",0).coerceAtLeast(0)
        tier=if(prefs.getBoolean("press",false))prefs.getInt("tier",1).coerceIn(1,3) else 0
        doubleDie=prefs.getBoolean("part",false)
        sent=prefs.getInt("order",0).coerceIn(0,Shop.GEARS[level])
        complete=prefs.getBoolean("shift",false)
        springs=prefs.getInt("springs",if(complete)springGoal() else 0)
        faces=prefs.getInt("faces",if(complete)faceGoal() else 0)
        strokes=prefs.getInt("strokes",0)
        perfect=prefs.getInt("perfect",0)
        partial=prefs.getFloat("partial",0f).toDouble()
        elapsed=prefs.getFloat("elapsed",0f).toDouble()
    }
    private fun persist(){
        if(replay)return
        with(shop){
            prefs.edit().putInt("shiftN",level+1).putBoolean("shift",complete)
                .putInt("balance",balance).putBoolean("press",tier>0).putInt("tier",tier)
                .putBoolean("part",doubleDie).putInt("order",sent).putInt("springs",springs)
                .putInt("faces",faces).putInt("strokes",strokes).putInt("perfect",perfect)
                .putFloat("partial",partial.toFloat()).putFloat("elapsed",elapsed.toFloat()).apply()
        }
    }
    private fun show(page:Screen){
        clearButtons()
        screen=page
        duration=.0
        swing=.0
        lastStock=-1
        invalidate()
    }
    override fun save(out:Bundle){
        if(screen!=Screen.LOBBY){
            out.putSerializable("shop",shop)
            out.putBoolean("replay",replay)
        }
    }
    override fun pause(){
        if(screen==Screen.WORK){
            persist()
            show(Screen.PAUSE)
        }
    }
    private fun lobby(){
        persist()
        replay=false
        shop=loadShop()
        selected=shop.level
        show(Screen.LOBBY)
    }
    override fun back():Boolean{
        when(screen){
            Screen.LOBBY ->return false
            Screen.WORK ->pause()
            else ->lobby()
        }
        return true
    }
    private fun status(message:String){
        feedback=message
        duration=1.6
    }
    private fun beginReplay(){
        replay=true
        shop=Shop().apply { level=selected }
        show(Screen.WORK)
        status("Trial shift   •   Start with an empty bench")
    }
    override fun activate(id:Int){
        var cue=Cue.TAP
        var error:String?=null
        val s=shop
        when(id){
            0 ->{
                if(s.complete && s.level<4)s.next()
                show(if(s.complete)Screen.RECEIPT else Screen.WORK)
            }
            1 ->{
                made=s.craft()
                // A new stroke supersedes a stale “need more gears” notice.
                duration=0.0
                swing=.33
                cue=if(made>if(s.doubleDie)2 else 1)Cue.BONUS else Cue.CRAFT
            }
            2 ->{
                error=s.press()
                if(error==null)status("Press running   •   ${s.tier} gear/s")
                cue=Cue.PART
            }
            3 ->{ error=s.die();cue=Cue.PART }
            4 ->{ error=s.wind();cue=Cue.PART }
            5 ->{ error=s.face();cue=Cue.PART }
            6 ->{
                error=s.deliver()
                if(error==null){
                    val key="trial${s.level}"
                    if(replay && s.elapsed<prefs.getFloat(key,Float.MAX_VALUE))
                        prefs.edit().putFloat(key,s.elapsed.toFloat()).apply()
                    cue=Cue.DONE
                    show(Screen.RECEIPT)
                    Log.i("Workshop","shift=${s.level+1} delivered strokes=${s.strokes} tier=${s.tier} trial=$replay")
                }
            }
            7 ->pause()
            8 ->show(Screen.WORK)
            9 ->lobby()
            10 ->audio.effects=!audio.effects
            11 ->audio.music=!audio.music
            12 ->selected=(selected+open)%(open+1)
            13 ->selected=(selected+1)%(open+1)
            14 ->beginReplay()
        }
        if(error!=null){
            status(error)
            cue=Cue.BLOCK
        }
        audio.play(cue)
        if(id in 0..6){
            lastStock=-1
            persist()
        }
    }

    private fun Canvas.cog(x:Float,y:Float,r:Float,angle:Float,c:Int){
        save()
        translate(x,y)
        rotate(angle)
        brush.color=c
        repeat(12){
            drawRoundRect(-r*.116f,-r*1.08f,r*.116f,-r*.79f,1.8f,1.8f,brush)
            rotate(30f)
        }
        dot(0f,0f,.91f*r,c)
        dot(0f,0f,.7f*r,deep)
        brush.color=c
        repeat(3){
            drawRect(-r*.09f,-r*.77f,r*.09f,r*.77f,brush)
            rotate(60f)
        }
        dot(0f,0f,.32f*r,c)
        dot(0f,0f,.18f*r,ink)
        dot(-.035f*r,-.035f*r,.09f*r,cream)
        restore()
    }
    private fun Canvas.machine(y:Int,scale:Float){
        save()
        translate(180f,y.toFloat())
        scale(scale,scale)
        val active=screen==Screen.LOBBY || shop.tier>0
        val angle=if(active)shop.partial.toFloat()*30 else 0f
        val down=if(active) (cos(shop.partial*2*PI)*10).toInt() else -9
        panel(-116,-60,232,136,deep,21f)
        for(n in -2..2){
            panel(n*42-19,-56,38,109,0x18137876,5f)
            dot(n*42f,62f,3f,brass)
        }
        panel(-106,55,212,16,wood,4f)
        panel(-100,52,200,7,brass,2f)
        panel(44,-48,42,100,sea,6f)
        for(i in 0..2)dot(72f,-21f+i*12,4f,if(i<shop.tier)mint else deep)
        panel(15,-58,82,24,brass,6f)
        panel(23,-42,23,63+down,steel,2f)
        panel(28,-33,5,49+down,cream,2f)
        panel(6,down+13,56,16,if(active)gold else steel,3f)
        panel(2,40,67,11,steel,4f)
        if(active && screen==Screen.WORK){
            val out=(shop.partial*39).toFloat()
            cog(39f+out,41f-out*.09f,10f,out*5,gold)
            if(shop.partial<.15)for(i in 0..2)dot(58f+i*6,32f-i*3,2f,cream)
        }
        cog(-49f,-3f,47f,angle,if(active)gold else steel)
        cog(6f,-43f,22f,15-angle*2,brass)
        dot(-104f,-47f,3f,cream)
        dot(104f,-47f,3f,cream)
        restore()
    }
    private fun Canvas.settings(){
        button(10,if(audio.effects)"SOUND ON" else "SOUND OFF",16,580,159,46,deep,cream,14)
        button(11,if(audio.music)"MUSIC ON" else "MUSIC OFF",185,580,159,46,deep,cream,14)
    }
    private fun Canvas.lobbyView(){
        label("CLOCKWORK",180,61,40,gold,heavy)
        label("W O R K S H O P",180,93,21,cream)
        machine(194,1.16f)
        label(if(shop.complete && shop.level==4)"All five commissions delivered" else
            "Stock   ${shop.balance} gears     •     Press   ${shop.tier}/s",180,319,17,cream)
        val next=if(shop.complete)min(4,shop.level+1) else shop.level
        button(0,if(shop.complete && shop.level==4)"FINAL RECEIPT" else
            "SHIFT ${next+1}    /    ${Shop.TITLES[next]}",16,339,328,58,gold,ink,19)
        panel(16,417,328,147,deep)
        label("TIME TRIAL    •    SEPARATE BENCH",180,442,13,mint)
        button(12,"‹",25,451,48,48,sea,cream,24)
        button(13,"›",287,451,48,48,sea,cream,24)
        label(Shop.TITLES[selected],180,472,17,cream,heavy)
        val time=prefs.getFloat("trial$selected",0f)
        label(if(time>0)"Best   %.1f s".format(time) else "Finish as fast as you can",180,492,14,gold)
        button(14,"START TRIAL",26,510,308,44,sea,cream)
        settings()
        contentDescription="Workshop"
    }
    private fun Canvas.work(){
        val s=shop
        label(Shop.TITLES[s.level],122,36,23,cream,heavy,212)
        if(lastSecond!=s.elapsed.toInt() || lastStock<0) {
            lastSecond=s.elapsed.toInt()
            timeLabel=if(replay)"TRIAL   $lastSecond s" else "SHIFT  ${s.level+1}  /  5"
        }
        label(timeLabel,122,58,14,mint)
        button(7,"Ⅱ",285,12,59,51,deep,cream,21)
        panel(15,76,330,108,cream)
        if(lastStock!=s.balance){
            contentDescription="Gears ${s.balance} Press ${s.tier} Springs ${s.springs} Dials ${s.faces} Shift ${s.level+1}"
            partsLabel="Springs ${s.springs}/${s.springGoal()}   Dials ${s.faces}/${s.faceGoal()}"
            speedLabel=when{
                s.tier==0 ->"PRESS   •   5 gears"
                s.tier==3 || s.level==0 ->"PRESS   •   ${s.tier}/s"
                else ->"${s.tier}/s   ↑   8 gears"
            }
            stockLabel="GEARS   ${s.balance} / ${s.needed()}"
            lastStock=s.balance
        }
        label(stockLabel,112,109,19,ink,heavy,174)
        panel(31,123,162,10,0xffc8a980.toInt(),5f)
        panel(31,123,(162.0*min(s.balance,s.needed())/s.needed().coerceAtLeast(1)).toInt(),10,sea,5f)
        label(if(s.level==0)"Fill your first order" else partsLabel,112,162,15,ink,body,174)
        button(6,"DELIVER",205,90,128,78,if(s.ready())sea else wood,cream)
        machine(249,.88f)
        button(2,speedLabel,15,322,160,50,gold,ink,15)
        button(3,when{
            s.doubleDie ->"2 PER TAP"
            s.level<2 ->"DIE   /   SHIFT 3"
            else ->"2× DIE   •   12 gears"
        },185,322,160,50,if(s.level>=2)gold else deep,if(s.level>=2)ink else cream,15)
        if(s.level>0){
            button(4,if(s.springs>=s.springGoal())"SPRINGS  ✓" else "SPRING   •   3 gears",15,381,160,47,deep,cream,14)
            button(5,when{
                s.level<3 ->"DIAL   /   SHIFT 4"
                s.faces>=s.faceGoal() ->"DIALS  ✓"
                else ->"DIAL   •   4 gears"
            },185,381,160,47,deep,cream,14)
        }else label(if(s.tier==0)"Spend 5 gears to start an automatic press." else
            "Your press makes one gear every second.",180,411,15,cream)
        val hint=when {
            s.ready() ->"Order ready   •   Deliver above"
            duration>0 ->feedback
            s.springs<s.springGoal() && s.balance>=3 ->"Spend 3 gears to wind a spring"
            s.faces<s.faceGoal() && s.balance>=4 ->"Spend 4 gears to fit a dial"
            s.level==0 ->"Tap the workbench to make gears"
            else ->"Tap in the green zone for a bonus gear"
        }
        label(hint,180,457,16,if(duration>0)gold else cream,body,322)
        if(s.level>0){
            panel(28,473,304,13,deep)
            panel(148,473,64,13,mint)
            val cursor=177+(((s.elapsed%1.5)/1.5-.5)*304).toInt()
            panel(cursor,468,6,23,if(s.bonus())ink else cream)
            if(s.bonus())dot(cursor+3f,480f,3f,gold)
        }
        panel(15,519,330,98,ink)
        val y=if(swing>.22)515 else 508
        button(1,"CRAFT   +${if(s.doubleDie)2 else 1}",15,y,330,99,wood,cream,25)
        cog(63f,y+49f,24f,(s.strokes*19).toFloat(),gold)
        cog(297f,y+49f,24f,15f-s.strokes*19,brass)
        if(swing>0)label("+$made",274,245-(25*(.33-swing)/.33).toInt(),25,gold,heavy)

    }
    private fun Canvas.receipt(){
        panel(16,66,328,477,cream,16f)
        // Each finished mechanism appears on its own delivery slip.
        save()
        translate(180f,137f)
        panel(-126,-2,252,4,0x44b97039,2f)
        dot(0f,0f,54f,deep)
        dot(0f,0f,51f,gold)
        dot(0f,0f,48f,sea)
        when(shop.level){
            0,2->{
                if(shop.level==2)panel(-6,-45,12,11,brass,3f)
                dot(0f,0f,38f,brass);dot(0f,0f,34f,cream)
                repeat(12){panel(-1,-32,2,6,ink,1f);rotate(30f)}
                rotate(53f);panel(-2,-25,4,26,ink,2f)
                rotate(-110f);panel(-2,-18,4,21,ink,2f)
                dot(0f,0f,4f,brass)
            }
            1->{
                panel(-30,-22,24,34,brass,3f)
                panel(-25,-17,14,12,mint,2f)
                panel(-4,-7,36,20,gold,6f)
                panel(14,-21,9,15,gold,1f)
                panel(11,-23,15,6,cream,1f)
                panel(-34,10,68,6,ink,3f)
                for(x in -24..24 step 24){dot(x.toFloat(),17f,10f,brass);dot(x.toFloat(),17f,5f,cream)}
                dot(18f,-31f,4f,mint)
                dot(8f,-37f,6f,mint)
            }
            3->{
                dot(0f,-26f,6f,cream)
                dot(0f,20f,10f,brass)
                panel(-23,-25,46,46,gold,20f)
                panel(-23,-3,46,24,gold,4f)
                panel(-30,15,60,8,cream,4f)
                panel(-16,-14,6,22,cream,3f)
            }
            else->{
                dot(0f,0f,12f,gold)
                for(i in 0..2){
                    brush.strokeWidth=1.5f
                    brush.style=Paint.Style.STROKE
                    dot(0f,0f,21f+i*10,steel)
                    brush.style=Paint.Style.FILL
                    rotate(113f)
                    dot(0f,21f+i*10,5f,if(i==1)cream else mint)
                }
            }
        }
        restore()
        label(if(shop.level==4)"WORKSHOP COMPLETE" else "ORDER FILLED",180,225,24,ink,heavy)
        label(Shop.TITLES[shop.level],180,263,22,sea)
        label("${shop.strokes} taps   •   ${shop.perfect} timed bonuses",180,300,17,ink)
        label(if(replay)"Time   %.1f s".format(shop.elapsed) else "Stock remaining   ${shop.balance}",180,337,18,sea)
        if(replay)button(14,"RETRY TRIAL",32,374,296,58,sea,cream)
        else if(shop.level<4)button(0,"NEXT SHIFT",32,374,296,58,sea,cream)
        button(9,"WORKSHOP",32,448,296,58,ink,cream)
        contentDescription="Delivered ${shop.level+1}"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        c.drawColor(sea)
        when(screen){
            Screen.LOBBY ->c.lobbyView()
            Screen.WORK ->{
                val before=shop.balance
                shop.tick(dt)
                if(before!=shop.balance)persist()
                duration-=dt
                swing-=dt
                c.work()
            }
            Screen.PAUSE ->with(c){
                label("ON BREAK",180,145,34,gold,heavy)
                label("Production paused",180,185,18,cream)
                button(8,"RESUME",26,236,308,59,gold,ink)
                if(replay)button(14,"RESTART TRIAL",26,310,308,59,deep,cream)
                button(9,"WORKSHOP",26,384,308,59,deep,cream)
                settings()
                contentDescription="Paused"
            }
            Screen.RECEIPT ->c.receipt()
        }
        return screen==Screen.WORK
    }
}
