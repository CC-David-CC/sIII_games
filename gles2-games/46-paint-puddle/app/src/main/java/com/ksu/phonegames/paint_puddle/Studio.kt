package com.ksu.phonegames.paint_puddle

import android.graphics.*
import kotlin.math.*

internal const val ink=0xff26234c.toInt()
internal const val plum=0xff453b79.toInt()
internal const val cream=0xfffff6e3.toInt()
internal const val paper=0xfffffcf5.toInt()
internal const val sea=0xff63e8cf.toInt()
internal const val sun=0xffffd45c.toInt()
internal const val pink=0xffff779d.toInt()
internal const val berry=0xffbf4163.toInt()

/** Layered paper cut-outs. A mark is drawn once to a transparent layer,
 * leaving the page texture intact after erasing. */
internal class Studio {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val path=Path()
    private val wash=LinearGradient(0f,0f,0f,640f,0xff453169.toInt(),0xff252952.toInt(),Shader.TileMode.CLAMP)
    private val erase=PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private fun Canvas.d(x:Float,y:Float,r:Float,c:Int){p.color=c;drawCircle(x,y,r,p)}
    fun line(c:Canvas,x:Float,y:Float,u:Float,v:Float,w:Float,color:Int){
        p.color=color;p.strokeWidth=w;c.drawLine(x,y,u,v,p)
    }
    private fun Canvas.fill(color:Int){path.close();p.color=color;drawPath(path,p)}
    private fun Canvas.curve(x:Float,y:Float,r:Float,color:Int){
        p.style=Paint.Style.STROKE;p.strokeWidth=r*.43f;p.color=color
        drawArc(x-r,y-r,x+r,y+r,18f,144f,false,p)
        p.style=Paint.Style.FILL
    }
    fun background(c:Canvas,t:Float){
        p.shader=wash;c.drawRect(0f,0f,360f,640f,p);p.shader=null
        for(i in 0..25){
            val x=(i*173%376-10).toFloat()
            val y=(i*67%680-35)+4f*sin(t+i)
            c.d(x,y,5f+i%6*2,0x0effffff)
            c.d(x-3,y-3,1.8f,0x44ffffff)
        }
    }
    fun stamp(c:Canvas,x:Float,y:Float,s:Float,color:Int,k:Int){
        c.save();c.translate(x,y);c.scale(s,s)
        // Printed on white sticker stock with a narrow dark edge.
        for(layer in 0..2){
            val col=when(layer){0->ink;1->Color.WHITE;else->color}
            val scale=1.18f-.09f*layer
            c.save();c.scale(scale,scale)
            when(k){
                1->{ // heart
                    path.rewind();path.moveTo(0f,15f)
                    path.cubicTo(-28f,-3f,-10f,-23f,0f,-9f)
                    path.cubicTo(10f,-23f,28f,-3f,0f,15f);c.fill(col)
                }
                2,7->{ // bloom, sun
                    for(i in 0 until 8){
                        c.rotate(45f)
                        if(k==2)c.d(0f,-10f,5.5f,col) else line(c,0f,-9f,0f,-15f,2.6f,col)
                    }
                    c.d(0f,0f,if(k==2)7.5f else 11f,if(k==2 && layer==2)sun else col)
                }
                3,12->{ // kitten and bear
                    for(i in -1..1 step 2){
                        if(k==3){
                            path.rewind();path.moveTo(i*14f,0f);path.lineTo(i*12f,-15f)
                            path.lineTo(i*1f,-6f);c.fill(col)
                        }else c.d(i*10f,-9f,6f,col)
                    }
                    c.d(0f,1f,13f,col)
                }
                4,8->{ // butterfly and fish
                    if(k==4){
                        for(i in -1..1 step 2){c.d(i*8f,-6f,8f,col);c.d(i*7f,7f,6f,col)}
                        line(c,0f,-9f,0f,9f,4f,if(layer==2)ink else col)
                    }else{
                        path.rewind();path.moveTo(-16f,-10f);path.lineTo(-3f,0f);path.lineTo(-16f,10f)
                        c.fill(col);c.d(4f,0f,11f,col)
                    }
                }
                5,11->{ // sailing boat and crescent
                    if(k==5){
                        path.rewind();path.moveTo(-15f,4f);path.lineTo(15f,4f)
                        path.lineTo(9f,12f);path.lineTo(-9f,12f);c.fill(col)
                        path.rewind();path.moveTo(-6f,-15f);path.lineTo(11f,1f);path.lineTo(-6f,1f);c.fill(col)
                    }else{
                        path.rewind();path.moveTo(1f,-14f)
                        path.cubicTo(-22f,-6f,-9f,23f,14f,8f)
                        path.quadTo(-4f,10f,1f,-14f);c.fill(col)
                    }
                }
                6,9->{
                    c.d(0f,4f,11f,col)
                    for(i in -1..1 step 2){
                        if(k==6)c.d(i*7f,-6f,6f,col)
                        else line(c,i*5f,-1f,i*8f,-12f,7f,col)
                    }
                }
                else->{
                    val n=if(k==10)4 else 5
                    path.rewind()
                    for(i in 0 until 2*n){
                        val a=i*PI/n
                        val r=if(i%2==0)16 else if(n==5)8 else 5
                        val u=(r*sin(a)).toFloat()
                        val v=(-r*cos(a)).toFloat()
                        if(i==0)path.moveTo(u,v)else path.lineTo(u,v)
                    }
                    c.fill(col)
                }
            }
            c.restore()
        }
        if(k==8){c.d(8f,-3f,3f,Color.WHITE);c.d(8f,-3f,1.6f,ink)}
        if(k==3 || k==6 || k==9 || k==12){
            for(i in -1..1 step 2){
                c.d(i*5f,0f,2.6f,Color.WHITE);c.d(i*5f,0f,1.7f,ink)
            }
            c.curve(0f,3f,3.3f,ink)
        }
        c.restore()
    }
    fun drop(c:Canvas,x:Float,y:Float,s:Float,col:Int){
        c.save();c.translate(x,y);c.scale(s,s)
        path.rewind();path.moveTo(0f,-20f)
        path.cubicTo(1f,-15f,14f,-6f,14f,4f)
        path.cubicTo(14f,22f,-14f,22f,-14f,4f)
        path.cubicTo(-14f,-6f,-1f,-15f,0f,-20f)
        c.fill(col);c.d(-5f,1f,3.5f,0x88ffffff.toInt());c.restore()
    }
    fun poppy(c:Canvas,x:Float,y:Float,s:Float,t:Float,col:Int,happy:Boolean){
        c.save();c.translate(x,y+sin(2*t)*3*s);c.scale(s,s)
        for(i in -2..2){
            val dx=i*23f
            val f=5f*sin(3*t+i)
            line(c,i*15f,17f,dx,31f+f,24f,berry)
            line(c,i*15f,17f,dx,29f+f,21f,pink)
            c.d(dx+3,31+f,3.5f,cream)
        }
        c.d(0f,-3f,47f,berry)
        c.d(0f,-7f,45f,pink)
        c.d(-18f,-22f,13f,0x3fffffff)
        c.d(-21f,-26f,5f,cream)
        c.d(15f,-39f,17f,col);c.d(28f,-25f,9f,col)
        line(c,5f,-34f,5f,-22f,8f,col)
        for(i in -1..1 step 2){
            c.d(i*29f,7f,7f,0xffff476d.toInt())
            if(happy || t%4f<.12f){
                c.save();c.scale(1f,-1f);c.curve(i*18f,3f,7f,ink);c.restore()
            }else{
                c.d(i*17f,-7f,10f,cream);c.d(i*17f+sin(t)*2,-6f,7.5f,ink)
                c.d(i*17f-2f,-9f,2.7f,Color.WHITE)
            }
        }
        c.curve(0f,4f,if(happy)12f else 8f,ink)
        c.restore()
    }
    fun mark(c:Canvas,s:Puddle.Sheet,i:Int){
        val a=s.ink[i]
        val b=if(Puddle.Sheet.start(a))a else s.ink[i-1]
        val x=Puddle.Sheet.x(a).toFloat()
        val y=Puddle.Sheet.y(a).toFloat()
        val col=Puddle.PAINT[Puddle.Sheet.pigment(a)]
        val tool=Puddle.Sheet.tool(a)
        if(tool==Puddle.STAMP){
            stamp(c,x,y,1.25f,col,Puddle.Sheet.sticker(a))
            return
        }
        val r=when(tool){Puddle.THIN->3.4f;Puddle.WIDE->12f;else->18f}
        if(tool==Puddle.RUBBER)p.xfermode=erase
        if(a!=b)line(c,x,y,Puddle.Sheet.x(b).toFloat(),Puddle.Sheet.y(b).toFloat(),2*r,col)
        c.d(x,y,r,col)
        p.xfermode=null
    }
}
