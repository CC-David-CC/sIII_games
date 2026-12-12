package com.ksu.phonegames.parade_pals

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

private const val ink=0xff292944.toInt()
private const val blue=0xff214a63.toInt()
private const val sky=0xff9be3ef.toInt()
private const val teal=0xff286968.toInt()
private const val red=0xffdf5554.toInt()
private const val rose=0xffff897d.toInt()
private const val mint=0xff7fdfb1.toInt()
private const val gold=0xffffd55b.toInt()
private const val white=0xfffff8de.toInt()
private const val fur=0xffb96544.toInt()
private const val green=0xff639e51.toInt()
private enum class Page { MENU, PLAY, PAUSE, END }

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio){
    private var g=saved?.getSerializable("march") as? March?:March(0,false)
    private var page=Page.values()[saved?.getInt("page")?:0]
    private var rehearsal=saved?.getBoolean("rehearse")?:true
    private var abc=prefs.getBoolean("abc",false)
    private var songOn=prefs.getBoolean("song",true)
    private val track=ParadeTrack()
    private var prepared=false
    private var marker=-99
    private var showBeat=""
    private var progress=""
    private var result=""
    private var response=""
    private var responseTime=0f
    private var cheers=-1
    private var player=-1
    private var pad=-1
    private val cues=Cue.values()
    private val colors=intArrayOf(gold,sky,mint,rose)
    private val signs=arrayOf("circle","star","diamond","heart")
    private val letters=arrayOf("A","B","C","D")
    private val names=arrayOf("Pip","Bo","Dot","Lulu")
    private val best=IntArray(5){prefs.getInt("best$it",0)}
    private val meadow=Bitmap.createBitmap(1080,440,Bitmap.Config.ARGB_8888)
    private val field=Rect(0,70,540,290)
    private val landscape=Canvas(meadow).apply{scale(2f,2f)}
    // API 25 caches the path at its unscaled size. Use a large source for crisp pads.
    private val badgeScale=Matrix().apply{setScale(64f,64f)}
    private val star=Path().apply{
        for(i in 0..9){
            val a=i*PI/5
            val r=if(i%2==0)1f else .48f
            val x=sin(a).toFloat()*r
            val y=-cos(a).toFloat()*r
            if(i==0)moveTo(x,y)else lineTo(x,y)
        }
        close();transform(badgeScale)
    }
    private val heart=Path().apply{
        moveTo(0f,.96f)
        cubicTo(-1.93f,-.37f,-.57f,-1.46f,0f,-.52f)
        cubicTo(.57f,-1.46f,1.93f,-.37f,0f,.96f)
        close();transform(badgeScale)
    }
    override val measuring get()=page==Page.PLAY&& !g.waiting
    override fun save(out:Bundle){
        out.putSerializable("march",g)
        out.putInt("page",page.ordinal)
        out.putBoolean("rehearse",rehearsal)
    }
    override fun pause(){
        if(page==Page.PLAY){
            track.pause()
            show(Page.PAUSE)
        }
    }
    override fun onDetachedFromWindow(){
        track.release()
        super.onDetachedFromWindow()
    }
    override fun back():Boolean{
        when(page){
            Page.MENU->return false
            Page.PLAY->pause()
            Page.PAUSE->resume()
            Page.END->show(Page.MENU)
        }
        return true
    }
    private fun show(p:Page){
        page=p
        if(p==Page.END)result=if(g.practice)"All ${g.count} echoes played!" else "${g.hits} matched   ·   ${g.perfect} on the beat"
        marker=-99
        responseTime=0f
        cheers=-1
        clearButtons()
        player=-1
        pad=-1
        if(page==Page.MENU||page==Page.END){
            track.release()
            prepared=false
        }
        refresh()
        invalidate()
    }
    private fun refresh(){
        marker=g.beatIndex()
        val i=g.index()
        val echo=g.echo()
        showBeat=when{
            marker<0->"Get ready   ${-marker}"
            g.waiting->"Your turn"
            echo->"Play it back!"
            else->"Watch the band"
        }
        progress=if(g.practice)"Practice   /   ${g.hits} of ${g.count}" else "Matches   ${g.hits} of ${g.count}"
        contentDescription=when(page){
            Page.MENU->if(rehearsal)"Practice songs" else "Parade songs"
            Page.PAUSE->"Paused"
            Page.END->"Finish ${g.level+1}|${g.hits}|${g.count}"
            Page.PLAY->when{
                marker<0->"Count ${-marker}"
                g.waiting->"Wait ${i+1} ${signs[g.symbols[i]]}"
                !echo->"Listen ${i+1}"
                g.grade[i]!=0->"Answered ${i+1}"
                else->"Play ${i+1} ${signs[g.symbols[i]]}"
            }
        }
    }
    private fun begin(song:Int){
        g=March(song,rehearsal)
        prepared=false
        resume()
    }
    private fun resume(){
        if(!prepared){
            track.prepare(g,g.playhead)
            prepared=true
            landscape.backdrop(g.level)
        }
        track.volume(songOn)
        show(Page.PLAY)
        if(!g.waiting)track.play()
    }
    private fun finish(){
        Log.i("Parade","stage=${g.level+1} hits=${g.hits}/${g.count} perfect=${g.perfect} wrong=${g.wrong} misses=${g.misses} practice=${g.practice} audio=${track.available}")
        if(!g.practice&&g.hits>best[g.level]){
            best[g.level]=g.hits
            prefs.edit().putInt("best${g.level}",g.hits).apply()
        }
        audio.play(Cue.CHEER)
        show(Page.END)
    }
    private fun update(dt:Double){
        responseTime=max(0f,responseTime-dt.toFloat())
        if(g.waiting)return
        val missed=g.misses
        g.advance(track.time())
        if(g.done){finish();return}
        if(g.waiting)track.pause()
        if(missed<g.misses){cheers=-1;response="Keep marching!";responseTime=.33f}
        if(g.waiting||marker!=g.beatIndex()||missed!=g.misses)refresh()
    }
    override fun activate(id:Int){
        when(id){
            in 10..14->begin(id-10)
            1->pause()
            2->resume()
            3->show(Page.MENU)
            4->begin(g.level)
            5->{rehearsal=!rehearsal;refresh();audio.play(Cue.WOOD)}
            6->{abc=!abc;prefs.edit().putBoolean("abc",abc).apply();audio.play(Cue.WOOD)}
            7->{audio.effects=!audio.effects;audio.play(Cue.WOOD)}
            8->{songOn=!songOn;prefs.edit().putBoolean("song",songOn).apply();track.volume(songOn)}
            9->begin(g.level+1)
            15->{rehearsal=!g.practice;begin(g.level)}
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.PLAY)return
        val id=e.getPointerId(e.actionIndex)
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(player>=0||y<482||y>=622||x<4||x>=356)return
                player=id
                pad=((x-4)/88).toInt()
                val waiting=g.waiting
                val ms=if(waiting)g.playhead else track.time()-(SystemClock.uptimeMillis()-e.eventTime).toInt()
                val grade=g.tap(pad,ms)
                cheers=if(grade>0)pad else -1
                when{
                    grade>0->{
                        audio.play(cues[g.level*4+pad])
                        response=if(g.practice)"You got it!" else if(grade==2)"On the beat!" else "Nice match!"
                        responseTime=.42f
                        if(waiting)track.play()
                    }
                    grade<0->{
                        audio.play(Cue.TRY)
                        response=if(g.practice)"Try the glowing shape." else "Catch the next one!"
                        responseTime=.48f
                    }
                    else->{
                        if(g.beatIndex()<0)audio.play(cues[g.level*4+pad])
                        response=if(g.echo())"Wait for the bounce." else "Listen first."
                        responseTime=.34f
                    }
                }
                refresh()
            }
            MotionEvent.ACTION_CANCEL->{pad=-1;player=-1}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(id==player){pad=-1;player=-1}
        }
    }

    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,c:Int){
        brush.color=c;brush.strokeWidth=w;brush.strokeCap=Paint.Cap.ROUND
        drawLine(x,y,u,v,brush)
    }
    private fun Canvas.badge(i:Int,x:Float,y:Float,r:Float,c:Int){
        when(i){
            0->dot(x,y,r*.88f,c)
            2->{
                save();translate(x,y);rotate(45f)
                val w=(r*.71f).toInt()
                panel(-w,-w,2*w,2*w,c,3f)
                restore()
            }
            else->{
                save();translate(x,y);scale(r/64f,r/64f)
                brush.color=c
                drawPath(if(i==1)star else heart,brush)
                restore()
            }
        }
    }
    private fun Canvas.backdrop(level:Int){
        val sunset=level==4
        drawColor(when(level){1->0xffffddac.toInt();2->0xff9ebdd6.toInt();3->0xffc0bef2.toInt();4->0xff3b4072.toInt();else->sky})
        for(i in 0..7){
            val a=i*86f
            val b=25f+(i*11)%30
            if(sunset){
                badge(1,a,b,7f,white)
                dot(a+20,b+7,2f,gold)
            }else{
                dot(a,b,19f,white);dot(a+20,b-7,19f,white);dot(a+39,b,15f,white)
            }
            dot(a+33f,172f,85f,if(sunset)blue else if(i%2==0)mint else 0xff8dc378.toInt())
        }
        for(i in 0..8){
            val a=i*65
            val b=82+i%3*10
            if(i%2==0){
                panel(a-5,b,10,72,fur)
                for(k in -1..1){
                    dot(a+k*12f,b-15f+abs(k)*9,21f,if(sunset)teal else green)
                    dot(a+k*12f,b-23f+abs(k)*9,13f,if(sunset)blue else 0xff8bc956.toInt())
                    if(level==1)dot(a+12f*k,b-8f+7*k,4f,red)
                }
            }else{
                panel(a-22,b,44,51,white)
                panel(a-25,b-10,50,13,if(i%3==0)rose else red)
                panel(a-16,b+9,13,20,if(sunset)gold else blue)
                panel(a+6,b+9,12,40,fur)
            }
        }
        panel(-2,141,545,80,if(sunset)teal else green,0f)
        for(i in 0..58){
            val x=(i*53%540).toFloat()
            val y=149f+i%9
            dot(x,y,if(sunset)2f else 3f,if(i%2==0)gold else white)
            if(sunset)dot(x,y,6f,0x44ffe082)
        }
        panel(-2,165,545,56,if(level==2)sky else 0xfff3bf89.toInt(),0f)
        for(i in 0..23)panel(i*29%540,177+i*i%40,16,3,if(level==2)white else 0xffe29d70.toInt())
    }
    private fun Canvas.animal(i:Int,bounce:Float,active:Boolean){
        val tint=when(i){0->gold;1->fur;2->mint;else->white}
        val coat=when(i){0->red;1->blue;2->0xff994e7d.toInt();else->teal}
        for(side in -1..1 step 2){
            val x=side*10f
            val y=40f+side*bounce*5
            line(x,23f,x+bounce*side*4,y,8f,ink)
            line(x,y,x+8,y,9f,coat)
        }
        panel(-21,-1,42,36,ink,13f)
        panel(-18,1,36,31,coat,11f)
        panel(-18,22,36,5,gold)
        for(side in -1..1 step 2){
            val x=side*16f
            when(i){
                1->{dot(x,-33f,11f,ink);dot(x,-33f,8f,fur);dot(x,-33f,5f,rose)}
                2->{dot(x,-34f,12f,ink);dot(x,-34f,10f,mint)}
                3->{line(x*.8f,-30f,x,-57f,14f,ink);line(x*.8f,-30f,x,-57f,10f,white);line(x*.8f,-30f,x,-56f,5f,rose)}
            }
        }
        dot(0f,-14f,25f,ink)
        dot(0f,-14f,22.5f,tint)
        if(i==1)dot(3f,-4f,11f,0xffffc887.toInt())
        if(i==0){
            panel(-18,-48,32,15,red,4f)
            panel(-17,-39,37,4,ink)
            badge(1,-1f,-43f,5f,white)
        }
        for(side in -1..1 step 2){
            val a=3f+side*(if(i==2)15 else 9)
            val b=if(i==2)-32f else -18f
            dot(a,b,5f,white);dot(a+1,b,3.5f,ink);dot(a+2,b-1,1f,white)
            dot(side*15f,-6f,3.5f,rose)
        }
        if(i==0)panel(-6,-11,23,9,0xffff8535.toInt())
        else{
            dot(3f,-9f,3f,ink)
            line(3f,-6f,6f,-4f,2f,ink)
            line(6f,-4f,10f,-6f,2f,ink)
        }
        save()
        translate(0f,if(active)-4f else 0f)
        when(i){
            0->{
                line(7f,0f,28f,15f,7f,ink)
                line(7f,0f,28f,15f,4f,gold)
                dot(27f,16f,11f,ink);dot(27f,16f,9f,gold);dot(29f,16f,6f,fur)
                line(9f,14f,20f,12f,6f,gold)
            }
            1->{
                panel(-19,8,42,23,ink,5f)
                panel(-17,10,38,19,red,4f)
                panel(-17,12,38,3,white)
                for(side in -1..1 step 2)line(side*24f,2f,side*9f,if(active)10f else 1f,4f,gold)
            }
            2->{
                line(-4f,19f,28f,-1f,8f,ink)
                line(-4f,19f,28f,-1f,5f,fur)
                dot(-7f,19f,13f,ink);dot(-7f,19f,11f,gold);dot(-7f,19f,5f,fur)
                line(-11f,20f,23f,3f,1.5f,white)
            }
            else->for(side in -1..1 step 2){
                val x=side*19f
                line(x,8f,x,20f,6f,fur)
                dot(x,17f,9f,gold)
                panel(x.toInt()-11,17,22,6,gold)
                dot(x,24f,3f,ink)
            }
        }
        restore()
        dot(-17f,13f,5f,tint)
        dot(16f,9f,5f,tint)
    }
    private fun Canvas.band(time:Float,active:Int){
        val offset=(time*6%180).toInt()
        field.offsetTo(-offset,70)
        drawBitmap(meadow,null,field,null)
        for(i in 0..3){
            val x=48f+88*i
            val step=sin(PI.toFloat()*(time+i))
            val jump=abs(step)*4+if(active==i)7f else 0f
            panel(x.toInt()-24,254,48,8,0x44604343)
            save();translate(x,216-jump);animal(i,step,active==i);restore()
            if(active==i){
                dot(x,122f,19f,white)
                badge(i,x,122f,14f,ink)
            }
        }
    }
    private fun Canvas.settings(){
        button(6,if(abc)"ABC on" else "ABC off",12,569,104,54,teal,white)
        button(7,if(audio.effects)"Sound on" else "Sound off",127,569,106,54,teal,white)
        button(8,if(songOn)"Music on" else "Music off",244,569,104,54,teal,white)
    }
    private fun Canvas.menu(){
        drawColor(ink)
        label("Parade Pals",180,48,35,gold,heavy)
        for(i in 0..3){
            save();translate(48f+88*i,112f);scale(.89f,.89f);animal(i,1f,false);restore()
        }
        label("Watch their song, then play it back.",180,187,17,white)
        for(i in 0..4){
            val a=199+i*55
            val song=March.SONGS[i]
            button(i+10,"",14,a,332,49,if(best[i]>0)mint else white,sky)
            dot(40f,a+24f,17f,ink)
            badge(i%4,40f,a+24f,13f,colors[i%4])
            label(song.name,158,a+31,18,ink,heavy,191)
            val total=song.phrases.size*song.phrases[0].length
            label(if(best[i]>0)"${best[i]} / $total" else if(i==0)"Slow" else "$total taps",298,a+30,16,blue)
        }
        button(5,if(rehearsal)"Practice   /   Wait for me" else "Parade   /   Keep the beat",14,486,332,55,gold,ink,18)
        label("Tap the yellow bar to switch modes.",180,560,14,white)
        settings()
    }
    private fun Canvas.ribbons(player:Int,dt:Float){
        val x=48f+88*player
        for(j in 0..7){
            val d=if(j%2==0)1 else -1
            val px=x+d*(15f+dt*(12+j*3))
            val py=153f-j*5f-99*dt+111*dt*dt
            line(px,py,px+d*5f,py+4,3f,colors[(player+j)%4])
        }
    }
    private fun Canvas.play(){
        val t=g.playhead.toFloat()/g.beat
        val pulse=abs(sin(PI.toFloat()*t))
        val i=g.index()
        val call=g.beatIndex()>=0
        val echo=g.echo()
        val current=if(!call)-1 else g.symbols[i]
        val celebrate=responseTime>0f&&cheers>=0
        val musician=if(pad>=0)pad else if(!echo)current else if(celebrate)cheers else -1
        drawColor(ink)
        band(t,musician)
        if(celebrate)ribbons(cheers,1f-responseTime/.42f)
        val phrases=g.count/g.width
        for(k in 0 until phrases){
            val x=180+(k-(phrases-1)*.5f)*47
            val active=g.phrase()==k
            line(x-18,269f,x+18,269f,5f,ink)
            val passed=(g.settled-k*g.width).coerceIn(0,g.width)
            if(passed>0)line(x-18,269f,x-18+36f*passed/g.width,269f,5f,mint)
            if(active)dot(x-18+36f*passed/g.width,269f,5f,gold)
        }
        label(g.song().name,139,29,22,white,heavy,253)
        label(progress,139,54,16,mint)
        button(1,"Pause",273,10,76,49,teal,white)
        panel(10,279,340,187,blue)
        label(showBeat,180,311,23,if(echo)gold else white,heavy)
        for(j in 0 until g.width){
            val n=g.phrase()*g.width+j
            val symbol=g.symbols[n]
            val x=180+(j-(g.width-1)*.5f)*72
            val selected=call&&i==n
            val done=g.grade[n]
            dot(x,375f,32f,if(selected)gold else ink)
            dot(x,375f,27f,colors[symbol])
            badge(symbol,x,if(abc)369f else 375f,if(abc)14f else 20f,ink)
            if(abc)label(letters[symbol],x.toInt(),396,14,ink,heavy)
            if(selected){
                dot(x,338f-pulse*15,7f,white)
                if(echo && g.accepting(n)){
                    // The two taps meet directly below the note on the beat.
                    val gap=25f*abs(g.playhead-g.centers[n])/g.window
                    dot(x-gap,415f,4f,gold)
                    dot(x+gap,415f,4f,gold)
                }
            }
            if(done!=0){
                dot(x+20,394f,10f,if(done>0)mint else white)
                label(if(done>0)"✓" else "·",x.toInt()+20,400,15,ink,heavy)
            }
        }
        label(when{
            responseTime>0->response
            g.waiting->"Tap the matching shape."
            echo->"Your turn! Follow the bouncing dot."
            else->"Watch first. Your turn comes next."
        },180,443,17,white,body,322)
        for(j in 0..3){
            val x=48+j*88
            val focus=echo&&current==j&&g.accepting(i)
            if(focus)panel(x-43,476,86,150,white,16f)
            panel(x-39,481,78,140,if(pad==j)white else colors[j],13f)
            val y=if(pad==j)541 else 531
            badge(j,x.toFloat(),y.toFloat(),29f,ink)
            label(if(abc)letters[j] else names[j],x,598,if(abc)28 else 17,ink,heavy,74)
        }
    }
    private fun Canvas.overlay(){
        drawColor(ink)
        val end=page==Page.END
        label(if(end)"Parade complete!" else "Paused",180,61,29,gold,heavy)
        for(i in 0..3){
            save();translate(48f+i*88,142f);animal(i,1f,true);restore()
        }
        label(g.song().name,180,230,23,white,heavy)
        label(if(end)result else progress,180,258,18,mint)
        if(end&&!g.practice)for(i in 0..2)badge(1,136f+i*44,289f,17f,if(i<g.stars())gold else blue)
        if(!end)button(2,"Resume",16,311,328,52,gold,ink,19)
        else if(g.level<4)button(9,"Next song",16,311,328,52,gold,ink,19)
        button(4,"Play again",16,374,328,52,blue,white,18)
        button(15,if(g.practice)"Try parade" else "Try practice",16,437,328,52,blue,white,18)
        button(3,"Songbook",16,500,328,52,blue,white,18)
        settings()
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==Page.PLAY)update(dt)
        when(page){
            Page.MENU->c.menu()
            Page.PLAY->c.play()
            else->c.overlay()
        }
        return page==Page.PLAY&&(!g.waiting||responseTime>0)
    }
    init{show(if(page==Page.PLAY)Page.PAUSE else page)}
}
