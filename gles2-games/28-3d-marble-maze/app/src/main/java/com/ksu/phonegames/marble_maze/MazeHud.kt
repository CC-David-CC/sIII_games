package com.ksu.phonegames.marble_maze

import android.content.*
import android.hardware.*
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.graphics.Canvas
import android.view.MotionEvent
import android.util.Log
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class MazeHud(ctx:Context,private val prefs:SharedPreferences,private val audio:GameAudio<Cue>,
    saved:Bundle?,private val scene:GameRenderer,private val gl:GLSurfaceView):ArcadeView(ctx,audio),SensorEventListener{
    private val manager=ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor=manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val ink=0xff141b2e.toInt()
    private val slate=0xff343c58.toInt()
    private val milk=0xffffefd6.toInt()
    private val mint=0xff73ffcd.toInt()
    private val gold=0xffffd585.toInt()
    private val rose=0xffff8894.toInt()
    private var r=saved?.getSerializable("board") as? Roll?:Roll(prefs.getInt("level",0),false)
    private var page=when(saved?.getInt("page")){1,2->2;3->3;else->0}
    private var tilt=sensor!=null && prefs.getBoolean("tilt",true)
    private var finger=-1
    private val neutral=Roll.Neutral()
    private var silence=0.0
    private var fallback=false
    private var u=0.0
    private var v=0.0
    private var cool=0.0
    private var ready=0.0
    fun startSensors(){sensor?.let{manager.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME)}}
    fun stopSensors(){manager.unregisterListener(this)}
    override fun onAccuracyChanged(s:Sensor?,accuracy:Int){}
    override fun onSensorChanged(e:SensorEvent){
        if(page!=1 || !tilt)return
        val x=e.values[0].toDouble()
        val y=e.values[1].toDouble()
        val z=e.values[2].toDouble()
        if(!neutral.valid(x,y,z)){
            release()
            if(!neutral.ready())neutral.reset()
            return
        }
        silence=0.0
        if(!neutral.ready()){
            neutral.add(x,y,z)
            if(neutral.ready()){audio.play(Cue.NEUTRAL);ready=1.1}
        }else{
            u=neutral.horizontal(x)
            v=neutral.vertical(y,z)
        }
    }
    private fun release(){finger=-1;u=0.0;v=0.0}
    private fun calibrate(){
        release()
        neutral.reset()
        silence=0.0
        ready=0.0
        r.vx=0.0;r.vz=0.0;r.ax=0.0;r.az=0.0
    }
    private fun show(p:Int){
        page=p
        release()
        clearButtons()
        if(page==1 && tilt)calibrate()
        contentDescription=when(page){
            0->"Marble Maze"
            1->if(tilt)"Tilt" else "Stick"
            2->"Paused"
            else->if(r.won)"Cleared" else "Three falls"
        }
        invalidate()
    }
    init {show(page)}
    override fun pause(){if(page==1)show(2)}
    override fun back():Boolean{
        if(page==0)return false
        if(page==1)pause() else show(0)
        return true
    }
    override fun save(out:Bundle){out.putInt("page",page);out.putSerializable("board",r)}
    private fun start(i:Int,practice:Boolean){
        r=Roll(i,practice)
        fallback=false
        ready=0.0
        prefs.edit().putInt("level",i).apply()
        show(1)
    }
    override fun activate(id:Int){
        when(id){
            in 0..5->r=Roll(id,false)
            6->start(r.level,false)
            7->start(r.level,true)
            8->pause()
            9->show(1)
            10->start(r.level,r.practice)
            11->show(0)
            12->start(r.level+1,r.practice)
            13->audio.effects=!audio.effects
            14->audio.music=!audio.music
            15,16->{
                fallback=false
                tilt=id==15 && sensor!=null
                prefs.edit().putBoolean("tilt",tilt).apply()
                if(page==1)show(1)
            }
            17->calibrate()
        }
    }
    override fun playTouch(e:MotionEvent,x:Float,y:Float){
        if(page!=1 || tilt)return
        if(e.actionMasked==MotionEvent.ACTION_CANCEL){release();return}
        if(e.actionMasked==MotionEvent.ACTION_DOWN && y>=486 && x in 95f..265f)finger=e.getPointerId(0)
        if(finger<0)return
        if((e.actionMasked==MotionEvent.ACTION_UP || e.actionMasked==MotionEvent.ACTION_POINTER_UP) &&
            e.getPointerId(e.actionIndex)==finger){release();return}
        val k=e.findPointerIndex(finger)
        if(k<0){release();return}
        u=(e.getX(k)*360.0/width-180)/56
        v=(e.getY(k)*640.0/height-556)/56
        val norm=max(1.0,hypot(u,v))
        u/=norm;v/=norm
    }
    private fun Canvas.menu(){
        drawColor(ink)
        label("Marble Maze",180,53,32,milk,heavy)
        label("Find the mint ring • avoid red pits",180,87,18,mint)
        for(i in 0..5){
            val record=prefs.getInt("falls"+i,-1)
            val text=Roll.NAMES[i]+when(record){-1->"";0->"  ★";else->"  ✓"}
            button(i,text,14+i%2*170,113+i/2*62,161,54,if(r.level==i)gold else slate,if(r.level==i)ink else milk)
        }
        label(Roll.TIPS[r.level],180,328,17,milk)
        label(if(tilt)"Hold still to set neutral when you start" else "Drag the pad below the board to steer",180,360,17,mint)
        if(sensor!=null)button(15,"Tilt",14,383,161,53,if(tilt)mint else slate,if(tilt)ink else milk)
        button(16,"Touch stick",184,383,161,53,if(!tilt)mint else slate,if(!tilt)ink else milk)
        button(6,"Play",14,457,161,64,mint,ink,21)
        button(7,"Practice",184,457,161,64,gold,ink,19)
        label("Practice rolls slowly with unlimited tries",180,552,16,milk)
        button(13,"Sound "+if(audio.effects)"on" else "off",14,570,161,53,slate,milk)
        button(14,"Music "+if(audio.music)"on" else "off",184,570,161,53,slate,milk)
    }
    private fun Canvas.play(){
        label(Roll.NAMES[r.level],131,36,23,milk,heavy)
        label((if(r.practice)"Practice" else "Falls "+r.falls+"/3")+"    •    "+r.time.toInt()+" s",131,67,18,gold)
        button(8,"Pause",264,12,84,59,slate,milk)
        label(when{
            r.delay>0->"Fell into a pit • return to start"
            fallback->"No tilt signal • drag the pad"
            tilt && !neutral.ready()->"Hold still • setting neutral"
            tilt && ready>0->"Neutral set • tilt to roll"
            else->Roll.TIPS[r.level]
        },180,109,17,if(r.delay>0)rose else mint)
        if(tilt){
            button(17,"Set neutral",14,496,159,55,gold,ink)
            button(16,"Use stick",185,496,161,55,slate,milk)
            label("Lower the edge you want to roll toward",180,614,16,milk)
            if(!neutral.ready()){
                for(i in 0 until Roll.Neutral.COUNT)
                    panel(47+15*i,572,10,12,if(i<neutral.samples)gold else slate,3f)
            }else{
                val strength=hypot(u,v)
                dot(180f,578f,21f,slate)
                val norm=max(1.0,strength)
                dot(180f+(u*15/norm).toFloat(),578f+(v*15/norm).toFloat(),6f,mint)
                val direction=when{
                    strength<.06->"Level"
                    abs(u)>abs(v)->if(u<0)"Left" else "Right"
                    else->if(v<0)"Up" else "Down"
                }
                label(direction,98,584,17,mint,heavy)
                for(i in 0 until 5)
                    panel(225+13*i,588-4*i,9,6+4*i,if(strength>.06+.2*i)mint else slate,2f)
            }
        }else{
            dot(180f,556f,72f,slate)
            dot(180f,556f,56f,ink)
            dot(180f+u.toFloat()*56,556f+v.toFloat()*56,17f,mint)
            if(sensor!=null)button(15,"Tilt",11,529,82,55,slate,milk)
            label("Drag",304,562,18,milk)
        }
    }
    private fun Canvas.report(){
        val paused=page==2
        val next=r.won && r.level<5
        panel(0,0,360,640,0xaa101326.toInt(),0f)
        panel(12,125,336,390,ink,25f)
        label(if(paused)"Paused" else if(r.won)"Maze clear" else "Three falls",180,188,30,milk,heavy)
        label(Roll.NAMES[r.level]+"    •    "+r.time.toInt()+" s    •    Falls "+r.falls,180,231,18,gold)
        label(when{
            paused && tilt->"Hold still when you resume"
            paused->"Drag the pad • release to slow"
            r.practice->"Practice • no record saved"
            r.won && r.falls==0->"Perfect run • star earned"
            r.won->"Try a clean run for a star"
            else->"Try slower rolls in practice"
        },180,264,17,mint)
        button(if(paused)9 else if(next)12 else 10,if(paused)"Resume" else if(next)"Next maze" else "Retry",28,291,304,59,mint,ink,19)
        if(paused || next)button(10,"Restart",28,363,304,54,slate,milk)
        button(11,"Maze menu",28,431,304,54,slate,milk)
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean{
        if(page==1 && tilt){
            silence+=dt
            if(silence>.25)release()
            if(silence>1.5){
                // Sensor stopped reporting. Keep the same board and offer a
                // working stick without changing the saved control preference.
                tilt=false
                fallback=true
                show(1)
            }
        }
        if(page==1 && (!tilt || neutral.ready())){
            ready-=dt
            cool-=dt
            val falls=r.falls
            r.tick(dt,u,v)
            if(r.won || r.lost()){
                if(r.won && !r.practice){
                    val key="falls"+r.level
                    prefs.edit().putInt(key,minOf(r.falls,prefs.getInt(key,3))).apply()
                }
                Log.i("Roll","stage="+(r.level+1)+" practice="+r.practice+" tilt="+tilt+" falls="+r.falls+" won="+r.won)
                audio.play(if(r.won)Cue.CHIME else Cue.HOLE)
                show(3)
            }else if(r.falls!=falls){release();audio.play(Cue.HOLE)}
            else if(r.hit && cool<=0){audio.play(Cue.KNOCK);cool=.3}
        }
        scene.submit(r,page==1)
        gl.requestRender()
        when(page){0->c.menu();1->c.play();else->c.report()}
        return page==1
    }
}
