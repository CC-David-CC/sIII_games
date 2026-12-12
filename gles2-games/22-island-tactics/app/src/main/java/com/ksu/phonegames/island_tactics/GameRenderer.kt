package com.ksu.phonegames.island_tactics

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val deep=0xff103751.toInt()
private const val foam=0xffd2faf1.toInt()
private const val surf=0xff218291.toInt()
private const val ocean=0xff19617d.toInt()
private const val ink=0xff142d43.toInt()
private const val sand=0xffffde93.toInt()
private const val paper=0xfffff9e3.toInt()
private const val red=0xfff46445.toInt()
private const val blue=0xff396bcb.toInt()
private enum class Page { MAP, PLAY, PAUSE, RESULT, RULES }

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private var g=saved?.getSerializable("game") as? Race ?: Race(0,Race.SOLO)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private var choice=saved?.getInt("choice")?:prefs.getInt("island",0).coerceIn(0,5)
    private var selected=saved?.getInt("selected")?:-1
    private val reach=Race.Reach()
    private var finger=-1
    private var target=-1
    private var anim=0f
    private var clock=0f
    private var botWait=.77f
    private var message=""
    private var status=""
    private var objective=""
    private var details=""
    private var stats=""
    private var last=""
    private val best=IntArray(6){prefs.getInt("best$it",0)}
    private val board get()=g.board()
    private val team=arrayOf("Red","Blue")
    private val colors=intArrayOf(red,blue)
    private val modes=arrayOf("Solo","Two players","Practice")
    private val tiles=Array(36){"${'A'+it%6}${it/6+1}"}
    private val names=Array(6){Race.ISLANDS[it].name}
    private val rows=Array(6){""}
    private val sky=LinearGradient(0f,0f,0f,640f,ocean,deep,Shader.TileMode.CLAMP)
    override val measuring get()=page==Page.PLAY
    override fun save(out:Bundle){
        out.putSerializable("game",g)
        out.putInt("page",page.ordinal)
        out.putInt("selected",selected)
        out.putInt("choice",choice)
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
            Page.RULES->show(Page.PAUSE)
            else->show(Page.MAP)
        }
        return true
    }
    private fun show(p:Page){
        page=p
        clearButtons()
        finger=-1
        anim=0f
        botWait=.77f
        if(p==Page.MAP){
            for(i in rows.indices)rows[i]=if(best[i]==0)if(i<3)"Classic" else "Shell race" else "Best ${best[i]} moves"
            stats="Solo wins  ${best.count{it>0}} / 6     ·     Last cup  ${prefs.getInt("m0",0)} – ${prefs.getInt("m1",0)}"
        }
        refresh()
        invalidate()
    }
    private fun refresh(){
        g.moves(selected,reach)
        val side=team[g.side]
        val rival=team[1-g.side]
        objective=if(g.armed(g.side))"Reach the ${rival.lowercase()} lighthouse" else "Stop on either gold shell first"
        message=when{
            g.bot()->"Blue is choosing a route…"
            selected>=0->"Hold a cost to see the path. Lift there to move."
            else->"Tap a ${side.lowercase()} scout to see its moves."
        }
        status=if(g.bot())"Blue captain" else "$side to move"
        details=when(g.mode){
            Race.LOCAL->"Cup   Red ${g.score[0]} – ${g.score[1]} Blue   /   ${team[g.opener]} opened"
            else->"${modes[g.mode]}   /   Move ${(g.turn+1)/2}   /   "+if(best[g.stage]==0)"No record" else "Best ${best[g.stage]}"
        }
        last=if(g.from<0)"Grass costs 1   ·   Hills cost 2" else
            "${team[1-g.side]}   ${tiles[g.from]} to ${tiles[g.to]}    /    Turn ${g.turn} of 48"
        contentDescription=when(page){
            Page.MAP->"Islands|${choice+1}"
            Page.PAUSE->"Paused"
            Page.RULES->"Rules"
            Page.PLAY->"Island ${g.stage+1}|${g.turn}|$side|${if(selected<0)"pick" else tiles[g.units[selected]]}"
            Page.RESULT->if(g.outcome==Race.DRAW)"Draw" else "${team[g.outcome]} wins|${g.score[0]}|${g.score[1]}"
        }
    }
    private fun start(mode:Int){
        selected=-1
        g=Race(choice,mode)
        prefs.edit().putInt("island",choice).apply()
        show(Page.PLAY)
    }
    private fun stepped(oldReady:Int){
        selected=-1
        refresh()
        botWait=.77f
        if(g.outcome==Race.PLAY){
            anim=.21f
            audio.play(if(g.ready!=oldReady)Cue.SHELL else Cue.STEP)
        }else{
            Log.i("Island","stage=${g.stage+1} turns=${g.turn} winner=${g.outcome} mode=${g.mode} ready=${g.ready}")
            if(g.mode==Race.LOCAL)prefs.edit().putInt("m0",g.score[0]).putInt("m1",g.score[1]).apply()
            if(g.mode==Race.SOLO && g.outcome==0){
                val moves=(g.turn+1)/2
                if(best[g.stage]==0||best[g.stage]>moves){
                    best[g.stage]=moves
                    prefs.edit().putInt("best${g.stage}",moves).apply()
                }
            }
            audio.play(if(g.outcome==0||g.mode==Race.LOCAL&&g.outcome==1)Cue.WIN else Cue.MISS)
            show(Page.RESULT)
        }
    }
    private fun warn(text:String){
        message=text
        audio.play(Cue.MISS)
    }
    private fun tap(t:Int){
        val scout=g.at(t)
        when{
            scout>=0->{
                if(scout/2!=g.side)return warn("That scout belongs to ${team[1-g.side]}.")
                selected=if(selected==scout)-1 else scout
                refresh()
                if(selected>=0 && reach.cost.all{it==0})warn("Blocked. Pick your other scout.")
                else audio.play(Cue.PICK)
            }
            selected<0->warn("Pick a ${team[g.side].lowercase()} scout first.")
            board.cost[t]==0->warn("Deep water. Stay on land.")
            board.home[g.side]==t->warn("Your lighthouse stays open for the rival.")
            board.home[1-g.side]==t&&!g.armed(g.side)->warn("Stop on a shell to unlock the lighthouse.")
            reach.cost[t]==0->warn(if(board.cost[t]==2)"A hill takes both points. Start beside it." else "Blocked or too far. Pick a numbered tile.")
            else->{
                val old=g.ready
                if(g.move(selected,t))stepped(old)
            }
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY||g.bot()||anim>0f)return
        val t=if(x>=18 && x<342 && y>=129 && y<453)((x-18)/54).toInt()+6*((y-129)/54).toInt() else -1
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{finger=e.getPointerId(0);target=t}
            MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->finger=-1
            MotionEvent.ACTION_UP->{
                if(finger==e.getPointerId(0)&&target==t&&t>=0)tap(t)
                finger=-1
            }
        }
    }
    override fun activate(id:Int){
        finger=-1
        when(id){
            in 10..15->{choice=id-10;show(Page.MAP);audio.play(Cue.PICK)}
            in 0..2->start(id)
            3->show(Page.PAUSE)
            4->show(Page.PLAY)
            5->show(Page.MAP)
            6->{
                selected=-1
                g.reset(g.stage,g.opener)
                show(Page.PLAY)
            }
            7->if(g.undo()){
                selected=-1
                show(Page.PLAY)
            }else warn("Make a move to unlock undo.")
            8->{
                if(g.mode==Race.LOCAL)g.next()
                else g=Race((g.stage+1)%6,g.mode)
                choice=g.stage
                selected=-1
                show(Page.PLAY)
            }
            9->show(Page.RULES)
            16->if(selected>=0){selected=-1;refresh()}else{message="Grass costs 1. Hills cost 2. Water blocks."}
            20->{audio.effects=!audio.effects;audio.play(Cue.PICK)}
            21->audio.music=!audio.music
        }
    }
    private fun x(i:Int)=45+54*(i%6)
    private fun y(i:Int)=156+54*(i/6)
    private fun Canvas.water(){
        brush.shader=sky
        brush.alpha=255
        drawRect(0f,0f,360f,640f,brush)
        brush.shader=null
        for(i in 1..32){
            val a=(i*157+clock*4).toInt()%384-24
            val b=(i*i*17)%640
            panel(a,b,18,2,0x3b88efe5)
            panel(a+9,b+4,7,2,0x28bffff5)
        }
    }
    private fun Canvas.beacon(side:Int){
        val color=colors[side]
        dot(0f,10f,14f,ink)
        panel(-12,-8,24,28,ink,4f)
        panel(-10,-8,20,26,paper,3f)
        panel(-10,-2,20,7,color,1f)
        panel(-4,9,8,10,ink,3f)
        panel(-13,-18,26,14,ink,4f)
        panel(-8,-15,16,7,sand,1f)
        panel(-1,-15,2,7,ink)
        dot(0f,-18f,6f,ink)
        panel(-10,-22,20,6,color,4f)
        dot(0f,-11f,2.7f,paper)
        dot(0f,-11f,11f,0x44ffdf69)
        panel(-15,18,30,4,ink)
    }
    private fun Canvas.scout(side:Int){
        val tint=colors[side]
        dot(0f,6f,16f,ink)
        dot(0f,6f,14f,tint)
        dot(0f,9f,9f,paper)
        for(i in -1..1 step 2){
            dot(i*10f,17f,4.5f,ink)
            dot(i*10f,17f,2.5f,sand)
            dot(i*14f,8f,5f,ink)
            dot(i*14f,7f,3.5f,tint)
            if(side==0){
                dot(i*11f,-15f,7f,ink)
                dot(i*11f,-15f,5f,red)
            }
        }
        panel(-17,-18,34,27,ink,14f)
        panel(-15,-16,30,23,tint,11f)
        for(i in -1..1 step 2){
            dot(i*5f,-3f,7f,paper)
            dot(i*6f,-5f,2f,ink)
        }
        if(side==1){
            panel(-9,-21,18,8,paper,3f)
            panel(-12,-15,24,3,ink)
            panel(-4,-2,8,5,sand)
        }else dot(0f,0f,3f,ink)
        panel(-10,7,20,4,if(side==0)sand else foam)
    }
    private fun Canvas.shell(){
        dot(0f,0f,15f,ink)
        for(i in -2..2){
            save()
            rotate(i*27f,0f,8f)
            panel(-2,-10,5,17,sand)
            restore()
        }
        panel(-6,6,12,4,paper)
    }
    private fun Canvas.terrain(i:Int){
        val a=x(i)
        val b=y(i)
        val cost=board.cost[i]
        if(cost==0){
            panel(a-14,b-3,22,3,foam)
            panel(a-6,b+4,24,3,foam)
            return
        }
        val hill=cost==2
        panel(a-26,b-26,52,52,sand,7f)
        panel(a-25,b-25,50,47,if(hill)0xffc18559.toInt() else if(i%2==0)0xff86cb72.toInt() else 0xff72bd70.toInt(),6f)
        if(hill){
            dot(a-6f,b+3f,15f,0xff93574b.toInt())
            dot(a-6f,b-1f,14f,0xfff6b465.toInt())
            dot(a+9f,b+6f,11f,0xff995e4f.toInt())
            dot(a+9f,b+3f,10f,sand)
            panel(a-11,b-10,10,4,paper)
        }else{
            panel(a-16,b+10,2,6,0xff438761.toInt())
            panel(a-12,b+8,2,8,0xff438761.toInt())
            dot(a+14f,b-13f,2f,paper)
        }
        if(i==board.home[0]||i==board.home[1]||board.shellAt(i)){
            save()
            translate(a.toFloat(),b.toFloat())
            if(board.shellAt(i))shell() else beacon(if(i==board.home[0])0 else 1)
            restore()
        }
    }
    private val floor=Bitmap.createBitmap(668,668,Bitmap.Config.ARGB_8888)
    private val painter=Canvas(floor).apply{scale(2f,2f);translate(-13f,-124f)}
    private val destination=Rect(13,124,347,458)
    private var paintedIsland=-1
    private fun Canvas.chart(){
        if(paintedIsland!=g.stage){
            floor.eraseColor(Color.TRANSPARENT)
            painter.panel(13,124,334,334,surf)
            for(i in 0..35)painter.terrain(i)
            paintedIsland=g.stage
        }
        drawBitmap(floor,null,destination,null)
        if(g.from>=0){
            dot(x(g.from).toFloat(),y(g.from).toFloat(),7f,ink)
            dot(x(g.from).toFloat(),y(g.from).toFloat(),5f,colors[1-g.side])
            if(g.via>=0)dot(x(g.via).toFloat(),y(g.via).toFloat(),3.5f,colors[1-g.side])
        }
        // Flag the goal for the current side, including both shells before
        // their first pickup. A row of numbered costs alone can hide it.
        val armed=g.armed(g.side)
        for(i in 0..35){
            if(if(armed)i!=board.home[1-g.side] else !board.shellAt(i))continue
            val a=x(i)
            val b=y(i)
            for(dx in -1..1 step 2)for(dy in -1..1 step 2){
                val x0=a+dx*23
                val y0=b+dy*23
                panel(x0-if(dx>0)10 else 0,y0-1,11,3,ink)
                panel(x0-1,y0-if(dy>0)10 else 0,3,11,ink)
            }
        }
        if(finger>=0 && selected>=0 && target in 0..35 && reach.cost[target]>0){
            // Trace the exact bent path while a reachable tile is held.
            val via=reach.via[target]
            val start=g.units[selected]
            fun leg(from:Int,to:Int){
                for(k in 1..5){
                    val f=k/6f
                    val px=x(from)+(x(to)-x(from))*f
                    val py=y(from)+(y(to)-y(from))*f
                    dot(px,py,4.5f,ink)
                    dot(px,py,2.7f,paper)
                }
            }
            if(via<0)leg(start,target) else{leg(start,via);leg(via,target)}
        }
        if(selected>=0)for(i in 0..35)if(reach.cost[i]>0){
            val a=x(i)+10
            val b=y(i)-10
            dot(a.toFloat(),b.toFloat(),13f,paper)
            dot(a.toFloat(),b.toFloat(),11f,ink)
            label(if(reach.cost[i]==1)"1" else "2",a,b+6,17,sand,heavy)
        }
        for(j in 0..3){
            val t=g.units[j]
            var a=x(t).toFloat()
            var b=y(t).toFloat()
            if(anim>0f&&g.to==t){
                val ratio=1-anim/.21f
                val two=g.via>=0
                val start=if(two&&ratio>.5f)g.via else g.from
                val end=if(two&&ratio<=.5f)g.via else g.to
                val u=if(!two)ratio else if(ratio<=.5f)ratio*2 else ratio*2-1
                a=x(start)+(x(end)-x(start))*u
                b=y(start)+(y(end)-y(start))*u-5f*sin(u*3.14159f)
            }
            if(selected==j)dot(a,b,25f,paper)
            else if(j/2==g.side)panel(a.toInt()-13,b.toInt()+19,26,5,ink)
            save()
            translate(a,b+if(j/2==g.side)sin(clock*4f) else 0f)
            scout(j/2)
            restore()
        }
    }
    private fun Canvas.settings(){
        button(20,if(audio.effects)"Sound on" else "Sound off",15,570,160,52,ocean,paper)
        button(21,if(audio.music)"Music on" else "Music off",185,570,160,52,ocean,paper)
    }
    private fun Canvas.menu(){
        dot(180f,55f,39f,sand)
        panel(133,74,94,14,surf)
        for(i in 0..2){
            save()
            translate(117f+63*i,if(i==1)48f else 61f)
            scale(1.4f,1.4f)
            if(i==1)beacon(0) else scout(i/2)
            restore()
        }
        label("ISLAND TACTICS",180,130,32,paper,heavy)
        label("Pick an island. Race to the rival lighthouse.",180,155,16,foam)
        for(i in 0..5){
            val a=15+(i%2)*170
            val b=172+(i/2)*67
            button(10+i,"",a,b,160,59,if(choice==i)sand else surf,paper)
            label(names[i],a+80,b+25,18,if(choice==i)ink else paper,heavy,151)
            label(rows[i],a+80,b+46,14,if(choice==i)deep else foam)
        }
        label(stats,180,392,16,foam)
        button(0,"Solo race",15,412,160,57,paper,ink,18)
        button(2,"Practice",185,412,160,57,paper,ink,18)
        button(1,"Two players   /   First to two",15,480,330,56,sand,ink,18)
        label("Practice includes undo. Solo records your wins.",180,558,14,foam)
        settings()
    }
    private fun Canvas.play(){
        label(board.name,134,33,24,paper,heavy,242)
        label(details,134,58,15,foam,body,246)
        button(3,"Pause",267,13,79,50,surf,paper)
        panel(14,72,332,43,ink)
        dot(34f,93f,10f,colors[g.side])
        label(status,187,100,20,paper,heavy)
        chart()
        label(objective,180,485,19,sand,heavy,235)
        label(message,180,511,16,paper,body,336)
        label(last,180,537,15,if(g.turn>=40)sand else foam)
        if(board.shell>=0){
            for(i in 0..1){
                val x=if(i==0)43f else 317f
                dot(x,483f,12f,ink)
                dot(x,483f,10f,colors[i])
                label(if(g.armed(i))"✓" else "·",x.toInt(),488,16,paper,heavy)
            }
        }
        button(9,"Rules",16,557,154,53,ocean,paper)
        if(g.mode==Race.PRACTICE)button(7,"Undo",190,557,154,53,sand,ink)
        else button(16,if(selected>=0)"Deselect" else "Move costs",190,557,154,53,ocean,paper)
        label("Move one scout up to 2 points per turn.",180,632,14,foam)
    }
    private fun Canvas.rules(){
        label("How to play",180,66,31,paper,heavy)
        val lines=arrayOf("Move one scout per turn.","Spend up to two points in any direction","except diagonally. Your route may bend.",
            "Grass costs 1. Hills cost 2.","Water and scouts block travel.","You cannot enter your own lighthouse.",
            "On shell islands, stop on either shell","to unlock the rival tower for both scouts.","Then enter that lighthouse to win.",
            "A third repeated position, a trapped team","or 48 turns without a winner is a draw.","In a cup the opener swaps each round.")
        for(i in lines.indices)label(lines[i],180,116+i*31+i/3*13,17,if(i%3==0)sand else paper)
        button(4,"Back to game",26,553,308,57,foam,ink)
    }
    private fun Canvas.overlay(){
        val ended=page==Page.RESULT
        val local=g.mode==Race.LOCAL
        val hasNext=ended && (if(local)!g.finished() else g.outcome==0&&g.stage<5)
        val header=when{
            !ended->"Paused"
            g.outcome==Race.DRAW->"Draw"
            local&&g.finished()->"${team[g.outcome]} wins the cup!"
            g.outcome==0->"Red wins!"
            else->"Blue wins!"
        }
        label(board.name,180,67,22,foam)
        save()
        translate(180f,135f)
        scale(2.1f,2.1f)
        if(!ended||g.outcome==Race.DRAW)beacon(g.side) else scout(g.outcome)
        restore()
        label(header,180,224,29,sand,heavy)
        label(if(local)"Red ${g.score[0]}   –   Blue ${g.score[1]}" else details,180,259,18,paper)
        label(when{
            !ended->"Your current turn is saved."
            g.outcome==Race.DRAW->"No points this round."
            local->"First to two wins the cup."
            g.outcome==1->"Blue reached your lighthouse."
            else->"You reached the blue lighthouse."
        },180,286,16,foam)
        when{
            !ended->button(4,"Resume",31,314,298,55,sand,ink)
            hasNext->button(8,if(local)"Next round" else "Next island",31,314,298,55,sand,ink)
            local->button(1,"New cup",31,314,298,55,sand,ink)
            else->button(6,"Retry island",31,314,298,55,sand,ink)
        }
        if(!ended||hasNext&&!local)button(6,"Restart island",31,381,298,55,ocean,paper)
        else if(g.mode==Race.PRACTICE)button(7,"Undo last turn",31,381,298,55,ocean,paper)
        button(5,"Island map",31,448,298,55,ocean,paper)
        settings()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(measuring){
            clock=(clock+dt.toFloat())%96f
            anim=max(0f,anim-dt.toFloat())
            if(g.bot()){
                botWait-=dt.toFloat()
                if(botWait<=0f){
                    val old=g.ready
                    if(g.botMove())stepped(old)
                }
            }
        }
        c.water()
        when(page){
            Page.MAP->c.menu()
            Page.PLAY->c.play()
            Page.RULES->c.rules()
            else->c.overlay()
        }
        return measuring
    }
    init{show(if(page==Page.PLAY)Page.PAUSE else page)}
}
