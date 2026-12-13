package com.ksu.phonegames.sudoku

import android.graphics.*
import kotlin.math.*

internal const val INK = 0xff133b43.toInt()
internal const val SEA = 0xff066c66.toInt()
internal const val RED = 0xffb03932.toInt()
internal const val GOLD = 0xffffc459.toInt()
internal const val IVORY = 0xfffffaf0.toInt()
internal const val MUTED = 0xff466669.toInt()
internal const val MINT = 0xffd6ede3.toInt()
internal const val MILK = 0xfff3efdf.toInt()
internal const val LINES = 0xffabc2b9.toInt()

internal class Paper {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    lateinit var c: Canvas
    val bold=Typeface.create("sans-serif",Typeface.BOLD)
    val plain=Typeface.create("sans-serif",Typeface.NORMAL)
    val display=Typeface.create("serif",Typeface.BOLD)
    private val sunset=LinearGradient(0f,0f,0f,340f,intArrayOf(0xff09333f.toInt(),0xff237978.toInt(),0xffefa461.toInt()),null,Shader.TileMode.CLAMP)
    private val paper=LinearGradient(0f,300f,0f,1280f,IVORY,0xffe9e3ce.toInt(),Shader.TileMode.CLAMP)
    private fun ink(col:Int){ p.shader=null;p.style=Paint.Style.FILL;p.color=col }
    fun rect(x:Int,y:Int,w:Int,h:Int,color:Int,r:Int=0){
        ink(color)
        c.drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r.toFloat(),r.toFloat(),p)
    }
    fun line(x:Int,y:Int,a:Int,b:Int,width:Float,col:Int){
        ink(col);p.strokeWidth=width;p.strokeCap=Paint.Cap.ROUND
        c.drawLine(x.toFloat(),y.toFloat(),a.toFloat(),b.toFloat(),p)
    }
    fun dot(x:Int,y:Int,r:Int,col:Int){
        ink(col);c.drawCircle(x.toFloat(),y.toFloat(),r.toFloat(),p)
    }
    fun poly(color:Int,vararg a:Int){
        ink(color);path.rewind();path.moveTo(a[0].toFloat(),a[1].toFloat())
        for(i in 2 until a.size step 2)path.lineTo(a[i].toFloat(),a[i+1].toFloat())
        path.close();c.drawPath(path,p)
    }
    fun text(s:String,x:Int,y:Int,sz:Int,col:Int=INK,limit:Int=680,font:Typeface=bold,left:Boolean=false) {
        if(s.isEmpty())return
        ink(col);p.typeface=font;p.textSize=sz.toFloat()
        p.textAlign=if(left)Paint.Align.LEFT else Paint.Align.CENTER
        val w=p.measureText(s)
        if(w>limit)p.textSize*=limit/w
        c.drawText(s,x.toFloat(),y-(p.ascent()+p.descent())/2,p)
    }
    fun sheet(){
        ink(IVORY);p.shader=paper;c.drawRect(0f,0f,720f,1280f,p);p.shader=null
    }
    private fun pine(x:Int,y:Int,h:Int,color:Int){
        rect(x-2,y-h,4,h,color)
        for(k in 0..4){
            val a=y-h+h*k/7
            val w=(k+2)*h/28
            poly(color,x,a,x-w,a+h/3,x,a+h/4,x+w,a+h/3)
        }
    }
    fun landscape(){
        ink(INK);p.shader=sunset;c.drawRect(0f,0f,720f,354f,p);p.shader=null
        dot(554,163,93,0x22ffdc8a);dot(554,163,76,0xffffbd58.toInt())
        for(i in 0..7) {
            val x=(i*157+426)%812
            val y=98+(i*39)%132
            line(x,y,x+52+i*6,y,(i%3+1)*1.6f,0x50fff0ba)
        }
        poly(0xff68a396.toInt(),0,279,110,218,156,240,223,203,280,210,395,138,456,180,495,206,612,174,720,203,720,350,0,350)
        poly(IVORY,330,179,395,138,454,179,421,167,424,176,389,157,371,174,372,166)
        poly(0xff2a6b67.toInt(),0,209,130,256,173,243,288,276,410,212,510,240,687,163,720,189,720,350,0,350)
        rect(0,270,720,84,0xff87b4a0.toInt())
        for(i in 0..32){
            val x=120+i*197%535;val y=273+i*47%75
            line(x,y,x+9+i%7*7,y,2.2f,if(i%3==0)0xafffce7b.toInt() else 0x4077e0bf)
        }
        poly(INK,0,209,124,266,160,276,245,290,144,297,233,336,0,341)
        poly(INK,399,295,495,273,576,265,645,220,720,213,720,347,596,313)
        for(i in 0..10){
            pine(5+i*12,231+i*5,42+i*23%54,INK)
            pine(597+i*13,263-i*4,40+i*47%87,INK)
        }
        // A three-storey lookout and the lanterns reflected in the lake.
        line(531,136,531,268,4f,INK)
        dot(531,141,4,INK)
        for(i in 0..2) {
            val y=161+i*33;val w=28+i*8
            rect(531-w/2,y+16,w,39,INK)
            for(x in 0..2)rect(520+x*9,y+23,5,10,GOLD)
            poly(INK,531,y,531-w+5,y+15,531-w-9,y+14,531-w+2,y+22,531+w-2,y+22,531+w+9,y+14,531+w-5,y+15)
        }
        for(i in 0..2){val x=602+i*28;val y=98-i*11;line(x,y,x+8,y+5,3f,INK);line(x+8,y+5,x+18,y-3,3f,INK)}
        poly(SEA,0,307,88,315,220,331,384,319,530,327,720,284,720,354,0,354)
        poly(IVORY,0,335,145,318,313,332,510,344,720,309,720,355,0,355)
    }
    fun gridIcon(x:Int,y:Int,n:Int,base:Int){
        val a=if(n==6)3 else if(n==10)5 else 4
        val b=if(n==16)4 else 2
        val h=if(n==16)21 else 34
        val w=if(n==10)19 else if(n==6)29 else 21
        val l=x-a*w/2;val t=y-b*h/2
        rect(l-4,t-4,a*w+8,b*h+8,INK,7)
        for(r in 0 until b)for(k in 0 until a) {
            val i=r*a+k;val cx=l+w*k;val cy=t+h*r
            rect(cx+1,cy+1,w-2,h-2,if(i==n-1)GOLD else if(i%3==0)base else IVORY,2)
            if(i==0||i==n-1)text(Puzzle.SYMBOLS[i].toString(),cx+w/2,cy+h/2,if(n==16)17 else 20,if(i==0)IVORY else INK)
        }
    }
}
