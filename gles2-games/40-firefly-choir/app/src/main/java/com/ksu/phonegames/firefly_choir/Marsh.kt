package com.ksu.phonegames.firefly_choir

import android.graphics.*
import kotlin.math.*

internal class Marsh{
    val colors=intArrayOf(0xffffd769.toInt(),0xff7af2d1.toInt(),0xffff94a5.toInt(),0xffbcabff.toInt())
    val dark=0xff15213e.toInt()
    val cream=0xfffff6d6.toInt()
    val marks=arrayOf("●","▲","★","◆")
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sky=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
    private val bugs=Array(8){Bitmap.createBitmap(336,312,Bitmap.Config.ARGB_8888)}
    private val rect=RectF()
    private val field=Rect(0,0,360,640)
    init{
        val c=Canvas(sky)
        c.scale(2f,2f)
        p.shader=LinearGradient(0f,0f,0f,470f,intArrayOf(0xff122344.toInt(),0xff554880.toInt(),0xffc16da1.toInt()),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,640f,p)
        p.shader=null
        val rng=java.util.Random(31)
        for(i in 0..95)c.dot(rng.nextInt(360),rng.nextInt(380),1+rng.nextInt(2),0x80ffe8b4.toInt())
        c.dot(180,183,28,0x22ffdb86)
        c.dot(180,183,19,cream)
        c.dot(174,177,18,0xff51447d.toInt())
        for(i in 0..22)c.dot(i*18,458+rng.nextInt(38),52,0xff34285d.toInt())
        p.color=0xff1b3657.toInt()
        c.drawRect(0f,464f,360f,640f,p)
        for(i in 0..50)c.oval(rng.nextInt(360),467+rng.nextInt(170),rng.nextInt(19)+4,1,0x475ccddb)
        for(side in 0..1){
            c.save()
            if(side==1){c.translate(360f,0f);c.scale(-1f,1f)}
            for(i in 0..13){
                val x=rng.nextInt(25)
                val y=352+rng.nextInt(116)
                c.stroke(x,522,x+11,450,x,y,4,0xff132844.toInt())
                c.oval(x,y,5,17,0xff533559.toInt())
            }
            c.restore()
        }
        for(i in bugs.indices)bug(Canvas(bugs[i]),i%4,i>=4)
    }
    private fun Canvas.stroke(x:Int,y:Int,m:Int,n:Int,u:Int,v:Int,w:Int,col:Int){
        p.color=col;p.style=Paint.Style.STROKE;p.strokeWidth=w.toFloat();p.strokeCap=Paint.Cap.ROUND
        drawPath(Path().apply{moveTo(x.toFloat(),y.toFloat());quadTo(m.toFloat(),n.toFloat(),u.toFloat(),v.toFloat())},p)
        p.style=Paint.Style.FILL
    }
    private fun Canvas.oval(x:Int,y:Int,w:Int,h:Int,col:Int){
        p.color=col
        drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),p)
    }
    private fun Canvas.dot(x:Int,y:Int,r:Int,col:Int)=oval(x,y,r,r,col)
    private fun bug(c:Canvas,i:Int,lit:Boolean)=with(c){
        scale(2f,2f)
        translate(84f,78f)
        val color=colors[i]
        if(lit){
            p.shader=RadialGradient(0f,5f,78f,color,color and 0xffffff,Shader.TileMode.CLAMP)
            drawCircle(0f,5f,78f,p)
            p.shader=null
        }
        for(s in intArrayOf(-1,1)){
            save()
            scale(s.toFloat(),1f)
            rotate(if(lit)-27f else 9f,14f,10f)
            oval(45,6,30,17,0xd8bfe7f9.toInt())
            oval(42,28,23,11,0xce9bc5f4.toInt())
            stroke(29,10,46,0,62,3,3,cream)
            restore()
            stroke(s*12,-31,s*16,-58,s*(22+i*3),-55,4,dark)
            dot(s*(22+i*3),-55,6,color)
        }
        oval(0,22,35,43,dark)
        oval(0,25,31,35,color)
        oval(0,20,28,32,0x38ffffff)
        p.textSize=26f;p.color=dark;p.textAlign=Paint.Align.CENTER
        drawText(marks[i],0f,46f,p)
        oval(0,-13,39,33,dark)
        oval(0,-16,36,28,0xff30315c.toInt())
        for(s in intArrayOf(-1,1)){
            val x=14*s
            if(lit)stroke(x-6,-16,x,-26,x+6,-16,4,cream)
            else{
                oval(x,-17,6,9,cream)
                dot(x+2,-16,4,dark)
            }
            oval(24*s,-5,6,3,0xffeb829b.toInt())
        }
        if(lit){oval(0,-3,8,9,dark);oval(0,1,5,4,0xfffa7895.toInt())}
        else stroke(-5,-6,0,1,5,-6,2,cream)
        if(i==1)oval(0,-45,9,4,color)
        if(i==2){dot(24,-38,9,color);dot(34,-34,8,color);dot(29,-35,4,cream)}
        if(i==3){oval(0,-41,23,5,color);oval(0,-48,17,9,color)}
    }
    fun background(c:Canvas,t:Double){
        c.drawBitmap(sky,null,field,p)
        for(i in 0..12){
            val x=(17+i*67+t*6)%360
            val y=176+(i*39%267)+11*sin(.74*t+i*2)
            val pulse=(.5+.5*sin(2.7*t+i*7)).toFloat()
            p.color=0x36ffdb86
            c.drawCircle(x.toFloat(),y.toFloat(),2f+5f*pulse,p)
            p.color=cream
            c.drawCircle(x.toFloat(),y.toFloat(),.5f+1.8f*pulse,p)
        }
    }
    fun draw(c:Canvas,i:Int,x:Int,y:Int,t:Double,on:Boolean){
        val h=y+(4*sin(t*2+i*2)).toInt()-if(on)7 else 0
        rect.set(x-84f,h-78f,x+84f,h+78f)
        c.drawBitmap(bugs[i+if(on)4 else 0],null,rect,p)
    }
}
