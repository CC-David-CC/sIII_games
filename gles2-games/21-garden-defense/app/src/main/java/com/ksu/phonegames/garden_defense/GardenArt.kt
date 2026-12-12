package com.ksu.phonegames.garden_defense

import android.graphics.*
import java.util.Random

/** Bake the trail once per route and reuse the same two walking frames per species. */
internal class GardenArt {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val ink=0xff192c32.toInt()
    private val light=0xfffff5d2.toInt()
    private val dark=0xff49392d.toInt()
    private val brass=0xffffb638.toInt()
    private val cyan=0xff41daff.toInt()
    private val shell=intArrayOf(0xfff85136.toInt(),brass,0xff9154d8.toInt())
    private val shine=intArrayOf(0xffffa870.toInt(),light,0xffdaafff.toInt())
    private val foliage=intArrayOf(0xff74ad51.toInt(),0xff97ae48.toInt(),0xff509d89.toInt())
    private val leaf=intArrayOf(0xff3d8946.toInt(),0xff657f37.toInt(),0xff33776e.toInt())
    private val bed=Bitmap.createBitmap(720,720,Bitmap.Config.ARGB_8888)
    private var route:Garden.Path?=null
    private val beetles=Array(6){index->
        val bitmap=Bitmap.createBitmap(88,88,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        c.translate(44f,44f)
        c.scale(2f,2f)
        c.beetle(index/2,index%2)
        bitmap
    }
    private val dest=RectF()
    private fun Canvas.dot(x:Float,y:Float,r:Float,color:Int){
        p.color=color
        drawCircle(x,y,r,p)
    }
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,color:Int){
        p.color=color;p.strokeWidth=w
        drawLine(x,y,u,v,p)
    }
    private fun Canvas.box(x:Int,y:Int,w:Int,h:Int,r:Float,color:Int){
        p.color=color
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r,r,p)
    }
    private fun Canvas.beetle(k:Int,phase:Int){
        val scale=when(k){0->.86f;1->.69f;else->1.05f}
        scale(scale,scale)
        for(i in -1..1){
            val x=i*7f
            val foot=x+if((i+phase)%2==0)3 else -3
            for(sign in -1..1 step 2)line(x,0f,foot,sign*13f,2.8f,ink)
        }
        line(9f,0f,16f,-7f,1.5f,ink)
        line(9f,0f,16f,7f,1.5f,ink)
        dot(7f,0f,7f,ink)
        for(y in -1..1 step 2)dot(10f,y*2.7f,1.7f,light)
        dot(-2f,0f,11f,ink)
        dot(-2f,0f,9.3f,shell[k])
        line(-11f,0f,7f,0f,1.6f,ink)
        if(k==0){
            for(y in -1..1 step 2){
                dot(-6f,y*4f,1.9f,ink)
                dot(1f,y*5f,2.1f,ink)
            }
        }else if(k==1){
            for(y in -1..1 step 2)line(-6f,y*6f,1f,0f,2.6f,ink)
        }else{
            for(i in -1..1)line(i*4f-2, -7f,i*4f-2,7f,1.4f,ink)
            dot(-2f,0f,4f,light)
            dot(-2f,0f,2f,shell[k])
        }
        line(-5f,-7f,-1f,-7.5f,2f,shine[k])
    }
    fun bug(c:Canvas,x:Float,y:Float,k:Int,frame:Int,angle:Float,size:Float=1f){
        c.save()
        c.translate(x,y)
        c.rotate(angle)
        c.scale(size,size)
        dest.set(-22f,-22f,22f,22f)
        p.alpha=255
        c.drawBitmap(beetles[k*2+frame],null,dest,p)
        c.restore()
    }
    private fun Canvas.flower(x:Float,y:Float,color:Int){
        dot(x+1,y+2,5f,0x33163428)
        dot(x-3,y,2.4f,color)
        dot(x+3,y,2.4f,color)
        dot(x,y-3,2.4f,color)
        dot(x,y+3,2.4f,color)
        dot(x,y,2.1f,brass)
    }
    private fun Canvas.paintBed(g:Garden){
        val a=g.path()
        val rng=Random(33L+g.level)
        drawColor(foliage[g.level])
        for(i in 0..540){
            val x=rng.nextInt(360).toFloat()
            val y=rng.nextInt(360)+76f
            if(i%15==0){
                dot(x,y,8f,leaf[g.level])
                flower(x,y,if(i%2==0)light else shine[0])
            }else{
                line(x,y,x-1,y-3,1.4f,0x34033822)
                line(x,y,x+2,y-2,1.5f,0x48fff29a)
            }
        }
        for(i in 0..17)for(y in 80..430 step 350){
            box(i*20,y-4,19,9,2f,0xff9c6538.toInt())
            box(i*20,y-4,19,4,2f,0xffedba76.toInt())
        }
        val n=a.x.lastIndex
        for(layer in 0..2)for(i in 1..n){
            val width=when(layer){0->35f;1->31f;else->24f}
            val color=when(layer){0->leaf[g.level];1->0xffb37b47.toInt();else->0xffefc586.toInt()}
            line(a.x[i-1].toFloat(),a.y[i-1].toFloat(),a.x[i].toFloat(),a.y[i].toFloat(),width,color)
        }
        val b=Garden.Bug()
        for(i in 10 until a.total step 6){
            b.d=i.toDouble()
            a.position(b)
            dot(b.x.toFloat()+rng.nextInt(15)-7,b.y.toFloat()+rng.nextInt(15)-7,1.6f,0x41a66735)
        }
        for(i in 1..n){
            save()
            translate((a.x[i]+a.x[i-1])/2f,(a.y[i]+a.y[i-1])/2f)
            rotate(angle(a,i-1))
            line(-3f,-5f,2f,0f,3f,0xff986039.toInt())
            line(2f,0f,-3f,5f,3f,0xff986039.toInt())
            restore()
        }
        save()
        translate(a.x[0].toFloat(),a.y[0].toFloat())
        dot(0f,1f,17f,dark)
        dot(0f,0f,13f,ink)
        bug(this,0f,0f,0,0,angle(a,0))
        restore()
        save()
        translate(a.x[n].toFloat(),a.y[n].toFloat())
        box(-18,-17,36,36,7f,dark)
        box(-16,-15,32,30,5f,brass)
        box(-13,-12,26,24,4f,ink)
        dot(0f,0f,10f,brass)
        for(i in 0..3){
            rotate(90f)
            line(0f,0f,8f,0f,2.5f,dark)
        }
        dot(0f,0f,3.5f,light)
        restore()
    }
    private fun angle(a:Garden.Path,i:Int)=when{
        a.x[i]<a.x[i+1]->0f
        a.x[i]>a.x[i+1]->180f
        a.y[i]<a.y[i+1]->90f
        else-> -90f
    }
    fun landscape(c:Canvas,g:Garden){
        if(route!==g.path()){
            route=g.path()
            val layer=Canvas(bed)
            layer.scale(2f,2f)
            layer.translate(0f,-75f)
            layer.paintBed(g)
        }
        dest.set(0f,75f,360f,435f)
        p.alpha=255
        c.drawBitmap(bed,null,dest,p)
    }
    fun sprinkler(c:Canvas,plot:Garden.Plot,selected:Boolean){
        c.save()
        c.translate(plot.x.toFloat(),plot.y.toFloat())
        c.dot(0f,3f,18f,0x69152724)
        c.dot(0f,0f,18f,if(selected)brass else if(plot.type==0)light else ink)
        c.dot(0f,0f,15f,if(plot.type==0)0xff816341.toInt() else 0xff465972.toInt())
        if(plot.type==0){
            c.line(-6f,0f,6f,0f,3f,light)
            c.line(0f,-6f,0f,6f,3f,light)
        }else{
            val long=plot.type==Garden.LONG
            val color=if(long)brass else cyan
            c.dot(0f,0f,11.5f,ink)
            c.save()
            if(long){
                val aimed=plot.cooldown>0
                val yaw=if(aimed)Math.toDegrees(Math.atan2(plot.ty-plot.y,plot.tx-plot.x)).toFloat() else -35f
                c.rotate(yaw)
                c.box(-6,-5,21,10,3f,color)
                c.box(11,-7,5,14,2f,light)
            }else{
                c.rotate(if(plot.flash>0)45f else 0f)
                c.line(-11f,0f,11f,0f,6f,color)
                c.line(0f,-11f,0f,11f,6f,color)
            }
            c.restore()
            c.dot(0f,0f,6f,ink)
            c.dot(0f,0f,4f,color)
            if(plot.cooldown>0){
                c.box(-12,16,24,5,2f,ink)
                c.box(-11,17,22-22*plot.cooldown/Garden.COOL[plot.type],3,1f,color)
            }
            if(plot.boosted){
                c.dot(12f,-12f,8f,ink)
                c.line(8f,-11f,12f,-15f,2.5f,brass)
                c.line(12f,-15f,16f,-11f,2.5f,brass)
            }
        }
        c.restore()
    }
    fun fight(c:Canvas,g:Garden){
        for(b in g.bugs)if(b.live()){
            val x=b.x.toFloat()
            val y=b.y.toFloat()
            c.dot(x,y+2,11f,0x42193832)
            bug(c,x,y,b.kind,(b.d.toInt()/6)%2,angle(g.path(),b.segment))
            if(b.hit>0)c.dot(x,y,9f,0x90ffffff.toInt())
            if(b.hp<g.health(b.kind)){
                c.line(x-9,y-17,x+9,y-17,5f,ink)
                c.line(x-9,y-17,x-9+18f*b.hp/g.health(b.kind),y-17,3f,brass)
            }
        }
        for(t in g.plots)if(t.flash>0){
            val x=t.tx.toFloat()
            val y=t.ty.toFloat()
            c.line(t.x.toFloat(),t.y.toFloat(),x,y,4f,0xb422bcff.toInt())
            c.line(t.x.toFloat(),t.y.toFloat(),x,y,1.6f,0xeef2ffff.toInt())
            c.dot(x,y,t.flash.toFloat(),0xaa79ecff.toInt())
        }
        if(g.slow>0 && g.state==Garden.RUN)for(i in 0..52){
            val y=85f+(i*83+g.elapsed*8)%335
            val x=(i*59)%360f
            c.line(x,y,x-3,y+9,2f,0xbbedffff.toInt())
        }
    }
}
