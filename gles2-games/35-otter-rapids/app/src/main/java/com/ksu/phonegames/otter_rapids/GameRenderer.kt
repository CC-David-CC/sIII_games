package com.ksu.phonegames.otter_rapids

import android.content.*
import android.graphics.*
import android.hardware.*
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class GameRenderer(context:Context,private val prefs:SharedPreferences,
    private val audio:GameAudio<Cue>,saved:Bundle?):ArcadeView(context,audio),SensorEventListener{
    private enum class Page{MAP,RIDE,REST,RESULT,TILT}
    private val art=Story()
    private val pine=0xff143f45.toInt()
    private val teal=0xff226568.toInt()
    private val paper=0xffffebbc.toInt()
    private val lemon=0xffffcf4f.toInt()
    private val grass=0xff95e868.toInt()
    private val mist=0xffbce7df.toInt()
    private val coral=0xffff9988.toInt()
    private val ink=0xff413043.toInt()
    private val motion=context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor=motion.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var tilt=prefs.getBoolean("tilt",false) && sensor!=null
    private var neutral=prefs.getFloat("neutral",0f)
    private var filtered=0f
    private var gotSample=false
    private var listening=false
    private var adjustingRide=saved?.getBoolean("adjustRide")?:false
    private var level=saved?.getInt("level")?:0
    @Suppress("DEPRECATION")
    private var r=saved?.getSerializable("river") as? River ?:River(level,true)
    private var page=when(saved?.getString("page")){
        "RIDE","REST"->Page.REST
        "TILT"->if(adjustingRide)Page.REST else Page.MAP
        "RESULT"->Page.RESULT
        else->Page.MAP
    }
    private val records=IntArray(12){prefs.getInt("r$it",-1)}
    private var finger=-1
    private var elapsed=0.0
    private var data=""
    private var title=""
    private var arrow=Path()
    override val measuring get()=page==Page.RIDE && r.state==River.PLAY
    init{refresh()}
    private fun refresh(){
        title=River.NAMES[level]
        data="${r.ducks} / ${r.total}"
        contentDescription=when(page){
            Page.MAP->"Otter Rapids. $title. "+if(tilt)"Tilt" else "Drag"
            Page.RIDE->if(r.state==River.READY)"Ready. $title" else "Paddling. $data rescued. ${r.stars} stars."
            Page.REST->"Paused. $data rescued."
            Page.RESULT->if(r.state==River.HOME)"Home. $data rescued. ${r.stars} stars." else "Retry. $data rescued."
            Page.TILT->"Tilt setup. Hold level and set center."
        }
    }
    private fun stopSensor(){
        if(listening)motion.unregisterListener(this)
        listening=false
        gotSample=false
    }
    private fun show(next:Page){
        clearButtons()
        finger=-1
        stopSensor()
        page=next
        if(sensor!=null && (next==Page.TILT || (tilt && next==Page.RIDE)))
            listening=motion.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME)
        refresh()
        invalidate()
    }
    override fun onDetachedFromWindow(){stopSensor();super.onDetachedFromWindow()}
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
    override fun onSensorChanged(e:SensorEvent){
        if(!listening)return
        filtered=if(!gotSample)e.values[0] else .79f*filtered+.21f*e.values[0]
        gotSample=true
        if(page==Page.TILT)invalidate()
        if(page==Page.RIDE && r.state==River.PLAY && finger<0)r.steer(River.lean(filtered.toDouble(),neutral.toDouble()))
    }
    override fun pause(){
        if(page==Page.RIDE){r.target=r.x;show(Page.REST)}
        else if(page==Page.TILT)finishSetup()
    }
    override fun save(out:Bundle){
        out.putSerializable("river",r)
        out.putString("page",page.name)
        out.putInt("level",level)
        out.putBoolean("adjustRide",adjustingRide)
    }
    override fun back():Boolean{
        if(page==Page.MAP)return false
        if(page==Page.RIDE||page==Page.TILT)pause() else show(Page.MAP)
        return true
    }
    private fun finishSetup(){
        show(if(adjustingRide)Page.REST else Page.MAP)
        adjustingRide=false
    }
    private fun start(gentle:Boolean){
        r=River(level,gentle)
        show(Page.RIDE)
    }
    override fun activate(id:Int){
        audio.play(Cue.PICK)
        when(id){
            in 1..6->{level=id-1;refresh()}
            7->start(true)
            8->start(false)
            9->{adjustingRide=page==Page.REST;show(Page.TILT)}
            10->audio.effects=!audio.effects
            11->audio.music=!audio.music
            12->pause()
            13->show(Page.RIDE)
            14->if(page==Page.TILT)finishSetup() else show(Page.MAP)
            15->start(r.gentle)
            16->{level=(level+1)%6;start(r.gentle)}
            17,18->{
                if(id==17 && !gotSample)return
                tilt=id==17
                if(tilt)neutral=filtered
                prefs.edit().putBoolean("tilt",tilt).putFloat("neutral",neutral).apply()
                finishSetup()
            }
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=Page.RIDE)return
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->if(y>=77f){
                finger=e.getPointerId(0)
                r.steer(x.toDouble())
                refresh()
            }
            MotionEvent.ACTION_MOVE->{
                val i=e.findPointerIndex(finger)
                if(i>=0)r.steer(e.getX(i)*360.0/width)
            }
            MotionEvent.ACTION_CANCEL->{finger=-1;r.target=r.x}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->if(e.getPointerId(e.actionIndex)==finger){
                r.steer(x.toDouble())
                finger=-1
            }
        }
    }
    private fun tick(dt:Double){
        val friends=r.ducks
        val stars=r.stars
        val splashes=r.splashes
        r.advance(dt)
        when{
            r.state>=River.HOME->{
                if(r.state==River.HOME){
                    val key=level+if(r.gentle)0 else 6
                    val mark=r.stars+if(r.ducks==r.total && r.splashes==0)4 else 0
                    val old=max(0,records[key])
                    records[key]=max(old%4,mark%4) + if(old>=4 || mark>=4)4 else 0
                    prefs.edit().putInt("r$key",records[key]).apply()
                    audio.play(Cue.WIN)
                }else audio.play(Cue.MISS)
                Log.i("Otter","stage=${level+1} gentle=${r.gentle} home=${r.state==River.HOME} ducklings=${r.ducks} stars=${r.stars} splashes=${r.splashes}")
                show(Page.RESULT)
            }
            r.ducks!=friends->{audio.play(Cue.PAL);refresh()}
            r.stars!=stars->{audio.play(Cue.STAR);refresh()}
            r.splashes!=splashes->audio.play(Cue.BOUNCE)
        }
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page!=Page.REST)elapsed+=dt
        if(page==Page.RIDE)tick(dt)
        c.drawColor(pine)
        when(page){
            Page.MAP->c.menu()
            Page.RIDE->c.ride()
            Page.REST->c.rest()
            Page.RESULT->c.result()
            Page.TILT->c.tiltPage()
        }
        return page!=Page.REST && page!=Page.TILT
    }
    private fun bob(i:Int=0)=sin(elapsed*3+i).toFloat()*3
    private fun Canvas.arrow(x:Int,y:Int,s:Int,dir:Int,color:Int){
        arrow.rewind()
        arrow.moveTo((x-dir*s*.6).toFloat(),(y-s).toFloat())
        arrow.lineTo((x+dir*s).toFloat(),y.toFloat())
        arrow.lineTo((x-dir*s*.6).toFloat(),(y+s).toFloat())
        arrow.close()
        brush.color=color
        drawPath(arrow,brush)
    }
    private fun Canvas.playButton(id:Int,label:String,x:Int,y:Int,w:Int,color:Int){
        button(id,"",x,y,w,68,color,pine,18,23f)
        arrow(x+29,y+34,15,1,ink)
        label(label,x+w/2+15,y+40,18,ink,heavy,w-55)
    }
    private fun Canvas.settings(){
        button(9,if(tilt)"Tilt setup" else "Drag / tilt",12,570,110,53,teal,paper,15)
        button(10,if(audio.effects)"Sound on" else "Sound off",128,570,106,53,teal,paper,15)
        button(11,if(audio.music)"Music on" else "Music off",240,570,108,53,teal,paper,15)
    }
    private fun Canvas.menu(){
        save();clipRect(0,0,360,226)
        art.river(this,level,(elapsed*25).toFloat())
        art.stamp(this,art.boats[level%3],173f,138f+bob(),175f)
        art.stamp(this,art.duck,62f,174f+bob(2),59f)
        art.stamp(this,art.mama,285f,158f+bob(3),71f)
        restore()
        label("OTTER RAPIDS",180,42,32,pine,slant)
        label("OTTER RAPIDS",180,39,32,paper,slant)
        label(title,180,260,23,paper,heavy)
        for(i in 0..5){
            val best=max(records[i],records[i+6])
            button(i+1,(i+1).toString(),13+56*i,278,53,54,if(i==level)lemon else teal,
                if(i==level)ink else paper,20,18f)
            if(best>=0)art.stamp(this,if(best>=4)art.star else art.duck,53f+i*56,329f,24f)
        }
        art.stamp(this,art.duck,66f,377f+bob(1),52f)
        playButton(7,"Gentle",104,344,236,grass)
        art.stamp(this,art.foam,66f,459f+bob(2),55f)
        playButton(8,"Rapids",104,425,236,lemon)
        val a=records[level];val b=records[level+6]
        label(if(a<0 && b<0)"Bring the ducklings home!" else
            "Stars   •   Gentle ${if(a<0)"–" else a%4}    Rapids ${if(b<0)"–" else b%4}",180,532,17,mist)
        settings()
    }
    private fun Canvas.ride(){
        save();clipRect(0,73,360,534)
        art.river(this,level,(r.time*r.speed).toFloat())
        val raft=r.x.toFloat()
        val y=River.BOAT.toFloat()
        var goal=-1f
        for(row in r.rows){
            val cy=r.y(row).toFloat()
            if(cy !in 37f..568f)continue
            if(!row.bumped)for(fx in row.foam)art.stamp(this,art.foam,fx.toFloat(),cy,54f)
            if(row.taken || row.type==River.GAP)continue
            val x=r.position(row).toFloat()
            if(row.type==River.FRIEND){
                art.stamp(this,art.duck,x,cy,51f)
                if(cy>y-140 && cy<=y+2)goal=x
            }else art.stamp(this,art.star,x,cy,39+bob())
        }
        if(r.familyY()>40)art.stamp(this,art.mama,180f,r.familyY().toFloat(),83f)
        if(r.state==River.PLAY){
            // Short wakes end at the raft. They freeze with gentle mode.
            for(i in 0..6){
                val t=((r.time*1.9+i*.143)%1).toFloat()
                val radius=3.6f-2*t
                val offset=24+21*t
                dot(raft-offset,y+14+41*t,radius,0x99c6f8ff.toInt())
                dot(raft+offset,y+14+41*t,radius,0x99c6f8ff.toInt())
            }
        }
        for(i in 0 until r.ducks){
            val dx=if(i%2==0)-15 else 15
            art.stamp(this,art.duck,(raft+dx+bob(i)*1.3f),y+40+i/2*26+bob(i),31f)
        }
        art.stamp(this,art.boats[level%3],raft,y-10+bob(),88f)
        if(r.wet>0)for(i in 0..6){
            val a=PI*i/6
            dot(raft+cos(a).toFloat()*38,y-sin(a).toFloat()*42-25,5f,Color.WHITE)
        }
        if(r.spark>0)for(i in 0..6){
            val a=2*PI*i/7
            val radius=45+22*(.55-r.spark)
            dot(raft+(cos(a)*radius).toFloat(),y+(sin(a)*radius).toFloat(),(7*r.spark).toFloat(),lemon)
        }
        if(r.gentle && goal>=0 && abs(raft-goal)>42){
            val d=if(goal<raft)-1 else 1
            arrow((raft+44*d).roundToInt(),373,10,d,lemon)
        }
        if(r.state==River.READY){
            panel(39,157,282,100,pine,30f)
            art.stamp(this,art.duck,89f,197f,57f)
            arrow(139,197,12,1,grass)
            art.stamp(this,art.boats[level%3],192f,201f,77f)
            art.stamp(this,art.star,261f,197f,42f)
            label(if(r.gentle)"Find every duckling" else "Rescue ${r.needed}   •   Avoid splashes",180,246,15,paper)
        }
        restore()
        art.stamp(this,art.duck,33f,34f,45f)
        label(data,85,42,17,paper,heavy)
        if(r.gentle)label("Gentle",195,42,19,grass,heavy)
        else for(i in 0..2)if(i<r.hearts)art.stamp(this,art.heart,153f+38*i,35f,34f)
        button(12,"",282,9,65,54,teal,paper,23,21f)
        panel(305,24,6,24,paper,2f)
        panel(317,24,6,24,paper,2f)
        panel(15,547,330,76,teal,32f)
        panel(47,580,266,9,pine,4f)
        arrow(36,585,10,-1,paper);arrow(324,585,10,1,paper)
        val target=r.target.toFloat()
        if(abs(target-raft)>12f){
            panel(min(raft,target).toInt(),581,abs(target-raft).toInt(),6,grass,3f)
            dot(target,584f,10f,paper)
            dot(target,584f,6f,teal)
        }
        dot(raft,584f,18f,lemon)
        if(tilt&&finger<0){
            panel(178,558,4,10,mist,2f)
            panel(178,602,4,10,mist,2f)
        }
        for(i in 0 until r.stars)art.stamp(this,art.star,150f+i*30,544f,30f)
        if(r.state==River.READY || r.waiting){
            val x=if(r.waiting && goal>=0)goal else 180f+95*sin(elapsed*2).toFloat()
            art.stamp(this,art.hand,x,590f,49f)
        }
    }
    private fun Canvas.rest(){
        art.stamp(this,art.boats[level%3],180f,116f,160f)
        label("Paused",180,237,32,paper,heavy)
        playButton(13,"Resume",40,268,280,grass)
        button(15,"Restart",40,355,280,61,teal,paper)
        button(14,"Map",40,430,280,61,teal,paper)
        button(9,if(tilt)"Recenter or switch to drag" else "Try tilt",40,497,280,43,teal,paper,16)
        button(10,if(audio.effects)"Sound on" else "Sound off",25,548,149,56,teal,paper)
        button(11,if(audio.music)"Music on" else "Music off",186,548,149,56,teal,paper)
    }
    private fun Canvas.result(){
        val home=r.state==River.HOME
        save();clipRect(0,0,360,288)
        art.river(this,r.level,(elapsed*26).toFloat())
        art.stamp(this,art.boats[level%3],119f,117f+bob(),146f)
        art.stamp(this,if(home)art.mama else art.foam,251f,125f+bob(2),101f)
        for(i in 0 until r.ducks)art.stamp(this,art.duck,180f+(i-(r.ducks-1)*.5f)*47,225f+bob(i),55f)
        restore()
        label(if(home)"Welcome home!" else "Try another run",180,336,29,paper,heavy)
        label(if(home)"$data ducklings   •   ${r.stars} stars" else if(r.hearts==0)"Steer around the purple waves" else "Find ${r.needed} ducklings to finish",180,370,18,mist)
        if(home)playButton(16,"Next river",33,397,294,grass)
        else playButton(15,"Try again",33,397,294,lemon)
        button(14,"Map",33,482,140,60,teal,paper)
        if(home)button(15,"Again",187,482,140,60,teal,paper)
        else button(7,"Gentle",187,482,140,60,grass,ink)
        settings()
    }
    private fun Canvas.tiltPage(){
        label("Steering",180,80,30,paper,heavy)
        label(if(listening)"Lower the side you want to visit." else "Tilt unavailable. Drag to steer.",180,121,17,mist)
        label("Hold comfortably, then set the center.",180,150,17,mist)
        panel(23,193,314,163,teal,31f)
        val x=if(gotSample)River.lean(filtered.toDouble(),neutral.toDouble()).toFloat() else 180f
        panel(178,204,4,139,mist,2f)
        art.stamp(this,art.boats[level%3],x,274f,114f)
        if(gotSample)playButton(17,"Set tilt center",33,389,294,grass)
        button(18,"Use drag",33,473,294,60,lemon,ink)
        button(14,if(adjustingRide)"Back to pause" else "Map",33,550,294,56,teal,paper)
    }
}
