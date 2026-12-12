package com.ksu.phonegames.garden_defense

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
                           private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private enum class Page{MENU,GAME,PAUSE}
    private val ink=0xff112f30.toInt()
    private val teal=0xff245252.toInt()
    private val cream=0xfffff5d2.toInt()
    private val lime=0xffbdef83.toInt()
    private val mist=0xffa5d2be.toInt()
    private val blue=0xff6be8ff.toInt()
    private val gold=0xffffca57.toInt()
    private val coral=0xffff8869.toInt()
    private val art=GardenArt()
    private val sample=Garden.Bug()
    @Suppress("DEPRECATION")
    private var g=saved?.getSerializable("garden") as? Garden ?: Garden(0)
    private var page=if(saved?.getBoolean("game")==true)Page.PAUSE else Page.MENU
    private var level=saved?.getInt("level")?:0
    private var plot=saved?.getInt("plot")?:-1
    private var kind=saved?.getInt("kind")?:Garden.FAST
    private var quick=saved?.getBoolean("quick")?:false
    private val records=IntArray(3){prefs.getInt("vault$it",0)}
    private var finger=-1
    private var down=-1
    private var notice=""
    private var budget=""
    private var hearts=""
    private var stage=""
    private var mixture=""
    private var phase=""
    private var cost=""
    private var progress=""
    private val tips=arrayOf("Cover several bends with a short spray.",
        "Use long sprays across the forked trail.","Upgrade the center before the armored rush.")
    override val measuring get()=page==Page.GAME && g.state==Garden.RUN

    init { refresh() }

    private fun refresh(message:String=""){
        clearButtons()
        finger=-1
        val p=g.plots.getOrNull(plot)
        val type=p?.type?:0
        stage="Wave ${g.wave+1} / 4"
        phase=when(g.state){
            Garden.BUILD->"Build"
            Garden.RUN->"Defend"
            Garden.WON->"Garden saved"
            else->"Vault lost"
        }
        budget="Water ${g.water}"
        hearts="Vault ${g.vault} / 3"
        val order=g.order()
        mixture="${order.count{it=='0'}} red   •   ${order.count{it=='1'}} quick   •   ${order.count{it=='2'}} armored"
        progress="${g.kills} stopped   /   ${order.length}"
        cost=when{
            type==0 -> "Buy  ${Garden.COST[kind]}"
            p!!.boosted -> "At max"
            else -> "Boost  10"
        }
        notice=when{
            message.isNotEmpty()->message
            g.state==Garden.LOST->"Three leaks. Rebuild for this wave."
            g.state==Garden.WON->"All four waves cleared with ${g.vault} vault points."
            plot>=0 && type==0 -> if(kind==1)"Fast spray every 0.42 s   •   1 damage" else "Long spray every 1.17 s   •   2 damage"
            type>0 && p!!.boosted -> "Double damage   •   Fully boosted"
            type>0 -> "Boost doubles the damage of this spray."
            g.state==Garden.RUN -> "Rain slows every beetle for 3 seconds."
            g.wave==2 -> "New trail! Refund and move sprays for free."
            g.wave>0 -> "Earned 10 water. Tap a spray to boost it."
            else -> "Tap a + to preview a spray. Then buy it."
        }
        contentDescription=when(page){
            Page.MENU -> "Garden Defense. ${Garden.NAMES[level]}. Best vault ${records[level]}"
            Page.PAUSE -> "Paused. $stage. $hearts"
            Page.GAME -> "$phase. $stage. $budget. $hearts. $mixture. $notice."
        }
        invalidate()
    }
    private fun show(next:Page){page=next;refresh()}
    override fun pause(){if(page==Page.GAME)show(Page.PAUSE)}
    override fun back():Boolean{
        if(page==Page.MENU)return false
        if(page==Page.PAUSE || g.state>=Garden.LOST)show(Page.MENU) else pause()
        return true
    }
    override fun save(out:Bundle){
        out.putSerializable("garden",g)
        out.putBoolean("game",page!=Page.MENU)
        out.putBoolean("quick",quick)
        out.putInt("level",level)
        out.putInt("kind",kind)
        out.putInt("plot",plot)
    }
    private fun start(n:Int){
        level=n
        g=Garden(n)
        plot=-1
        kind=Garden.FAST
        show(Page.GAME)
    }
    private fun retry(){
        g.retry()
        plot=-1
        show(Page.GAME)
    }
    override fun activate(id:Int){
        if(id!=13)audio.play(Cue.PICK)
        when(id){
            in 1..3 -> {level=id-1;refresh()}
            4 -> start(level)
            5 -> audio.effects=!audio.effects
            6 -> audio.music=!audio.music
            7 -> pause()
            8 -> show(Page.GAME)
            9 -> show(Page.MENU)
            10 -> start(level)
            11,12 -> {
                kind=id-10
                if(plot>=0 && g.plots[plot].type!=0)plot=-1
                refresh(if(plot<0)if(kind==1)"Fast spray   •   Tap a + near a bend." else "Long spray   •   Tap a + between lanes." else "")
            }
            13 -> {
                if(plot<0){refresh("Pick a + on the grass first.");return}
                val p=g.plots[plot]
                val existing=p.type!=0
                if(g.buy(plot,if(existing)p.type else kind)){
                    audio.play(Cue.BUY)
                    plot=-1
                    refresh(if(existing)"Boosted! This spray deals double damage." else "Planted. Tap the spray for options.")
                }else{
                    audio.play(Cue.MISS)
                    refresh(if(p.boosted)"Already at maximum strength." else "Need more water. Refund or clear a wave.")
                }
            }
            14 -> {
                if(g.refund(plot)){plot=-1;refresh("Refunded in full. Tap a + to rebuild.")}
                else refresh("Tap a planted spray to refund it.")
            }
            15 -> {plot=-1;g.start();refresh()}
            16 -> quick=!quick
            17 -> {
                if(g.rain()){audio.play(Cue.RAIN);refresh("Rain slows the swarm for 3 seconds.")}
                else refresh("Rain refills next wave.")
            }
            18 -> retry()
            19 -> start((level+1)%3)
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.GAME || g.state>=Garden.LOST)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN -> if(y in 75f..435f){
                finger=e.getPointerId(0)
                down=g.spot(x,y)
            }
            MotionEvent.ACTION_CANCEL -> finger=-1
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> if(finger==e.getPointerId(e.actionIndex)){
                finger=-1
                if(y !in 75f..435f || g.spot(x,y)!=down)return
                plot=down
                if(plot>=0){
                    audio.play(Cue.PICK)
                    refresh()
                }else refresh("Keep the trail clear. Tap a + on the grass.")
            }
        }
    }
    private fun step(dt:Double){
        val oldWave=g.wave
        val oldKills=g.kills
        val vault=g.vault
        g.advance(dt*if(quick)2 else 1)
        if(g.spray){audio.play(Cue.SPRAY);g.spray=false}
        if(g.state!=Garden.RUN){
            if(g.state==Garden.WON && g.vault>records[level]){
                records[level]=g.vault
                prefs.edit().putInt("vault$level",g.vault).apply()
            }
            Log.i("Garden","stage=${level+1} wave=${oldWave+1} vault=${g.vault} water=${g.water} cleared=${g.state!=Garden.LOST}")
            plot=-1
            audio.play(if(g.state==Garden.LOST)Cue.MISS else Cue.WIN)
            refresh()
        }else if(vault!=g.vault){
            audio.play(Cue.MISS)
            refresh("A beetle slipped through! Lost 1 vault point.")
        }else if(oldKills!=g.kills)progress="${g.kills} stopped   /   ${g.order().length}"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(measuring)step(dt)
        c.drawColor(ink)
        when(page){
            Page.MENU->c.menu()
            Page.PAUSE->c.paused()
            Page.GAME->c.garden()
        }
        return measuring
    }
    private fun Canvas.settings(){
        button(5,if(audio.effects)"Sound on" else "Sound off",15,568,160,52,teal,cream)
        button(6,if(audio.music)"Music on" else "Music off",185,568,160,52,teal,cream)
    }
    private fun Canvas.menu(){
        panel(14,16,332,139,teal,20f)
        for(i in 0..2)art.bug(this,85f+i*95,83f,i,0,if(i==1)-32f else -54f,2.45f)
        label("GARDEN DEFENSE",180,198,32,cream,slant)
        label("Stop beetles before they reach the vault.",180,230,17,mist)
        label("Three leaks end the run. Each wave pays 10 water.",180,253,15,mist)
        for(i in 0..2)button(i+1,"Garden ${i+1}",15+112*i,280,106,51,if(level==i)lime else teal,if(level==i)ink else cream)
        label(Garden.NAMES[level],180,377,26,cream,heavy)
        label(tips[level],180,405,16,mist,body,330)
        label(if(records[level]==0)"4 waves   •   2 trails" else "Best vault   ${records[level]} / 3",180,438,17,gold)
        button(4,"Plan defense",24,470,312,61,lime,ink,20)
        settings()
    }
    private fun Canvas.paused(){
        label("Paused",180,94,33,cream,heavy)
        label(Garden.NAMES[level],180,134,22,lime,heavy)
        label("$stage   •   $hearts",180,162,17,mist)
        label("Sprays target the leader within reach.",180,204,16,cream)
        label("You can refund at full value between waves.",180,228,16,cream)
        button(8,"Resume",29,258,302,56,lime,ink,19)
        if(g.state==Garden.RUN || g.state==Garden.LOST)button(18,"Rebuild this wave",29,327,302,56,teal,cream)
        button(10,"Restart garden",29,396,302,56,teal,cream)
        button(9,"Main menu",29,465,302,56,teal,cream)
        settings()
    }
    private fun Canvas.garden(){
        label(stage,68,29,19,cream,heavy,126)
        label(phase,68,55,16,lime,heavy,126)
        label(budget,202,29,18,blue,heavy)
        label(hearts,202,55,17,if(g.leak>0)coral else gold,heavy)
        button(7,"Pause",275,11,76,52,teal,cream)
        art.landscape(this,g)
        if(plot>=0){
            val p=g.plots[plot]
            val range=Garden.RANGE[if(p.type==0)kind else p.type].toFloat()
            save()
            clipRect(0,75,360,435)
            dot(p.x.toFloat(),p.y.toFloat(),range,0x5535dbff)
            brush.style=Paint.Style.STROKE
            brush.strokeWidth=2.2f
            dot(p.x.toFloat(),p.y.toFloat(),range,cream)
            brush.style=Paint.Style.FILL
            if(g.state==Garden.BUILD){
                // The spacing is measured along the actual path, including
                // bends. More dots within reach means longer spray coverage.
                val path=g.path()
                sample.segment=0
                for(d in 24 until path.total-20 step 13){
                    sample.d=d.toDouble()
                    path.position(sample)
                    val dx=sample.x-p.x
                    val dy=sample.y-p.y
                    if(dx*dx+dy*dy<=range*range){
                        dot(sample.x.toFloat(),sample.y.toFloat(),4.3f,ink)
                        dot(sample.x.toFloat(),sample.y.toFloat(),2.9f,blue)
                    }
                }
            }
            restore()
        }
        for(i in g.plots.indices)art.sprinkler(this,g.plots[i],i==plot)
        art.fight(this,g)
        label(when{
            g.state==Garden.RUN->progress
            plot>=0 && g.state==Garden.BUILD->"Blue dots show trail within range"
            else->mixture
        },180,458,16,cream,heavy)
        label(notice,180,482,16,if(g.state==Garden.LOST)coral else gold,body,334)
        if(g.state>=Garden.LOST){
            if(g.state==Garden.LOST)button(18,"Rebuild wave",14,504,332,53,lime,ink,18)
            else button(19,if(level==2)"Back to Clover Bend" else "Next garden",14,504,332,53,lime,ink,18)
            button(9,"Menu",14,570,156,53,teal,cream)
            button(10,"Restart",180,570,166,53,teal,cream)
            return
        }
        val type=if(plot>=0)g.plots[plot].type else 0
        val fast=(if(type!=0)type else kind)==1
        button(11,"Fast 10",12,499,102,54,if(fast)blue else teal,if(fast)ink else cream)
        button(12,"Long 15",120,499,102,54,if(fast)teal else gold,if(fast)cream else ink)
        button(13,cost,228,499,120,54,if(plot<0)teal else lime,if(plot<0)cream else ink)
        button(16,if(quick)"2x" else "1x",12,565,69,58,teal,cream,18)
        if(g.state==Garden.BUILD){
            button(14,"Refund",87,565,108,58,teal,cream)
            button(15,"Start wave",201,565,147,58,lime,ink,17)
        }else{
            button(17,if(g.rainReady)"Rain   •   Slow swarm" else if(g.slow>0)"Raining" else "Rain used",87,565,261,58,
                if(g.rainReady)blue else teal,if(g.rainReady)ink else mist,17)
            if(g.slow>0)panel(99,611,237*g.slow/180,4,blue)
        }
    }
}
