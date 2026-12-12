package com.ksu.phonegames.pocket_pet

import android.content.*
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private val kitten=Willow()
    private var pet=Pet.restore(saved?.getString("state")?:prefs.getString("state",null))
    private var page=if(saved?.getBoolean("active")==true)1 else 0
    private var t=0.0
    private var message=""
    private var until=0.0
    private var theme=prefs.getInt("theme",0).coerceIn(0,2)
    private val bows=intArrayOf(0xff40c8bd.toInt(),0xfffd5978.toInt(),0xff638aff.toInt(),
        0xff9873fd.toInt(),0xfff8cc37.toInt(),0xffff91ce.toInt())
    private var closet=prefs.getInt("closet",0) and 63
    private var bow=prefs.getInt("bow",-1).coerceIn(-1,5)
    private var leapUntil=0.0
    private var lean=0f
    private val ink=0xff37253e.toInt()
    private val milk=0xfffff3d6.toInt()
    private val mint=0xff8ae1c3.toInt()
    private val gold=0xffffcc77.toInt()
    private val coral=0xffff9280.toInt()
    private val plum=0xff624666.toInt()
    private val walls=intArrayOf(0xfff9c792.toInt(),0xff9cd9cc.toInt(),0xffb5ade7.toInt())
    private val names=arrayOf("Honey","Fern","Lilac")
    private val stars=IntArray(6){prefs.getInt("best"+it,0)}
    private var unlocked=(stars.count{it>0}).coerceAtMost(5)
    override val measuring get()=page==2
    private fun persist(){
        prefs.edit().putString("state",pet.pack()).putInt("theme",theme)
            .putInt("closet",closet).putInt("bow",bow).apply()
    }
    override fun save(out:Bundle){
        out.putString("state",pet.pack())
        out.putBoolean("active",page!=0)
    }
    override fun pause(){
        if(page==2)page=1
        persist()
    }
    override fun back():Boolean{
        when(page){
            2->pause()
            1,3->page=0
            else->return false
        }
        clearButtons()
        invalidate()
        return true
    }
    private fun notice(s:String){
        message=s
        until=t+1.25
    }
    private fun begin(day:Int){
        pet=Pet(day)
        leapUntil=0.0
        until=0.0
        page=2
        persist()
    }
    override fun activate(id:Int){
        when(id){
            6->{page=2;until=0.0}
            7->pause()
            8->{persist();page=0}
            9->begin(pet.day)
            10->audio.effects=!audio.effects
            11->audio.music=!audio.music
            12->{
                theme=(theme+1)%(1+minOf(2,unlocked))
                if(unlocked==0)notice("Finish day one to unlock Fern")
                persist()
            }
            13->page=3
            in 20..25->if(id-20<=unlocked)begin(id-20)
            14->begin((pet.day+1)%6)
            else->if(page==2 && pet.animation==0.0){
                val task=pet.task()
                if(id==5 && task!=Pet.BED){
                    notice("Not sleepy yet! Finish my wishes")
                    audio.play(Cue.OOPS)
                    return
                }
                when(pet.act(id)){
                    -1->{
                        notice(if(task==0)"Try "+Pet.SNACK[pet.snack()] else "Wait for the green zone")
                        audio.play(Cue.OOPS)
                        persist()
                    }
                    1->{
                        until=0.0
                        audio.play(when(task){0->Cue.NIBBLE;1->Cue.BOUNCE;2->Cue.PURR;else->Cue.SLEEPY})
                        persist()
                    }
                }
            }
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(e.actionMasked!=MotionEvent.ACTION_DOWN)return
        if(page==0 && closet!=0 && x in 86f..274f && y in 161f..345f){
            // Include the bare coat as a choice.
            do {bow=if(bow==5)-1 else bow+1} while(bow>=0 && (closet and (1 shl bow))==0)
            audio.play(Cue.PURR)
            persist()
        }else if(page==2 && pet.spot(x.toDouble(),y.toDouble())){
            leapUntil=t+.5
            lean=if(x<180)-32f else 32f
            if(pet.sightings==3){
                bow=pet.day
                closet=closet or (1 shl bow)
                notice("Day ${bow+1} bow • tap Willow in Menu!")
                audio.play(Cue.RIBBON)
            }else{
                notice("Butterfly!  ${pet.sightings} of 3")
                audio.play(Cue.BOUNCE)
            }
            persist()
        }else if(page==2 && pet.task()==Pet.PAT && x in 100f..260f && y in 151f..330f)activate(4)
    }
    private fun Canvas.butterfly(){
        val x=pet.windowX().toFloat()
        val y=109+5*sin(t*4).toFloat()
        val flutter=5f+3f*sin(t*13).toFloat()
        for(d in -1..1 step 2){
            dot(x+d*flutter,y-3,9f,ink)
            dot(x+d*flutter,y-3,7.4f,bows[pet.day])
            dot(x+d*flutter,y+5,6f,ink)
            dot(x+d*flutter,y+5,4.6f,milk)
            dot(x+d*flutter,y-6,2.6f,milk)
        }
        panel(x.toInt()-2,y.toInt()-7,4,17,ink)
        val hint=if(pet.sightings==0)"Tap me!" else "${pet.sightings} / 3"
        panel(x.toInt()-30,132,60,21,ink)
        label(hint,x.toInt(),147,13,milk,heavy)
    }
    private fun Canvas.bowTie(x:Float,y:Float,index:Int){
        for(d in -1..1 step 2){
            dot(x+d*9,y,9f,ink)
            dot(x+d*9,y,7f,bows[index])
            dot(x+d*11,y-3,1.8f,milk)
        }
        dot(x,y,6f,ink)
        dot(x,y,4.5f,gold)
    }
    private fun Canvas.room(night:Boolean){
        drawColor(ink)
        panel(0,0,360,360,if(night)plum else walls[theme],0f)
        for(i in 0..12)panel(i*30,0,3,360,0x16ffffff,0f)
        panel(39,67,282,222,milk,32f)
        panel(46,74,268,208,if(night)ink else 0xff7fcadd.toInt(),27f)
        dot(255f,131f,26f,gold)
        if(night)dot(244f,124f,23f,ink)
        for(i in 0..9){
            val x=65f+25*i
            if(night)dot(x,95f+(i*37%93),2f,milk)
            panel(x.toInt()-14,208-i*31%36,29,72+i*31%36,if(night)0xff52456a.toInt() else 0xff529699.toInt(),8f)
        }
        if(!night && pet.day==3){
            // Slant the rain behind the window trim.
            brush.strokeWidth=2f
            brush.color=0x88ffffff.toInt()
            for(i in 0..27){
                val y=93f+((i*23+t*95)%153).toFloat()
                val x=70f+i*37%220
                drawLine(x,y,x-4,y+11,brush)
            }
        }
        panel(175,73,10,207,milk)
        panel(43,161,276,8,milk)
        panel(25,275,310,14,milk)
        panel(0,325,360,78,0xffbd7160.toInt(),0f)
        for(i in 0..5)panel(i*70,325,3,78,0x4437253e,0f)
        for(i in 0..4)dot(36f+11*sin(i*1.5).toFloat(),255f+i*9,12f,0xff427c70.toInt())
        panel(13,292,45,39,coral)
        panel(66,305,228,76,plum,39f)
        panel(66,297,228,70,if(theme==1)mint else coral,36f)
        panel(82,306,196,46,0xffa34c58.toInt(),26f)
        val task=pet.task()
        val pose=when{
            night->4
            task>=Pet.SLEEP->2
            pet.animation>0 && task==0->5
            task==Pet.BED->3
            else->task
        }
        val jump=if(task==1 && pet.animation>0 && page!=0)sin(pet.animation*PI/.68).toFloat() else 0f
        val reach=if(t<leapUntil && pet.animation==0.0)sin((leapUntil-t)*2*PI).toFloat() else 0f
        val x=180f+(pet.target().toFloat()-180)*jump+lean*reach
        val y=350f-48*jump-33*reach
        val frame=if(jump>.2 || reach>.1)1 else (t*2.5).toInt()%2
        kitten.show(this,x,y,if(reach>.1)1 else pose,frame)
        if(!night && bow>=0)bowTie(x,y-56f+if(reach>.1 || jump>.2)-9f else frame*4f,bow)
        if(page==2 && !night && pet.sightings<3 && pet.animation==0.0)butterfly()
        if(page==0 && closet!=0){
            panel(64,91,232,30,ink)
            label("Tap Willow to dress up • ${Integer.bitCount(closet)}/6",180,112,15,gold,heavy)
        }
        if(night)label("z Z",265,228+(5*sin(t*3)).toInt(),24,milk,heavy)
        if(task==2 && pet.animation>0)label("♥",243,169,35,coral,heavy)
        panel(0,390,360,250,ink,0f)
    }
    private fun Canvas.soundButtons(){
        button(10,"Sound "+if(audio.effects)"on" else "off",14,573,157,51,plum,milk)
        button(11,"Music "+if(audio.music)"on" else "off",188,573,158,51,plum,milk)
    }
    private fun Canvas.menu(){
        panel(0,0,360,67,ink,0f)
        label(if(page==1)"Paused" else "Willow’s window",180,43,28,milk,heavy)
        if(page==3){
            panel(0,70,360,570,ink,0f)
            label("Start a fresh day",180,122,25,gold,heavy)
            label("Replaces today’s routine   •   ${Integer.bitCount(closet)}/6 bows",180,155,16,milk)
            for(i in 0..5){
                val y=182+i*57
                if(i<=unlocked)button(20+i,"Day "+(i+1)+"    "+Pet.DAYS[i]+"    "+stars[i]+"/3",20,y,320,49,mint,ink)
                else label("Day "+(i+1)+"    •    Locked",180,y+31,17,milk)
                if((closet and (1 shl i))!=0)bowTie(314f,y+24f,i)
            }
            button(8,"Back",20,557,320,54,plum,milk)
            return
        }
        label(if(t<until)message else "Day "+(pet.day+1)+"   •   "+Pet.DAYS[pet.day],180,418,19,milk)
        button(6,if(page==1)"Resume" else if(pet.task()==Pet.DREAM)"See ribbons" else "Visit Willow",14,436,332,59,mint,ink,21)
        button(if(page==1)9 else 13,if(page==1)"Restart day" else "Day album",14,506,157,54,gold,ink)
        if(page==1)button(8,"Menu",188,506,158,54,plum,milk)
        else button(12,"Room • "+names[theme],188,506,158,54,coral,ink)
        soundButtons()
    }
    private fun Canvas.play(){
        val task=pet.task()
        panel(0,0,360,68,ink,0f)
        label("Day "+(pet.day+1)+"   •   "+Pet.DAYS[pet.day],129,28,19,milk,heavy,249)
        label("Hunger "+pet.hunger+"     Energy "+pet.energy,129,53,16,mint)
        if(task==Pet.DREAM){
            label("Sweet dreams",180,435,29,milk,heavy)
            label("Ribbons   "+pet.stars()+"/3      Best   "+stars[pet.day]+"/3",180,471,20,gold)
            val reward=when{
                pet.day<2->"Room unlocked • "+names[pet.day+1]
                closet==63->"All six bows are yours!"
                pet.sightings==3->"Bows collected • ${Integer.bitCount(closet)}/6"
                else->"Tap three butterflies to collect a bow"
            }
            label(reward,180,502,16,milk)
            button(14,if(pet.day==5)"Play from day one" else "Next day",14,519,332,50,mint,ink)
            button(9,"Retry",14,579,157,48,plum,milk)
            button(8,"Menu",188,579,158,48,plum,milk)
            return
        }
        button(7,"Pause",270,9,80,50,plum,milk)
        val goal=Pet.TASKS[pet.day].length
        val prompt=when(task){
            0->"I’d love "+Pet.SNACK[pet.snack()]+"!"
            1->"Catch the yarn in green"
            2->"Tap my head for a scratch"
            3->"Tuck me in"
            else->"Dreaming…"
        }
        label(if(t<until)message else prompt,180,429,21,if(t<until)coral else milk,heavy)
        panel(20,446,320,6,plum)
        panel(20,446,320*minOf(pet.step,goal)/goal,6,gold)
        when(task){
            0->for(i in 0..2)button(i,Pet.SNACK[i],12+i*114,486,108,67,if(i==1)coral else gold,ink,17)
            1->{
                panel(15,493,330,12,plum)
                panel(pet.target().toInt()-pet.radius(),480,pet.radius()*2,38,mint)
                val x=pet.yarn().toFloat()
                dot(x,499f,20f,ink)
                dot(x,499f,16f,coral)
                brush.color=milk
                brush.strokeWidth=2f
                for(i in -1..1)drawLine(x-10,506f+i*5,x+10,492f+i*5,brush)
                button(3,"Catch",12,533,336,52,mint,ink,20)
            }
            2->button(4,"Scratch ears",12,488,336,64,mint,ink,20)
            3->button(5,"Bedtime",12,488,336,64,mint,ink,20)
            else->{
                label("Waking up with full energy",180,515,19,milk)
                panel(40,548,280,12,plum)
                panel(40,548,(280*(1-pet.animation/5)).toInt(),12,mint)
            }
        }
        if(task<3)button(5,"Bed  •  "+pet.step+" / "+goal+" wishes",14,592,332,44,plum,milk)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page!=1)t+=dt
        if(page==2){
            val before=pet.task()
            pet.tick(dt)
            if(before!=Pet.DREAM && pet.task()==Pet.DREAM){
                stars[pet.day]=maxOf(stars[pet.day],pet.stars())
                unlocked=maxOf(unlocked,minOf(5,pet.day+1))
                prefs.edit().putInt("best"+pet.day,stars[pet.day]).apply()
                persist()
                audio.play(Cue.RIBBON)
                Log.i("Willow","stage="+(pet.day+1)+" misses="+pet.misses+" ribbons="+pet.stars())
            }
        }
        val night=pet.task()>=Pet.SLEEP && (page!=0 || closet==0)
        c.room(night)
        if(page==2)c.play() else c.menu()
        val cue=when{
            page==0->"Visit Willow"
            page==1->"Paused"
            page==3->"Day album"
            pet.task()==Pet.DREAM->"Sweet dreams"
            pet.task()==Pet.SLEEP->"Dreaming"
            pet.animation>0->"Happy"
            pet.task()==0->Pet.SNACK[pet.snack()]
            pet.task()==1->if(abs(pet.yarn()-pet.target())<=pet.radius())"Catch" else "Wait"
            pet.task()==2->"Scratch"
            else->"Bedtime"
        }
        if(contentDescription!=cue)contentDescription=cue
        return page!=1 && page!=3
    }
}
