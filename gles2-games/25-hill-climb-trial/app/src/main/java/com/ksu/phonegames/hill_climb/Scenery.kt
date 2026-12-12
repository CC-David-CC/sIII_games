package com.ksu.phonegames.hill_climb

import android.graphics.*
import kotlin.math.*

internal class Scenery {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val path=Path()
    private val ink=0xff182335.toInt()
    private val cream=0xfffff1d2.toInt()
    private val amber=0xffffc442.toInt()
    private val mint=0xff71f2cc.toInt()
    private val fire=0xfff24527.toInt()
    private val shadow=0x420b1724
    private val skies=intArrayOf(0xff5fb5ce.toInt(),0xffe5905b.toInt(),0xff6099c2.toInt(),
        0xff829ccc.toInt(),0xff7996a9.toInt(),0xffa45d86.toInt())
    private val ridges=intArrayOf(0xff419790.toInt(),0xffad5a47.toInt(),0xff487696.toInt(),
        0xff5b647c.toInt(),0xff577481.toInt(),0xff6a4264.toInt())
    private val grass=intArrayOf(0xffbade4a.toInt(),amber,0xff91d832.toInt(),0xffefaa55.toInt(),cream,0xffff9359.toInt())
    private val backdrop=Array(6){LinearGradient(0f,75f,0f,320f,skies[it],cream,Shader.TileMode.CLAMP)}
    private val scale=17f
    // Size each strip below the S III texture limit. Repaint only on course changes.
    private val strips=Array(4){Bitmap.createBitmap(1024,464,Bitmap.Config.ARGB_8888)}
    private val panorama=Bitmap.createBitmap(790,540,Bitmap.Config.ARGB_8888)
    private val graph=Bitmap.createBitmap(720,110,Bitmap.Config.ARGB_8888)
    private val dest=RectF()
    private var scene=-1
    private var chart=-1
    private fun Canvas.circle(x:Float,y:Float,r:Float,c:Int){p.color=c;drawCircle(x,y,r,p)}
    private fun Canvas.box(x:Float,y:Float,w:Float,h:Float,r:Float,c:Int){
        p.color=c
        drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,c:Int){
        p.color=c;p.strokeWidth=w
        drawLine(x,y,u,v,p)
    }
    private fun Canvas.tri(x:Float,y:Float,u:Float,v:Float,a:Float,b:Float,c:Int){
        path.rewind()
        path.moveTo(x,y);path.lineTo(u,v);path.lineTo(a,b);path.close()
        p.color=c;drawPath(path,p)
    }
    fun buggy(c:Canvas,x:Float,y:Float,angle:Float,spin:Float,magnify:Float,brake:Boolean){
        c.save()
        c.translate(x,y)
        c.rotate(-angle)
        c.scale(magnify,magnify)
        c.line(-15f,1f,13f,1f,4f,ink)
        c.line(-16f,-5f,-8f,-17f,3.6f,ink)
        c.line(-8f,-17f,7f,-17f,3.6f,ink)
        c.line(7f,-17f,15f,-5f,3.6f,ink)
        c.line(-8f,-16f,7f,-16f,1f,cream)
        c.line(-6f,-14f,9f,-7f,2f,0x77f1ffff)
        c.circle(-2f,-10f,5f,ink)
        c.circle(-2f,-10f,4f,amber)
        c.box(-2f,-12f,5f,3f,1f,ink)
        c.box(-23f,-7f,46f,10f,3.2f,ink)
        c.box(-21f,-8f,42f,9f,2f,fire)
        c.box(-21f,-8f,41f,2f,1f,amber)
        c.box(-6f,-6f,12f,6f,1f,cream)
        c.line(-1f,-5f,2f,-5f,1.4f,ink)
        c.line(2f,-5f,0f,-1f,1.4f,ink)
        c.box(-23f,-7f,4f,3f,1f,if(brake)cream else fire)
        c.box(18f,-8f,5f,3f,1f,cream)
        for(side in -1..1 step 2){
            c.save()
            c.translate(side*Trial.HALF.toFloat()*scale,0f)
            c.rotate(spin)
            c.circle(0f,0f,Trial.R.toFloat()*scale,ink)
            c.circle(0f,0f,5.9f,0xff495367.toInt())
            c.circle(0f,0f,4.3f,cream)
            for(i in 0..3){
                c.rotate(90f)
                c.line(0f,1f,0f,3f,1.5f,ink)
            }
            c.circle(0f,0f,1.8f,amber)
            c.restore()
        }
        c.restore()
    }
    private fun Canvas.sky(t:Trial){
        val level=t.level
        p.color=cream
        p.shader=backdrop[level]
        drawRect(0f,0f,790f,540f,p)
        p.shader=null
        circle(275f,155f,51f,0x38fffad9)
        circle(275f,155f,35f,cream)
        for(i in 0..5){
            val x=i*172f+13
            val y=148f+(i%2)*26
            box(x,y,65f,8f,4f,0x9cfff9dd.toInt())
            box(x+17,y-6,31f,12f,6f,0xaafff9dd.toInt())
        }
        for(layer in 0..1){
            val d=0f
            for(i in -1..7){
                val x=i*150-d+layer*47
                val y=180f+layer*59+((i+5)*19)%49
                val color=if(layer==0)0x75657184 else ridges[level]
                tri(x-170,y+208,x,y,x+174,y+208,color)
                tri(x,y,x+174,y+208,x+40,y+208,0x30173750)
                if(layer==0)tri(x-25,y+30,x,y,x+25,y+30,0x81fff9dc.toInt())
            }
        }
        for(i in 0..17){
            val x=i*50f
            val y=308f+sin(i*2f)*34
            tri(x-25,y+61,x,y,x+24,y+61,0xff22505a.toInt())
            tri(x-32,y+89,x,y+24,x+32,y+89,0xff22505a.toInt())
            box(x-31,y+77,61f,160f,0f,0xff22505a.toInt())
        }
    }
    private fun groundStrip(c:Canvas,t:Trial,part:Int){
        val horizon=276f
        val left=100f-part*1024f
        val first=(-left/8.5f).toInt()-3
        val last=first+130
        for(layer in 0..3){
            val offset=when(layer){0->0;1->5;2->13;else->39}
            path.rewind()
            path.moveTo(-15f,520f)
            for(i in first..last){
                val x=left+i*.5f*scale
                val y=horizon-t.ground(i*.5).toFloat()*scale+offset
                path.lineTo(x,if(layer==3)y+sin(i*.27f)*8 else y)
            }
            path.lineTo(1050f,520f);path.close()
            p.color=when(layer){0->grass[t.level];1->0xff995635.toInt();2->0xff754837.toInt();else->0xff50333a.toInt()}
            c.drawPath(path,p)
        }
        for(i in first..last){
            val x=left+i*.5f*scale
            val y=horizon-t.ground(i*.5).toFloat()*scale
            if(i%2==0)c.line(x,y+18,x+4,y+20,3f,shadow)
            if(i%3==0)c.circle(x,y+61+12*sin(i.toFloat()),3f,shadow)
            if(i%11==0)c.line(x,y+89,x+11,y+82,4f,shadow)
        }
    }
    fun draw(c:Canvas,t:Trial,brake:Boolean){
        if(scene!=t.level){
            scene=t.level
            Canvas(panorama).sky(t)
            for(i in strips.indices){
                strips[i].eraseColor(Color.TRANSPARENT)
                groundStrip(Canvas(strips[i]),t,i)
            }
        }
        c.save()
        c.clipRect(0,69,360,506)
        val cam=(t.ground(t.x)*.52+t.ground(t.x+8)*.25+t.y*.23).toFloat()
        val horizon=332f+cam*scale
        val left=91f-t.x.toFloat()*scale
        p.alpha=255
        c.drawBitmap(panorama,-2*t.x.toFloat(),cam*2,p)
        val start=left-100f
        val top=horizon-276f
        c.box(0f,top+463,360f,192f,0f,0xff50333a.toInt())
        p.alpha=255
        for(i in strips.indices){
            val origin=start+1024*i
            if(origin<360 && origin+1024>=0)c.drawBitmap(strips[i],origin,top,p)
        }
        val marks=Trial.MARKS[t.level]
        for(i in marks.indices){
            val x=left+marks[i]*scale
            if(x !in -16f..380f)continue
            val y=horizon-t.ground(marks[i].toDouble()).toFloat()*scale
            c.line(x,y-2,x,y-41,3f,ink)
            c.box(x-10,y-54,20f,19f,4f,ink)
            val color=if(i%2==0)amber else mint
            if(i%2==0){
                c.line(x-3,y-48,x-3,y-41,3f,color)
                c.line(x+3,y-48,x+3,y-41,3f,color)
            }else c.tri(x-4,y-50,x+5,y-45,x-4,y-40,color)
        }
        val flag=left+t.finish*scale
        if(flag<380){
            val y=horizon-t.ground(t.finish.toDouble()).toFloat()*scale
            c.line(flag,y,flag,y-82,4f,ink)
            for(i in 0..4)for(j in 0..2)c.box(flag+i*7,y-82+j*7,7f,7f,0f,if((i+j)%2==0)ink else cream)
        }
        // Project each wheel to the same mesh that resolves contact.
        for(side in -1..1 step 2){
            val pos=t.wheelX(side)
            val x=left+pos.toFloat()*scale
            val road=horizon-t.ground(pos).toFloat()*scale
            val half=if(t.contact==0)5f else 8f
            c.line(x-half,road+2,x+half,road+2,4f,shadow)
        }
        val axle=horizon-t.y.toFloat()*scale
        if(t.vx>3 && t.contact!=0)for(i in 0..4){
            val f=((t.ticks+i*7)%35)/35f
            c.circle(67-46*f,axle+2-17*f,1+4*f,0x88ffdf92.toInt())
        }
        buggy(c,91f,axle,Math.toDegrees(t.angle).toFloat(),Math.toDegrees(t.x/Trial.R).toFloat(),1f,brake)
        c.restore()
    }
    // Horizon and live axle angle. Filled tires show actual ground contact.
    fun attitude(c:Canvas,t:Trial,correction:Boolean){
        c.save()
        c.translate(298f,191f)
        c.circle(0f,0f,31f,ink)
        c.line(-25f,0f,25f,0f,2f,0x89fff1d2.toInt())
        c.rotate(-Math.toDegrees(t.angle).toFloat())
        val color=if(correction)amber else mint
        c.line(-17f,0f,17f,0f,3f,color)
        c.tri(0f,-7f,11f,0f,0f,7f,color)
        for(i in 0..1){
            val x=if(i==0)-18f else 18f
            c.circle(x,0f,5f,cream)
            c.circle(x,0f,3.5f,if(t.contact and (1 shl i)!=0)mint else ink)
        }
        c.restore()
    }
    fun profile(c:Canvas,t:Trial,cy:Float,marker:Boolean){
        if(chart!=t.level){
            chart=t.level
            graph.eraseColor(Color.TRANSPARENT)
            val layer=Canvas(graph)
            layer.scale(2f,2f)
            drawGraph(layer,t,43f)
        }
        p.alpha=255
        dest.set(0f,cy-43f,360f,cy+12f)
        c.drawBitmap(graph,null,dest,p)
        if(marker)c.circle(19+t.x.toFloat()*321f/t.finish,cy-t.ground(t.x).toFloat()*2.4f,5.3f,mint)
    }
    private fun drawGraph(c:Canvas,t:Trial,cy:Float){
        val sx=321f/t.finish
        val sy=2.4f
        var old=cy
        for(i in 1..t.finish){
            val y=cy-t.ground(i.toDouble()).toFloat()*sy
            c.line(19+(i-1)*sx,old,19+i*sx,y,3f,cream)
            old=y
        }
        val zones=Trial.MARKS[t.level]
        for(i in zones.indices step 2)c.line(19+zones[i]*sx,cy+7,19+zones[i+1]*sx,cy+7,3f,amber)
    }
}
