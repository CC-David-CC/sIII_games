package com.ksu.phonegames.tile_town

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*

@Suppress("DEPRECATION")
internal class GameRenderer(context:Context, private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>, saved:Bundle?):ArcadeView(context,audio){
    private enum class Page { MENU, PLAY, PAUSE, RESULT, CONFIRM }
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var town=saved?.getSerializable("town") as? Town ?: Town(0,false)
    private var practice=saved?.getBoolean("practice") ?: false
    private var tool=saved?.getInt("tool") ?: 1
    private var cursor=saved?.getInt("cursor") ?: -1
    private val connects=BooleanArray(90)
    private val planLinks=BooleanArray(90)
    private var preview=town.preview(cursor,tool,planLinks)
    private var message=""
    private var dirty=true
    private var clock=0.0
    private var finger=-1
    private var start=-1
    private var pop=-1
    private var popTime=0.0
    private val base=0xff132b39.toInt()
    private val slate=0xff25495b.toInt()
    private val paper=0xfffff1d7.toInt()
    private val mint=0xffa4eac5.toInt()
    private val yellow=0xffffce72.toInt()
    private val red=0xffff9377.toInt()
    private val turf=0xff76b673.toInt()
    private val turf2=0xff87c880.toInt()
    private val shade=0xff50895d.toInt()
    private val road=0xff516777.toInt()
    private val stream=0xff399bc1.toInt()
    private val trunk=0xff835535.toInt()
    private val roof=0xffc75240.toInt()
    private val path=Path()
    private val names=arrayOf("Open Meadow","River Split","Rocky Knoll","Twin Rivers","High Valley")
    private val tools=arrayOf("","Road","Home","Park","Town hall","River","Rock")
    private val goals=arrayOf("Link homes to the hall with roads","One home beyond the river on the right",
        "Two connected homes must touch","Connect roads above and below both rivers",
        "Two homes with separate parks • Keep 10 coins")
    private var hud=""
    private var budget=""
    private var status=""
    private var active=""
    private var objective=""
    private var due=""
    private var selected=""
    override val measuring get()=page==Page.PLAY
    init {if(page==Page.PLAY || page==Page.CONFIRM)page=Page.PAUSE}
    override fun save(out:Bundle){
        out.putSerializable("town",town)
        out.putString("page",page.name)
        out.putInt("tool",tool)
        out.putBoolean("practice",practice)
        out.putInt("cursor",cursor)
    }
    private fun show(next:Page){
        page=next
        finger=-1;start=-1
        clearButtons()
        dirty=true
        invalidate()
    }
    override fun pause(){if(page==Page.PLAY)show(Page.PAUSE)}
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->if(cursor>=0){reset("");invalidate()}else pause()
            Page.PAUSE->show(Page.PLAY)
            Page.CONFIRM->show(Page.PAUSE)
            Page.RESULT->show(Page.MENU)
        }
        return true
    }
    private fun reset(msg:String){
        message=msg;cursor=-1;preview=-1;dirty=true;pop=-1
    }
    private fun saveDraft(){
        if(town.practice)prefs.edit().putString("free${town.site}",town.draft(tool)).apply()
    }
    private fun begin(i:Int){
        val draft=if(practice)Town.openDraft(i,prefs.getString("free$i",null))else null
        town=draft?.town ?: Town(i,practice)
        tool=draft?.tool ?: Town.ROAD
        reset(when {
            draft!=null->"Town restored   •   Changes save automatically"
            practice->"Build freely   •   Changes save automatically"
            else->"Tap a lot beside the hall, then Build"
        })
        show(Page.PLAY)
    }
    private fun reject(msg:String){
        audio.play(Cue.ERROR)
        reset(msg)
    }
    private fun lot(k:Int){
        val y=town
        when{
            cursor==k->build()
            y.grid[k]!=0->{
                val t=y.grid[k]
                val note=when(t){
                    Town.ROAD->if(y.linked[k])"Linked to hall" else "Needs a road to the hall"
                    Town.HOME->if(y.linked[k])"Pays 6 per day" else "Needs a connected road"
                    Town.PARK->if(y.linked[k])"Beside a connected home" else "Needs a connected home"
                    Town.HALL->"Start your road next door"
                    else->"Cannot build here"
                }
                reset(tools[t]+"   •   "+note)
                if(t>=Town.WATER)audio.play(Cue.ERROR)
            }
            !practice && y.used>=4->reject("No permits left   •   End day or undo")
            !practice && y.coins<Town.PRICE[tool]->reject("Not enough coins   •   End day or undo")
            else->{cursor=k;preview=y.preview(k,tool,planLinks);dirty=true}
        }
    }
    private fun build(){
        val k=cursor
        if(town.build(k,tool)){
            saveDraft()
            reset(when{
                tool==Town.HOME && !town.linked[k]->"No tax yet   •   Connect this home"
                tool==Town.PARK && !town.linked[k]->"Place a connected home beside the park"
                town.ready() && !practice->"All goals met   •   End day to finish"
                town.used==4->"No permits left   •   End day for more"
                else->tools[tool]+" built"
            })
            pop=k;popTime=clock
            audio.play(Cue.BUILD)
        }
    }
    private fun day(){
        if(cursor>=0){reset("Plan cancelled");return}
        if(!town.endDay())return
        val y=town
        Log.i("Town","stage=${y.site+1} day=${y.days} tax=${y.income()} coins=${y.coins} homes=${y.homes} parks=${y.parks} state=${y.state}")
        if(y.state!=Town.PLAY){
            val won=y.state==Town.WON
            if(won){
                val key="days${y.site}"
                prefs.edit().putInt(key,minOf(y.days,prefs.getInt(key,99))).apply()
            }
            audio.play(if(won)Cue.WIN else Cue.END)
            show(Page.RESULT)
        }else{
            audio.play(Cue.COIN)
            reset("Collected ${y.income()}   •   Four new permits")
        }
    }
    override fun activate(id:Int){
        when(id){
            in 1..3->{tool=id;saveDraft();reset(tools[id]+" • Dotted lots connect immediately")}
            4->if(town.undo()){saveDraft();reset("Last action undone");audio.play(Cue.UNDO)}else reject("Nothing to undo")
            5->build()
            6->day()
            7->pause()
            8->show(Page.PLAY)
            9->if(town.practice)show(Page.CONFIRM)else begin(town.site)
            20->{
                prefs.edit().remove("free${town.site}").apply()
                begin(town.site)
            }
            in 10..14->begin(id-10)
            15->show(Page.MENU)
            16->begin((town.site+1)%5)
            17->{practice=!practice;dirty=true}
            18->{audio.effects=!audio.effects;audio.play(Cue.BUILD)}
            19->audio.music=!audio.music
        }
    }
    private fun index(x:Float,y:Float)=if(x>=0 && x<360 && y>=102 && y<502)
        (y-102).toInt()/40*9+x.toInt()/40 else -1
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN)return true
        return super.onTouchEvent(e)
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{finger=e.getPointerId(0);start=index(x,y)}
            MotionEvent.ACTION_CANCEL->finger=-1
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(finger==e.getPointerId(e.actionIndex)){
                if(start>=0 && start==index(x,y))lot(start)
                finger=-1
            }
        }
    }
    private fun refresh(){
        dirty=false
        val y=town
        val price=Town.PRICE[tool]
        if(cursor<0)for(k in connects.indices)connects[k]=town.canBuild(k,tool) && Town.NB[k].any{n->
            town.linked[n] && when(tool){
                Town.ROAD->town.grid[n]==Town.ROAD || n==town.hall
                Town.HOME->town.grid[n]==Town.ROAD
                else->town.grid[n]==Town.HOME
            }
        }
        budget=if(practice)"Free build" else "${y.coins} coins   •   ${4-y.used} permits"
        due=if(practice)"Sandbox" else "Day ${minOf(y.cap,y.days+1)}/${y.cap}"
        hud="${y.homes}/${y.need} homes    ${minOf(y.parks,if(y.site==4)2 else 1)}/${if(y.site==4)2 else 1} parks    Tax +${y.income()}"
        objective=(if(y.extra && y.site!=0)"✓  " else "")+goals[y.site]
        selected=if(practice)"Build" else "Build −$price"
        active=if(cursor>=0)"Cancel" else if(practice)"Sites" else "End day"
        status=when{
            cursor<0->message
            preview>=0->tools[tool]+" linked   •   Daily tax will be ${preview*6}"
            tool==Town.PARK->"Park needs a connected home next door"
            else->tools[tool]+" unlinked   •   No new tax"
        }
        val title=when(page){
            Page.MENU->"Tile Town"
            Page.PAUSE->"Paused"
            Page.CONFIRM->"Clear this town?"
            Page.RESULT->if(y.state==Town.WON)"Town complete" else "Deadline"
            else->if(cursor>=0)"Preview" else "Building"
        }
        contentDescription="$title  ${names[y.site]}  $due  $budget  $hud  $status"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        clock+=dt
        if(dirty)refresh()
        drawColor(base)
        if(page==Page.MENU)menu()else{
            field()
            if(page==Page.PLAY)controls()else overlay()
        }
        page==Page.PLAY
    }

    private fun Canvas.sounds(y:Int){
        button(18,if(audio.effects)"Sound on" else "Sound off",16,y,159,48,slate,paper)
        button(19,if(audio.music)"Music on" else "Music off",185,y,159,48,slate,paper)
    }
    private fun Canvas.menu(){
        save();translate(65f,47f);scale(1.9f,1.9f);building(true,true);restore()
        label("TILE TOWN",218,61,37,yellow,slant)
        label("Connect homes by road to the town hall.",180,103,17,paper)
        label("Put a park beside a connected home.",180,128,16,mint)
        for(i in names.indices){
            val y=147+i*67
            val best=prefs.getInt("days$i",0)
            val fg=if(i==0)base else paper
            button(i+10,"",15,y,330,59,if(i==0)yellow else slate,fg)
            label("${i+1}",41,y+37,22,fg,heavy)
            label(names[i],127,y+36,17,fg,heavy,133)
            label(when{
                practice->if(prefs.contains("free$i"))"Continue" else "Free build"
                best==0->"${Town.CAP[i]} days"
                best<=Town.PAR[i]->"★  $best days"
                else->"Best $best days"
            },267,y+35,16,fg)
        }
        val toggle=when{
            practice->"Free build on   •   Tap for challenges"
            names.indices.any{prefs.contains("free$it")}->"Free build   •   Open saved towns"
            else->"Practice   •   Try free building"
        }
        button(17,toggle,16,497,328,53,mint,base)
        sounds(564)
    }
    private fun Canvas.controls(){
        button(7,"Pause",270,9,80,48,slate,paper)
        label(status,180,524,15,if(cursor<0)paper else yellow)
        for(i in 1..3)button(i,if(practice)tools[i] else captions[i],8+(i-1)*116,532,112,45,
            if(tool==i)yellow else slate,if(tool==i)base else paper)
        button(4,"Undo",8,584,95,49,slate,paper)
        if(cursor>=0)button(5,selected,109,584,121,49,mint,base)
        else label(if(practice)"Free" else "Tap a lot",169,614,16,mint)
        button(if(practice && cursor<0)15 else 6,active,236,584,115,49,
            if(cursor>=0)slate else mint,if(cursor>=0)paper else base)
    }
    private val captions=arrayOf("","Road   4","Home   10","Park   6")
    private fun Canvas.overlay(){
        panel(0,0,360,640,0x99000000.toInt(),0f)
        panel(10,76,340,488,base,22f)
        if(page==Page.CONFIRM){
            label("Clear this town?",180,163,28,yellow,heavy)
            label(names[town.site],180,208,20,paper)
            label("All your buildings here will be lost.",180,257,16,paper,body,310)
            button(8,"Keep building",23,301,314,57,yellow,base)
            button(20,"Clear this site",23,390,314,57,slate,paper)
            return
        }
        val pause=page==Page.PAUSE
        val y=town
        val won=y.state==Town.WON
        val par=Town.PAR[y.site]
        label(if(pause)"Paused" else if(won)"Town complete" else "Deadline",180,138,30,if(pause || won)yellow else red,heavy)
        label(names[y.site],180,176,20,paper)
        label(when{
            pause && practice->"Your buildings save automatically."
            pause->"Each connected home pays 6 coins a day."
            won->"Day ${y.days}   •   ${y.coins} coins   •   Best ${prefs.getInt("days${y.site}",0)} days"
            y.homes<y.need->"Connect ${y.need} homes to roads from the hall."
            y.parks==0->"Place a park beside a connected home."
            else->goals[y.site]
        },180,211,16,mint,body,316)
        label(when{
            pause->"Build next to a road, never diagonally."
            won && y.days<=par->"★  Fast finish"
            won->"For a star, finish in $par days."
            else->"Build near the hall first to earn tax early."
        },180,243,16,paper,body,311)
        label(if(pause && practice)"Choose Free build to continue this site." else if(pause)"Undo reverses a build or a whole day." else hud,180,273,15,paper)
        when{
            pause->button(8,"Resume",23,301,314,57,yellow,base)
            won->button(16,if(y.site==4)"Return to Open Meadow" else "Next site",23,301,314,57,yellow,base)
            else->button(9,"Try again",23,301,314,57,yellow,base)
        }
        if(pause || won)button(9,if(pause && practice)"Clear site" else if(pause)"Restart" else "Replay",23,376,150,56,slate,paper)
        button(15,"Sites",if(pause || won)187 else 23,376,if(pause || won)150 else 314,56,slate,paper)
        sounds(469)
    }
    private fun Canvas.field(){
        label(due,50,25,16,yellow,heavy,90)
        label(budget,178,25,16,yellow,body,161)
        label(hud,135,51,16,paper)
        label(objective,180,84,16,mint,body,344)
        panel(0,102,360,400,shade,0f)
        for(k in 0..89){
            val x=k%9*40+20
            val y=k/9*40+122
            val item=town.grid[k]
            if(item==Town.WATER){
                panel(x-20,y-20,40,40,stream,1f)
                val drift=((clock*7+k*7)%22).toInt()
                panel(x-17,y-16+drift,16,2,0xffa7e3e8.toInt())
                panel(x+2,y-6+drift,13,2,0xff79d2e2.toInt())
                continue
            }
            panel(x-19,y-19,38,38,if(k%2==1)turf else turf2,4f)
            if(item==0 && k!=cursor){
                // Four corner dots mark valid lots that connect immediately.
                // Leave remote lots buildable for advance planning.
                if(cursor<0 && connects[k]){
                    for(i in -1..1 step 2)for(j in -1..1 step 2)
                        dot(x+13f*i,y+13f*j,2.5f,paper)
                }
                if(k%4==0){
                    dot(x-8f,y+8f,2f,shade)
                    dot(x-4f,y+5f,1.5f,shade)
                }
                if(k%11==0)dot(x+8f,y-8f,2.5f,paper)
                continue
            }
            save()
            translate(x.toFloat(),y.toFloat())
            val ghost=k==cursor
            val planned=cursor>=0 && planLinks[k] && !town.linked[k] && !ghost
            val link=if(ghost)preview>=0 else town.linked[k] || planned
            if(planned)panel(-19,-19,38,38,mint,4f)
            if(ghost)panel(-19,-19,38,38,if(link)yellow else red,4f)
            if(k==pop && clock-popTime<.28){
                val s=1f+.13f*kotlin.math.sin((clock-popTime)*Math.PI/.28).toFloat()
                scale(s,s)
            }
            when(if(ghost)tool else item){
                Town.HOME->building(false,link)
                Town.HALL->building(true,true)
                Town.ROAD->pave(k,link)
                Town.PARK->park(link)
                Town.ROCK->{
                    panel(-15,-5,26,18,shade,7f)
                    panel(-13,-13,22,23,road,6f)
                    panel(-12,-13,19,11,0xffa5b5b2.toInt(),6f)
                    panel(1,1,15,12,0xff76858c.toInt(),4f)
                    panel(3,1,11,5,0xffbdcac3.toInt(),3f)
                }
            }
            if(planned){
                dot(12f,-12f,8f,base)
                label("+",12,-7,14,mint,heavy)
            }
            if(ghost){
                dot(12f,-12f,8f,base)
                label("?",12,-7,14,paper,heavy)
            }
            restore()
        }
    }
    private fun Canvas.pave(k:Int,linked:Boolean){
        val pavement=if(linked)road else trunk
        panel(-9,-9,18,18,pavement,3f)
        for(n in Town.NB[k]){
            val item=town.grid[n]
            if(item!=Town.ROAD && item!=Town.HALL && item!=Town.HOME && !(cursor==n && tool!=Town.PARK))continue
            save()
            rotate(when(n-k){1->90f;-1->-90f;9->180f;else->0f})
            panel(-9,-20,18,21,pavement,0f)
            panel(-1,-16,2,8,if(linked)paper else red,1f)
            restore()
        }
        dot(0f,0f,3f,if(linked)yellow else red)
    }
    private fun Canvas.building(hall:Boolean,linked:Boolean){
        val c=if(hall)yellow else if(linked)paper else 0xffd7b79f.toInt()
        panel(-15,0,31,17,shade,4f)
        panel(-13,-5,26,19,c,2f)
        panel(-13,-5,26,5,0x44652b22)
        if(hall){
            for(x in -11..9 step 10)panel(x,-1,3,14,paper,1f)
            panel(-16,13,32,3,base)
            panel(-1,-20,2,10,base)
            panel(1,-19,9,5,roof,1f)
        }else{
            panel(6,-13,5,11,trunk,1f)
            panel(-4,3,8,11,trunk,1f)
            for(x in -11..7 step 18)panel(x,2,4,6,if(linked)stream else base,1f)
        }
        path.reset();path.moveTo(-18f,-3f);path.lineTo(0f,-16f);path.lineTo(18f,-3f);path.close()
        brush.color=if(hall)base else if(linked)roof else trunk
        drawPath(path,brush)
        if(hall)dot(0f,-8f,3f,yellow)
        else{
            dot(-11f,-11f,7f,base)
            label(if(linked)"+" else "!",-11,-7,13,if(linked)mint else red,heavy)
        }
    }
    private fun Canvas.park(linked:Boolean){
        panel(-17,-16,34,33,0xff479363.toInt())
        panel(-4,-1,7,17,0xffe4c08c.toInt())
        panel(-8,-4,4,13,trunk)
        dot(-7f,-6f,10f,0xff22634a.toInt())
        dot(-10f,-9f,7f,0xff7fc345.toInt())
        dot(7f,-7f,7f,0xff347954.toInt())
        dot(6f,-9f,5f,if(linked)yellow else mint)
        panel(4,8,11,4,trunk)
        panel(4,5,11,3,0xffffae65.toInt())
    }
}
