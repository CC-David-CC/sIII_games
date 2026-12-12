package com.ksu.phonegames.game42

import android.content.Context
import kotlin.math.*

/** UI thread advances the clock. GL reads a committed tick under this object's lock. */
internal class Shift(context:Context): FixedClock.Step {
    var store=CityStore(context)
    val models=PolicyStore(context.filesDir,context.assets.open("city.nn").use{it.readBytes()})
    var recovery=false
    var city=try {store.load(models)?.let { City.restore(models.current(),it) } ?: City(models.current())}
    catch(e:IllegalArgumentException){
        // Keep the damaged slot for inspection, play on an independent save.
        store.close()
        recovery=true
        store=CityStore(context,2)
        store.load(models)?.let { City.restore(models.current(),it) } ?: City(models.current())
    }
    var original:City?=null
    fun persist(){if(original==null)store.save(city)}
    val world get()=city.world
    val cam=Chase()
    val clock=FixedClock()
    val input=Controls()
    var simUs=0L
    var screen=1
    var mode=3
    var quality=2
    var quiet=false
    var heading=0.0
    var footX=0.0
    var footY=0.0
    var selected=0
    var frame=-1
    var overhead=false
    val reviewing get()=screen==2 && frame>=0
    val person get()=city.people[city.player]
    // The patrol HUD follows only messages this officer has received.
    val responding get()=city.player==1&&person.told>=0&&city.stage in 2..4
    val goalX get()=if(responding)0.0 else city.goalX
    val goalZ get()=if(responding)-150.0 else city.goalZ
    val goalY get()=when{
        responding&&person.informed<0->7.0
        city.shift==7&&!responding->city.people[5].y
        goalZ< -236->12.0
        else->0.0
    }
    fun task():String{
        if(city.player==1&&!city.completed){
            if(responding)return when(city.stage){
                2->"Acknowledge • Act"
                4->"Clear scene • Act"
                else->if(person.informed<0)"Respond • Sail Bridge" else "Lower Quay • take east road"
            }
            if(city.stage==5)return "File report • Act"
        }
        return city.task()
    }
    val driving get()=person.car>=0 && person.seat==0
    val focus get()=if(reviewing) selected else city.player
    val follow get()=if(reviewing) vehicle(selected) else person.car
    fun vehicle(i:Int)=if(i>=64)i-64 else if(reviewing)city.history.car(frame,i) else city.people[i].car
    private val stand=Car(0)
    private val replay=Array(24){Car(city.cars[it].model)}
    val cars get()=if(reviewing) replay else city.cars
    val count get()=cars.size
    val last=Array(24){Pose()}
    val player get()=if(follow>=0) cars[follow] else stand
    val ticks get()=city.tick.toLong()
    val blend get()=if(reviewing)1.0 else clock.alpha()
    val modes=arrayOf("road","wire","collision","finished")
    private var previous=-2
    private var stage=-1
    private var seat=-1
    private var lastSave=0
    init{ reset() }
    private fun syncGear(){
        input.reverse=driving&&city.cars[person.car].reverse
        city.controls.reverse=input.reverse
        clock.active.reverse=input.reverse
        // A queued walking gesture cannot select a gear in the newly boarded car.
        for(i in clock.read until clock.write)clock.commands[i and 255].reverse=input.reverse
    }
    fun reset(){
        clock.reset()
        input.clear()
        city.controls.clear()
        syncGear()
        footX=0.0;footY=0.0
        heading=0.0
        previous=-2
        if(reviewing)for(i in replay.indices){
            val h=city.history
            replay[i].place(h.x(frame,i+64).toDouble(),h.y(frame,i+64).toDouble(),
                h.z(frame,i+64).toDouble(),h.yaw(frame,i+64).toDouble())
        }
        for(i in cars.indices)last[i].capture(cars[i])
        camera()
    }
    private fun camera(){
        val index=follow
        if(index<0){
            if(reviewing){
                val h=city.history
                stand.x=h.x(frame,selected).toDouble();stand.y=h.y(frame,selected).toDouble()
                stand.z=h.z(frame,selected).toDouble();heading=h.yaw(frame,selected).toDouble()
            }else{
                stand.x=person.x;stand.y=person.y;stand.z=person.z
            }
            stand.yaw=heading
        }
        if(previous!=index){
            if(index<0 && previous>=0)heading=cam.heading
            previous=index
            cam.reset(world,player)
        }else cam.update(world,player,input.look,false)
        if(index<0){
            val len=min(4.4,cam.arm)
            cam.x=stand.x-sin(heading)*len;cam.z=stand.z+cos(heading)*len
            cam.y=stand.y+1.22+len*.362
            cam.tx=cam.x+sin(heading)*8;cam.tz=cam.z-cos(heading)*8
            cam.ty=cam.y-2.35
        }
        if(reviewing&&overhead){
            cam.tx=player.x;cam.tz=player.z;cam.ty=player.y
            cam.x=player.x;cam.y=player.y+56;cam.z=player.z+.01
        }
        if(reviewing)cam.save()
    }
    override fun advance(c:Controls){
        for(i in cars.indices)last[i].capture(cars[i])
        city.walkX=footX*cos(heading)+footY*sin(heading)
        city.walkZ=footX*sin(heading)-footY*cos(heading)
        city.controls.copy(c)
        val oldCar=person.car
        city.step()
        if(oldCar!=person.car)syncGear()
        camera()
        if(city.ledger.pending()>0||city.tick-lastSave>=300||stage!=city.stage||seat!=person.car){
            persist();lastSave=city.tick;stage=city.stage;seat=person.car
        }
    }
}
