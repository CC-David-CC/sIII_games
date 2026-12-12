package com.ksu.phonegames.the_lantern_map

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import com.ksu.phonegames.core.*
import com.ksu.phonegames.the_lantern_map.Story.*
import kotlin.math.*

internal class GameRenderer(
    context: Context, private val prefs: SharedPreferences,
    private val audio: GameAudio<Cue>, saved: Bundle?
) : ArcadeView(context,audio) {
    private val s=Story.load(saved?.getString("page") ?: prefs.getString("page",null))
    private val art=Art()
    private val display=Typeface.create("serif",Typeface.BOLD)
    private val ivory=0xffffedc8.toInt()
    private val dark=0xff14223b.toInt()
    private val yellow=0xffffc551.toInt()
    private val peach=0xffffa983.toInt()
    private val titles=arrayOf("Acorn Hollow","A Star for Pip","Snowbird Hill")
    private val intro=arrayOf("The wind shook down Dot’s acorns.","Three stars fell out of Pip’s sky.","Pipkin lost three red bells.")
    private val questions=arrayOf("What shall Dot do with the acorns?","What will light Pip’s way home?","Where can the bells sing again?")
    private val places=arrayOf("Plant","Picnic","Sky","Boat","Kite","Snow pal")
    private val making=arrayOf(
        arrayOf("One acorn tucked into the earth.","A twig stretched into the sun.","And look what grew!"),
        arrayOf("Fox spread out the picnic cloth.","Dot brought the big basket.","They filled it to the brim."),
        arrayOf("Fox set a star in the west.","Up went the brightest one.","The third pointed east."),
        arrayOf("Fox found a little red hull.","Up went the sail.","A star perched on the mast."),
        arrayOf("Pipkin unwound a long string.","Fox folded a bright red kite.","They tied a bell to each tip."),
        arrayOf("Fox rolled a giant snowball.","A carrot made a fine nose.","The bells became buttons.")
    )
    private val final=arrayOf(
        "Dot’s new tree fed the whole wood.","Half for Dot and half for Fox.",
        "Pip followed the stars home.","Pip sailed home beside the light.",
        "Music flew over the mountains.","Even a snow pal can sing."
    )
    private val notes=arrayOf(Cue.LOW,Cue.MID,Cue.HIGH)
    private val buildX=arrayOf(intArrayOf(180,179,180),intArrayOf(180,180,180),
        intArrayOf(108,180,250),intArrayOf(180,200,170),
        intArrayOf(166,180,243),intArrayOf(180,180,180))
    private val buildY=arrayOf(intArrayOf(327,274,315),intArrayOf(373,339,291),
        intArrayOf(283,210,264),intArrayOf(371,300,255),
        intArrayOf(331,221,234),intArrayOf(350,296,360))
    private var paused=s.page()!=MAP
    private var time=0.0
    private var idle=0.0
    private var flash=0.0
    private var fx=0
    private var fy=0
    private var audition=-1.0
    private var played=-1
    private var miss=false
    private val pulse get()=(3*sin(time*4)).toInt()
    override val measuring get()=!paused

    init { describe() }
    private fun store(){prefs.edit().putString("page",s.encode()).apply()}
    private fun describe(){
        contentDescription=when{
            paused -> "Paused"
            s.page()==MAP -> "Map "+Integer.bitCount(s.stamps())
            s.page()==FIND -> "Find "+Integer.bitCount(s.found())
            s.page()==CHOOSE -> "Choose"
            s.page()==SONG -> "Song "+s.step()
            s.page()==BUILD -> "Make "+s.step()
            else -> "Ending "+s.ending()
        }
    }
    override fun save(out:Bundle){out.putString("page",s.encode())}
    override fun pause(){
        if(s.page()!=MAP)paused=true
        flash=0.0
        audition=-1.0
        describe()
    }
    override fun back():Boolean{
        if(!paused && s.page()==MAP)return false
        audition=-1.0
        clearButtons()
        paused=!paused
        describe()
        invalidate()
        return true
    }
    private fun sparkle(x:Int,y:Int,bad:Boolean=false){
        fx=x
        fy=y
        flash=.65
        miss=bad
    }
    override fun activate(id:Int){
        audition=-1.0
        if(id==16){
            played=-1
            audition=0.0
            idle=0.0
            return
        }
        var cue=Cue.PAGE
        when(id){
            0,1,2 -> s.open(id)
            3 -> paused=true
            4 -> paused=false
            5,15 -> {s.map();paused=false}
            6 -> {s.open(s.book());paused=false}
            7 -> audio.effects=!audio.effects
            8 -> audio.music=!audio.music
            9 -> s.revisit()
            else -> {
                val i=id-10
                val page=s.page()
                val r=s.ending()
                when(page){
                    FIND -> sparkle(s.x(i),s.y(i))
                    SONG -> sparkle(68+i*112,561,s.note(s.step())!=i)
                    BUILD -> sparkle(buildX[r][i],buildY[r][i])
                }
                val effect=s.tap(i)
                cue=when{
                    effect==MISS -> Cue.SOFT
                    page==SONG -> notes[i]
                    effect==FINISH -> Cue.STAMP
                    effect==MAKE || effect==FOUND -> Cue.SPARK
                    else -> Cue.PAGE
                }
                if(effect==FINISH)sparkle(180,262)
            }
        }
        idle=if(miss && flash>0) 5.0 else 0.0
        store()
        describe()
        audio.play(cue)
    }

    private fun Canvas.target(slot:Int,x:Int,y:Int,r:Int) {
        if(!paused)button(10+slot,"",x-r,y-r,2*r,2*r,0,0x25ffffff,r=r.toFloat())
    }
    private fun Canvas.caption(text:String,y:Int=489){
        panel(11,y-27,338,43,0xeb12233f.toInt(),20f)
        label(text,180,y,17,ivory,display,319)
    }
    private fun Canvas.map(){
        label("The Lantern",180,90,41,ivory,display,300)
        label("Map",180,144,56,yellow,display)
        with(art) {
            fox(173,305,1.23f,time)
            friend(2,269,256,.68f,time)
            for(i in 0..5)star(118+i*25,321,9,if(s.stamped(i))gold else 0x486283)
        }
        for(i in 0..2){
            val top=337+94*i
            button(i,"",16,top,328,84,ivory,peach,r=22f)
            with(art){
                dot(59,top+41,32,when(i){0->0x98bd7c;1->0x7ec4c9;else->0xeeb49c})
                friend(i,58,top+45,.66f,time+i)
                for(j in 0..1){
                    val x=122+j*46
                    val earned=s.stamped(i*2+j)
                    dot(x,top+58,16,if(earned)gold else 0xeacfaa)
                    if(earned)craft(i*2+j,x,top+58,.22f,3)
                    else star(x,top+58,8,cream)
                }
                dot(312,top+41,21,night)
                poly(cream,307,top+30,307,top+52,322,top+41)
            }
            label(titles[i],188,top+31,21,dark,display,175)
        }
        button(3,"•••",294,9,56,47,dark,ivory,15,24f)
    }
    private fun Canvas.read(){
        val b=s.book()
        val r=s.ending()
        val page=s.page()
        button(3,"Ⅱ",294,10,56,50,dark,ivory,22,24f)
        button(5,"",10,10,56,50,dark,ivory,r=24f)
        with(art){
            poly(cream,22,34,38,20,54,34,50,34,50,46,41,46,41,36,35,36,35,46,26,46,26,34)
        }
        label(titles[b],180,37,21,ivory,display,210)
        for(i in 0..4)dot(140+i*20f,57f,if(i==page)5f else 3f,if(i<=page)yellow else ivory)
        val jump=if(flash>0 && !miss)(9*sin(PI*flash/.65)).toInt() else 0
        if(b==1){
            art.oval(311,440,94,34,0x285282)
            art.oval(317,443,93,31,0x336586)
            for(i in 0..7)art.oval(243+i*16,440+i*29%22,9,1,0x80cfcb)
        }
        if(page==BUILD || page==END)art.landing(r,time)
        art.fox(if(page==CHOOSE)132 else 78,454-jump,if(page==CHOOSE)1.2f else .88f,time)
        art.friend(b,if(page==CHOOSE)244 else 287,419-jump,if(page==CHOOSE)1.27f else .84f,time)
        when(page){
            FIND -> {
                for(i in 0..2){
                    val found=s.found() and (1 shl i)!=0
                    val x=92+i*88
                    art.dot(x,579,31,0x394666)
                    if(found)art.token(b,x,579)
                    else{
                        art.dot(x,579,25,art.night)
                        art.token(b,x,579,.69f)
                        art.dot(x,579,24,art.night,138)
                        val u=s.x(i)
                        val v=s.y(i)
                        art.dot(u,v,32+pulse,0xfff6ad,if(idle>4)185 else 70)
                        art.dot(u,v,23,0xffedbb)
                        art.token(b,u,v,1f+pulse*.018f)
                        target(i,u,v,40)
                    }
                }
                caption(intro[b])
            }
            CHOOSE -> {
                with(art){
                    for(i in 0..2){
                        dot(125+56*i,236-abs(i%2)*25,29,cream)
                        token(b,125+56*i,236-abs(i%2)*25)
                    }
                }
                caption(questions[b])
                for(i in 0..1) {
                    val x=94+172*i
                    val id=2*b+i
                    button(10+i,"",x-78,522,156,106,ivory,peach,r=20f)
                    art.craft(id,x,564,.53f,3)
                    label(places[id],x,616,18,dark,display)
                    if(s.stamped(id))art.star(x+54,545,11,art.gold)
                }
            }
            SONG -> {
                val len=s.length()
                art.craft(r,180,180,.88f,3)
                val w=len*55
                button(16,"",170-w/2,246,w+20,78,dark,0xff31517b.toInt(),r=30f)
                val current=if(audition>=0)played else s.step()
                for(i in 0 until len){
                    val x=180+(2*i-len+1)*27
                    if(i<=current)art.dot(x,285,if(i==current)25 else 23,
                        if(i==current)art.gold else 0x66c5ac)
                    art.dot(x,285,20,art.cream)
                    art.token(s.note(i),x,285,.77f)
                    if(i==current)art.poly(art.gold,x-9,335+pulse,x+9,335+pulse,x,323+pulse)
                }
                caption("Fox played a tune. Can you play it too?")
                for(i in 0..2) {
                    val x=68+i*112
                    val help=if(audition>=0)i==s.note(current) else idle>3 && i==s.note(s.step())
                    button(10+i,"",x-48,526,96,98,if(help)yellow else ivory,peach,r=37f)
                    art.token(i,x,575,1.35f+if(help)pulse*.055f else 0f)
                }
            }
            BUILD -> {
                val k=s.step()
                art.craft(r,180,centerY(r),1.42f,k)
                val x=buildX[r][k]
                val y=buildY[r][k]
                art.dot(x,y,38+pulse,art.gold,132)
                art.dot(x,y,30,art.cream)
                art.star(x,y,20,0xd77921)
                target(k,x,y,62)
                caption(making[r][k])
                for(i in 0..2){
                    art.dot(94+i*86,579,34,if(k==i)art.gold else 0x3e5473)
                    art.craft(r,94+i*86,579,.41f,i+1)
                    if(i>k)art.dot(94+i*86,579,33,art.night,110)
                }
            }
            END -> {
                val y=centerY(r)
                for(i in 0..11){
                    val a=i*PI/6+time*.14
                    art.star(180+(117*cos(a)).toInt(),y+(106*sin(a)).toInt(),5+(i%4),art.gold)
                }
                art.craft(r,180,y,1.42f,3)
                caption(final[r])
                button(9,"",14,530,158,92,ivory,peach,r=25f)
                button(15,"",188,530,158,92,yellow,peach,r=25f)
                art.craft(r xor 1,93,564,.39f,3)
                label("Other ending",93,607,17,dark,display)
                for(i in 0..2)art.star(238+29*i,564,13,art.night)
                label("Map",267,607,17,dark,display)
            }
        }
    }
    private fun centerY(r:Int)=when(r){2,4->262;3->329;else->312}

    private fun Canvas.menu(){
        panel(0,0,360,640,0xa514233e.toInt(),0f)
        panel(28,115,304,418,ivory,31f)
        label("The Lantern Map",180,164,25,dark,display)
        if(s.page()!=MAP) {
            val count=if(s.page()==FIND) Integer.bitCount(s.found()) else s.step()
            val progress=when(s.page()){
                FIND -> "Found "+count+" / 3"
                CHOOSE -> "Two paths"
                SONG -> "Tune "+count+" / "+s.length()
                BUILD -> "Made "+count+" / 3"
                else -> "Ending earned"
            }
            caption(titles[s.book()]+"   •   "+progress,82)
        }
        button(4,"",52,188,256,74,yellow,peach,r=23f)
        art.poly(art.night,167,206,167,242,199,224)
        if(s.page()!=MAP) {
            button(6,"Restart story",52,276,256,51,dark,ivory)
            button(5,"Map",52,337,256,51,dark,ivory)
        }else{
            label("Pick a friend. Find three treasures.",180,310,17,dark,body,256)
            label("Try both endings on each page.",180,350,17,dark,body,256)
        }
        button(7,"Sounds   "+if(audio.effects)"ON" else "OFF",52,399,256,50,dark,ivory)
        button(8,"Music   "+if(audio.music)"ON" else "OFF",52,459,256,50,dark,ivory)
    }

    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(!paused){
            if(audition>=0){
                audition+=dt
                val n=(audition/.55).toInt()
                if(n>=s.length())audition=-1.0
                else if(n>played){
                    played=n
                    audio.play(notes[s.note(n)])
                }
            }
            time+=dt
            idle+=dt
            flash=max(0.0,flash-dt)
        }
        art.landscape(c,s.book(),time)
        if(paused)c.menu()
        else if(s.page()==MAP)c.map()
        else c.read()
        if(flash>0 && !paused){
            val r=14+(48*(.65-flash)).toInt()
            for(i in 0..7){
                val a=i*PI/4+time*.5
                art.star(fx+(cos(a)*r).toInt(),fy+(sin(a)*r).toInt(),2+(8*flash).toInt(),if(miss)art.cream else art.gold)
            }
        }
        return !paused
    }
}
