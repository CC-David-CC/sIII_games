package com.ksu.phonegames.last_train_home

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.util.Log
import com.ksu.phonegames.core.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio) {
    private enum class Page { MENU,INTRO,BOARD,READ,NAME,FEEDBACK,HINT,PROOF,CHOICE,END,PAUSE,REPLAY,INFER,LINKS }
    private val navy=0xff142339.toInt()
    private val panelInk=0xff203952.toInt()
    private val night=0xff0d192b.toInt()
    private val red=0xffa94337.toInt()
    private val gold=0xffffc575.toInt()
    private val cream=0xfffff3d5.toInt()
    private val mint=0xff90d8bd.toInt()
    private val muted=0xffbfd2d7.toInt()
    private val gray=0xffc6b99c.toInt()
    private val serif=Typeface.create("serif",Typeface.NORMAL)
    private val titleFont=Typeface.create("serif",Typeface.BOLD)
    private val cases=Array(3){Casebook(context.assets.open("case$it.txt"))}
    private val progress=Array(3){Casebook.Progress(prefs.getString("save$it","")!!)}
    private var i=(saved?.getInt("case") ?: 0).coerceIn(cases.indices)
    private val book get()=cases[i]
    private val p get()=progress[i]
    private var page=Page.valueOf(saved?.getString("page") ?: "MENU")
    private var resume=Page.valueOf(saved?.getString("resume") ?: "MENU")
    private var focus=saved?.getInt("file") ?: 0
    private var leaf=saved?.getInt("leaf") ?: 0
    private var feedback=saved?.getInt("feedback") ?: 0
    private var key=""
    private var lines=emptyList<String>()
    private var opened=false
    private var paragraphKey=""
    private var paragraphSize=17
    private var paragraphLines=emptyList<String>()
    private var pins=""
    private var pageText=""
    private var t=0.0
    private val path=Path()
    private val paperPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=serif;textSize=16f;color=navy}
    override val measuring get()=page!=Page.PAUSE

    override fun save(out:Bundle){
        out.putString("page",page.name)
        out.putString("resume",resume.name)
        out.putInt("case",i)
        out.putInt("file",focus)
        out.putInt("leaf",leaf)
        out.putInt("feedback",feedback)
    }
    init{
        // An old Android task may be reopened after this case was restarted.
        val state=if(page==Page.PAUSE)resume else page
        val stale=when(state){
            Page.END->p.choice<0
            Page.NAME->p.step!=3
            Page.INFER->p.step>=3
            Page.PROOF,Page.CHOICE->p.step!=4 || p.choice>=0
            Page.READ->focus !in 0 until p.count() || p.step==4
            Page.FEEDBACK->p.step==4 || feedback==Casebook.RETHINK&&p.step>=3
            Page.LINKS,Page.BOARD,Page.HINT->p.step==4
            else->false
        }
        if(stale){page=Page.MENU;resume=Page.MENU}
    }
    private fun store(){
        prefs.edit().putString("save$i",p.save()).apply()
    }
    private fun show(next:Page){
        page=next
        clearButtons()
        invalidate()
        opened=false
    }
    private fun menu(){store();show(Page.MENU)}
    override fun pause(){
        if(page!=Page.PAUSE && page!=Page.MENU){
            resume=page;show(Page.PAUSE)
        }
        store()
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.LINKS,Page.READ,Page.FEEDBACK,Page.HINT,Page.NAME,Page.INFER->show(Page.BOARD)
            Page.CHOICE->show(Page.PROOF)
            Page.PAUSE->show(resume)
            Page.REPLAY->show(if(p.choice>=0)Page.END else Page.PAUSE)
            else->menu()
        }
        return true
    }
    private fun open(index:Int){
        i=index
        audio.play(Cue.TRAIN)
        show(when{
            p.choice>=0->Page.END
            p.step==4->Page.PROOF
            p.step!=0 || p.seen!=0->Page.BOARD
            else->Page.INTRO
        })
    }
    private fun read(index:Int){
        focus=index
        leaf=0
        p.seen=p.seen or (1 shl focus)
        store()
        show(Page.READ)
    }
    private fun submit(who:Int){
        feedback=book.submit(p,who)
        store()
        Log.i("Express","stage=$i result=$feedback linked=${p.step} hints=${p.hints}")
        when(feedback){
            Casebook.ASK->show(Page.INFER)
            Casebook.LINK->{audio.play(Cue.LINK);read(p.step+5)}
            Casebook.PROVEN->{audio.play(Cue.DONE);show(Page.PROOF)}
            else->{audio.play(Cue.DOUBT);show(Page.FEEDBACK)}
        }
    }
    override fun activate(id:Int){
        if(id!=5 && id !in 20..23)audio.play(if(id in 10..18 || id==3 || id==4)Cue.PAPER else Cue.KEY)
        when(id){
            in 10..18->read(id-10)
            in 26..28->open(id-26)
            0->pause()
            1->back()
            2->show(Page.BOARD)
            3->{leaf--;opened=false}
            4->{leaf++;opened=false}
            5->if(p.step==3)show(Page.NAME) else submit(-1)
            6->{
                if(p.toggle(focus)){store();show(Page.BOARD)}
            }
            7->{p.pins=0;store();show(Page.BOARD)}
            8->show(Page.HINT)
            9->{p.hints=p.hints or (1 shl p.step);store();show(Page.HINT)}
            19->show(Page.CHOICE)
            20,21->submit(id-20)
            22,23->{
                if(p.resolve(id-22)){
                    store()
                    Log.i("Express","stage=$i decision=${p.choice} medal=${p.medal} errors=${p.errors}")
                    audio.play(Cue.DONE)
                    show(Page.END)
                }
            }
            24->show(Page.REPLAY)
            25->{p.restart();store();show(Page.INTRO)}
            29->menu()
            30->{audio.effects=!audio.effects;if(audio.effects)audio.play(Cue.KEY)}
            31->audio.music=!audio.music
            32->show(Page.INTRO)
            33->if(i<2)open(i+1) else menu()
            34->show(Page.REPLAY)
            in 35..37->submit(id-35)
            38->if(p.step in 1..3)show(Page.LINKS)
        }
    }
    private fun pinNames():String{
        val names=ArrayList<String>()
        for(j in 0 until p.count())if(p.pinned(j))names.add(book.files[j][1])
        return names.joinToString("  +  ").ifEmpty{"Open a file to pin it"}
    }
    private fun wrap(text:String,paint:Paint,width:Int):List<String>{
        val out=ArrayList<String>()
        var line=""
        for(word in text.split(" ")){
            val test=if(line.isEmpty())word else "$line $word"
            if(paint.measureText(test)>width && line.isNotEmpty()){
                out.add(line)
                line=word
            }else line=test
        }
        if(line.isNotEmpty())out.add(line)
        return out
    }
    private fun Canvas.paragraph(text:String,y:Int,h:Int,size:Int=17,c:Int=navy){
        val b=paperPaint
        b.color=c
        if(paragraphKey!=text){
            paragraphKey=text
            paragraphSize=size
            while(true){
                b.textSize=paragraphSize.toFloat()
                paragraphLines=wrap(text,b,300)
                if(paragraphLines.size*(paragraphSize+5)<=h || paragraphSize<=12)break
                paragraphSize--
            }
        }
        val s=paragraphSize
        b.textSize=s.toFloat()
        for((k,line) in paragraphLines.withIndex())drawText(line,30f,(y+s+k*(s+5)).toFloat(),b)
    }
    private fun pageCount()=(lines.size+9)/10
    private fun prepare(){
        if(page==Page.READ){
            val file=book.files[focus]
            val id="$i.$focus"
            if(key!=id){
                key=id
                paperPaint.textSize=16f
                lines=file.drop(3).flatMap{wrap(it,paperPaint,300)+""}.dropLast(1)
            }
            leaf=leaf.coerceIn(0,pageCount()-1)
        }
        pageText="Page ${leaf+1} of ${pageCount()}"
        pins=pinNames()
        contentDescription=when(page){
            Page.MENU->"Last Train Home"
            Page.READ->"Reading ${book.files[focus][1]} page ${leaf+1} of ${pageCount()}"
            Page.BOARD->"Notebook ${p.step+1} "+pinNames()
            Page.END->"Solved ${book.header[0]} decision ${p.choice+1} "+if(p.hints==0)"Unassisted" else "Assisted"
            Page.FEEDBACK->if(feedback!=Casebook.NO_MATCH)"Reconsider" else "No match"
            else->page.name
        }
        opened=true
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean=with(c){
        if(!opened)prepare()
        t+=dt
        drawColor(navy)
        if(page==Page.MENU){
            menuScreen()
        }else if(page==Page.PAUSE){
            window(0,251)
            label("Off duty",180,230,35,cream,titleFont)
            label("Your notebook is saved",180,295,18,mint)
            button(1,"Resume",17,330,326,66,gold,navy)
            button(29,"Case list",17,408,326,63,panelInk,cream)
            soundBar(489)
            if(p.choice<0)button(34,"Restart this case",17,550,326,58,panelInk,gold)
        }else{
            top()
            when(page){
                Page.READ->readScreen()
                Page.BOARD->board()
                Page.LINKS->links()
                else->dialog()
            }
        }
        page==Page.MENU || page==Page.BOARD || page==Page.READ || page==Page.INTRO
    }
    private fun Canvas.top(){
        label(book.header[0],139,32,19,cream,titleFont,250)
        button(0,"Pause",276,7,75,46,panelInk,gold,14)
    }
    private fun Canvas.soundBar(y:Int){
        button(30,if(audio.effects)"Sound on" else "Sound off",17,y,158,49,panelInk,cream)
        button(31,if(audio.music)"Music on" else "Music off",185,y,158,49,panelInk,cream)
    }
    private fun Canvas.menuScreen(){
        window(0,220)
        engine()
        label("LAST TRAIN HOME",180,211,29,cream,titleFont,329)
        label("Three mysteries on the coastal express",180,248,17,mint)
        for(j in 0..2){
            val pos=275+j*86
            val s=progress[j]
            val b=cases[j]
            val note=when{
                s.choice>=0->if(s.medal)"No-hint star" else "Solved"
                s.seen!=0->"Resume"
                else->"Open"
            }
            button(26+j,"",17,pos,326,77,panelInk,gold)
            label(b.header[1],61,pos+45,19,gold,heavy)
            label(b.header[0],181,pos+31,17,cream,titleFont,160)
            label(b.header[2],188,pos+55,13,muted)
            label(note,303,pos+45,13,mint,body,72)
        }
        label("Resolve a case without hints to earn a star",180,549,15,muted)
        soundBar(567)
    }
    private fun Canvas.links(){
        label("Conductor’s log",180,93,24,gold,titleFont)
        for(j in 0 until p.step){
            val pair=book.round[j][0]
            val question=book.question[j]
            val y=112+142*j
            panel(15,y,330,132,cream)
            label(book.files[pair[0]-'0'][1]+"  +  "+book.files[pair[1]-'0'][1],180,y+23,16,red,titleFont,308)
            paragraph(question[0],y+31,65,15)
            label(question[question[4].toInt()+1],180,y+115,16,navy,heavy,301)
        }
        button(2,"Back to notebook",15,555,330,61,gold,navy)
    }
    private fun Canvas.board(){
        window(60,119)
        panel(14,71,332,99,cream)
        if(p.step>0)button(38,"Log   ›",242,73,98,29,navy,gold,14)
        label(if(p.step==3)"FINAL REPORT" else "LEAD  ${p.step+1} / 3",if(p.step>0)123 else 180,95,13,red,heavy)
        paragraph(book.round[p.step][1],102,64,16)
        for(j in 0..8){
            val x=14+j%3*112
            val y=184+j/3*75
            if(j>=p.count()){
                panel(x,y,106,69,night)
                label("Lead ${j-5}",x+53,y+40,15,muted)
            }else{
                val pinned=p.pinned(j)
                button(10+j,"",x,y,106,69,if(pinned)gold else panelInk,cream)
                if(pinned){
                    dot(x+14f,y+14f,5f,red)
                    dot(x+13f,y+12f,1.6f,cream)
                }
                val ink=if(pinned)navy else cream
                label(if(pinned)"PINNED" else if(p.visited(j))"READ" else "OPEN",x+53,y+22,11,if(pinned)red else mint,heavy)
                label(book.files[j][1],x+53,y+49,16,ink,body,99)
            }
        }
        label("EVIDENCE",180,433,12,gold,heavy)
        label(pins,180,460,18,cream,titleFont,322)
        if(p.full())button(5,if(p.step==3)"Name the liar" else "Compare files",15,478,330,62,mint,navy,19)
        else label("Pin two files to compare them",180,517,17,muted)
        button(32,"Brief",15,555,102,61,panelInk,cream)
        button(7,"Unpin all",126,555,108,61,panelInk,cream)
        button(8,"Hint",243,555,102,61,panelInk,gold)
    }
    private fun Canvas.readScreen(){
        window(60,135)
        val file=book.files[focus]
        illustration(file[0])
        panel(13,181,334,325,cream)
        label(file[2],180,212,19,red,titleFont,307)
        paperPaint.textSize=16f;paperPaint.color=navy
        for(k in 0..9){
            val j=10*leaf+k
            if(j<lines.size)drawText(lines[j],30f,241f+k*23,paperPaint)
        }
        label(pageText,180,490,14,red)
        button(2,"Notebook",14,515,111,49,panelInk,cream)
        if(leaf>0)button(3,"Previous",131,515,105,49,panelInk,cream)
        if(leaf+1<pageCount())button(4,"Next",242,515,104,49,mint,navy)
        if(p.full() && !p.pinned(focus))label("Unpin a file in your notebook first",180,602,16,gold)
        else button(6,if(p.pinned(focus))"Unpin this file" else "Pin as evidence",14,573,332,52,gold,navy)
    }

    private fun Canvas.dialog(){
        window(61,132)
        val finale=book.ending
        val r=book.round[minOf(3,p.step)]
        val hint=p.hints and (1 shl p.step)!=0
        val heading:String
        val bodyText:String
        var sub=book.header[2]
        when(page){
            Page.INTRO->{
                illustration(if(i==0)"case" else if(i==1)"paper" else "lamp")
                heading=book.header[1]+"   "+book.header[2]
                bodyText=book.header[3]
                sub="Open files and pin two for each lead."
                button(2,"Open notebook",16,477,328,64,gold,navy)
                button(29,"All cases",16,554,328,60,panelInk,cream)
            }
            Page.NAME->{
                illustration("paper")
                heading="Who lied?"
                bodyText=r[1]+" Your report will include the two files pinned in your notebook."
                sub=pinNames()
                for(j in 0..1)button(20+j,book.files[j][2],16+j*168,477,160,64,gold,navy)
                button(2,"Check the evidence",16,554,328,60,panelInk,cream)
            }
            Page.INFER->{
                val q=book.question[p.step]
                illustration("paper")
                panel(13,181,334,186,cream)
                label("What follows?",180,213,20,red,titleFont)
                paragraph(q[0],228,91)
                label(pins,180,346,16,red,body,304)
                for(j in 0..2)button(35+j,q[j+1],16,382+j*62,328,55,gold,navy)
                button(2,"Check your notes",16,568,328,51,panelInk,cream)
                return
            }
            Page.FEEDBACK->{
                illustration("paper")
                val rethink=feedback==Casebook.RETHINK
                val person=feedback==Casebook.WRONG_PERSON || rethink
                heading=if(person)"Read the claims again" else "No match"
                bodyText=if(rethink)book.question[p.step][5] else if(person)"The documents you chose are sound. Read the statements again. Which person could not possibly have told the truth?" else r[3]
                sub=pinNames()
                button(if(person)5 else 7,if(person)"Revise your report" else "Unpin both and retry",16,477,328,64,gold,navy)
                button(2,"Keep both pins",16,554,328,60,panelInk,cream)
            }
            Page.HINT->{
                illustration("letter")
                heading=if(hint)"A second opinion" else "Ask the guard?"
                bodyText=if(hint)r[2] else "The guard can point you to the right files. Taking a hint means you won't earn a star on this run. You can still solve the case and choose its ending."
                sub=if(hint)"Hint used" else "Reading this notice costs nothing."
                if(!hint)button(9,"Show hint",16,477,328,64,gold,navy)
                button(2,"Back to notebook",16,554,328,60,panelInk,cream)
            }
            Page.PROOF->{
                illustration(book.files[finale[0].toInt()][0])
                heading=finale[1]
                bodyText=finale[2]
                sub="Report accepted"
                button(19,"Make your decision",16,492,328,71,gold,navy)
            }
            Page.CHOICE->{
                illustration("letter")
                heading="What do you do?"
                bodyText=finale[2]
                sub="Your choice sets this ending."
                for(j in 0..1)button(22+j,finale[3+2*j],16,477+j*77,328,65,if(j==0)gold else mint,navy,17)
            }
            Page.END->{
                illustration("clock")
                heading=finale[3+2*p.choice]
                bodyText=finale[4+2*p.choice]
                sub=(if(p.hints==0)"★  No-hint star" else "Solved with help")+"   •   ${Integer.bitCount(p.history)}/2 endings"
                button(33,if(i==2)"Back to departures" else "Next mystery",16,477,328,64,gold,navy)
                button(29,"Case list",16,554,159,60,panelInk,cream)
                button(24,"Replay",185,554,159,60,panelInk,cream)
            }
            Page.REPLAY->{
                illustration("clock")
                heading="Reopen this case?"
                bodyText="Start with an empty notebook and choose your ending again. You keep your stars and the record of endings discovered."
                button(25,"Start again",16,477,328,64,gold,navy)
                button(1,"Cancel",16,554,328,60,panelInk,cream)
            }
            else->return
        }
        panel(13,181,334,280,cream)
        label(heading,180,218,19,red,titleFont,306)
        paragraph(bodyText,234,184)
        label(sub,180,439,16,red,body,304)
    }

    private fun Canvas.tri(x:Float,y:Float,w:Float,h:Float,c:Int){
        path.reset();path.moveTo(x,y);path.lineTo(x+w,y+h);path.lineTo(x-w,y+h);path.close()
        brush.color=c;drawPath(path,brush)
    }
    // The pattern repeats every three objects. Keep it in local coordinates
    // so moving the camera does not rebuild every silhouette on every draw.
    private fun Path.peak(x:Float,y:Float,w:Float,h:Float){
        moveTo(x,y);lineTo(x+w,y+h);lineTo(x-w,y+h);close()
    }
    private val mountains=Path().apply{
        for(k in 0..7)peak(k*98f,42f+k%3*12,84f,99f)
    }
    private val snow=Path().apply{
        for(k in 0..7)peak(k*98f,42f+k%3*12,17f,20f)
    }
    private val firs=Path().apply{
        for(k in 0..10){
            peak(k*58f,80f+k%3*5,22f,49f)
            peak(k*58f,98f+k%3*5,27f,48f)
        }
    }
    private fun Canvas.window(top:Int,h:Int){
        save()
        translate(0f,top.toFloat())
        clipRect(0,0,360,h)
        panel(0,0,360,h,panelInk,0f)
        for(k in 0..20)dot((k*87%357).toFloat(),(k*17%88).toFloat(),if(k%3==0)1.4f else .7f,cream)
        dot(296f,44f,27f,cream)
        dot(286f,38f,22f,panelInk)
        save()
        translate(-(t*6%(98*3)).toFloat(),0f)
        brush.color=0xff3c5366.toInt()
        drawPath(mountains,brush)
        brush.color=muted
        drawPath(snow,brush)
        restore()
        panel(0,107,360,h-100,0xff385c70.toInt(),0f)
        // Moonlight on the passing water, with the distant lamps moving
        // more slowly than trees at the window.
        for(k in 0..11){
            val x=k*43-(t*9%(43*3)).toInt()
            panel(x,103-k%3*3,4,4,gold,1f)
        }
        for(k in 0..9){
            panel(288+(kotlin.math.sin(t*1.6+k)*9).toInt()-k,109+k*6,8+k*2,2,0x99ffdfa4.toInt(),1f)
        }
        save()
        translate(-(t*25%(58*3)).toFloat(),0f)
        brush.color=night
        drawPath(firs,brush)
        restore()
        panel(0,h-17,360,17,night,1f)
        for(x in 8..355 step 340)panel(x,0,4,h,0xff89624e.toInt())
        restore()
    }
    private fun Canvas.engine(){
        panel(0,171,360,51,night,0f)
        panel(23,103,178,51,red,4f)
        panel(23,95,181,11,night)
        for(x in 34..194 step 23)panel(x,112,15,21,gold,3f)
        panel(210,83,52,71,red,3f)
        panel(219,94,34,26,gold,3f)
        panel(203,78,65,9,night)
        panel(290,89,19,28,night,3f)
        panel(285,84,29,11,night,2f)
        panel(251,112,74,43,night)
        panel(19,145,307,7,gold)
        dot(324f,123f,19f,0x2dffc575);dot(324f,123f,13f,0x44ffc575)
        dot(324f,123f,9f,gold);dot(324f,123f,5f,cream)
        for(j in 0..7){
            val x=47+j*37f
            dot(x,156f,16f,night)
            dot(x,156f,12f,0xff8d5947.toInt())
            dot(x,156f,8f,night)
            dot(x+4*kotlin.math.sin(t*4).toFloat(),156+4*kotlin.math.cos(t*4).toFloat(),2.5f,gold)
        }
        for(j in 0..6){
            val u=((t*.4+j/7f)%1).toFloat()
            dot(301-u*148,86-u*70,6+17*u,0x55f2e9d6)
        }
    }
    private fun Canvas.illustration(kind:String){
        save()
        translate(180f,123f)
        when(kind){
            "vera","kit","mina","ada","otto","nell"->portrait(kind)
            "clock"->{
                dot(0f,0f,51f,night);dot(0f,0f,46f,gold);dot(0f,0f,41f,cream)
                repeat(12){panel(-1,-38,3,6,red);rotate(30f)}
                val time=if(page==Page.READ)when(i){0->1226;1->1428;else->246}
                    else intArrayOf(1272,1428,256)[i]
                save()
                rotate(6f*(time%60));panel(-2,-31,4,33,navy)
                restore()
                rotate(time*.5f);panel(-3,-23,6,25,navy);dot(0f,0f,5f,red)
            }
            "case"->{
                panel(-25,-42,50,29,night)
                panel(-16,-35,32,20,gold)
                panel(-72,-26,144,76,night)
                panel(-68,-23,136,68,0xff9f563c.toInt())
                panel(-68,-3,136,4,night)
                for(x in -50..42 step 92){
                    panel(x,-23,10,68,0xff633b33.toInt(),1f)
                    panel(x-3,-10,16,17,gold,3f)
                }
                panel(-11,-7,22,16,gold,4f)
                dot(0f,0f,4f,night)
                tri(1f,-9f,17f,-8f,gold)
            }
            "lamp"->{
                dot(0f,-21f,27f,night);dot(0f,-21f,23f,muted)
                panel(-26,-24,52,65,night)
                panel(-18,-14,36,44,red)
                dot(0f,8f,29f,0x55ff9154);dot(0f,11f,14f,gold)
                panel(-32,-31,64,18,night)
                label("ER",0,-17,13,cream)
                panel(-32,35,64,12,night)
            }
            "ticket"->{
                rotate(-7f)
                panel(-84,-39,168,78,gold)
                label("WEST PIER", -17,-13,16,red,heavy)
                label(if(focus==4)"2880" else "2891",-17,21,25,navy,titleFont)
                for(y in -33..35 step 8)panel(44,y,2,5,red)
                if(focus==4)dot(63f,1f,10f,navy) else tri(63f,12f,12f,-22f,navy)
            }
            "map"->{
                panel(-74,-41,148,86,cream,3f)
                panel(-74,-12,148,29,0xff5893aa.toInt(),0f)
                panel(-73,0,146,6,night)
                tri(-52f,-33f,6f,15f,red)
                label("N",-36,-21,11,navy)
                label("W",-61,33,13,navy)
                label("E",61,33,13,navy)
            }
            "photo"->{
                for(j in -1..1 step 2){
                    save();translate(j*45f,0f);rotate(j*8f)
                    panel(-42,-41,84,90,cream,2f)
                    panel(-38,-37,76,73,navy,1f)
                    dot(0f,0f,12f,red)
                    label("17",23,-22,11,cream)
                    if(j==1){
                        scale(-1f,1f)
                        label("ER",0,4,11,cream)
                    }else{
                        panel(-17,-13,11,49,night,1f)
                        panel(-37,25,74,11,night,1f)
                    }
                    restore()
                }
            }
            else->{
                rotate(-6f)
                panel(-64,-39,124,87,night)
                panel(-58,-43,124,86,if(kind=="board")muted else cream)
                if(i==1 && page==Page.READ && focus in 3..7){
                    val order=focus==3 || focus==4 || focus==6
                    label(if(order)"ORDER 46" else "14",4,-19,14,red,titleFont)
                    label(if(focus==4)"North Dock" else "Briar Halt",4,6,15,navy,titleFont)
                    label(if(order)"M Bell" else "6 soup    5 tea",4,29,13,red,slant)
                }else{
                    for(j in 0..4)panel(-41,-25+j*12,if(j%2==0)62 else 89,4,gray)
                    dot(36f,18f,16f,red);dot(36f,18f,9f,gold)
                }
            }
        }
        restore()
    }
    private fun Canvas.portrait(name:String){
        val hair=when(name){"vera","kit"->0xff773e2c.toInt();"otto"->gray;else->night}
        val skin=when(name){"mina","nell"->0xffae684d.toInt();"ada"->0xffd19467.toInt();else->0xffffc28a.toInt()}
        val coat=when(name){"vera","ada"->red;"kit","nell"->0xff487967.toInt();else->navy}
        val curls=name=="vera" || name=="ada"
        panel(-57,26,114,52,coat,27f)
        tri(0f,57f,22f,-32f,cream)
        if(curls)for(x in -29..29 step 58)dot(x.toFloat(),2f,20f,hair)
        dot(0f,-15f,36f,hair)
        panel(-29,-29,58,61,skin,26f)
        val blink=(t+focus*.47)%3.85<.12
        val glance=if((t+focus)%5.5<1)-1.1f else .65f
        for(j in -1..1 step 2){
            dot(j*28f,0f,6f,skin)
            panel(j*12-6,-11,12,3,hair)
            if(blink)panel(j*12-4,-2,9,2,hair)
            else{
                dot(j*12f,-2f,4.6f,cream)
                dot(j*12f+glance,-2f,3f,night)
                dot(j*12f+glance+1,-3f,.92f,cream)
            }
            if(name=="otto" || name=="nell"){
                brush.style=Paint.Style.STROKE;brush.strokeWidth=2f
                dot(j*12f,-2f,10f,navy);brush.style=Paint.Style.FILL
            }
        }
        if(name=="otto" || name=="nell")panel(-3,-3,6,2,night)
        tri(1f,-2f,4f,11f,0xff955138.toInt())
        panel(-7,15,14,3,red)
        if(name=="otto")panel(-14,11,28,7,cream)
        if(name=="kit")panel(-13,10,26,5,hair)
        if(name=="mina" || name=="nell" || name=="kit"){
            panel(-35,-51,70,24,coat,12f)
            panel(-42,-33,84,9,night)
            if(name=="mina")dot(0f,-40f,6f,gold)
        }else{
            dot(-18f,-31f,18f,hair);dot(12f,-35f,17f,hair)
            dot(-26f,-30f,6f,if(curls)gold else red)
        }
        if(curls)panel(-25,27,50,13,gold)
        else tri(0f,48f,7f,-15f,red)
    }
}
