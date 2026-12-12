package com.ksu.phonegames.pocket_pet

import android.graphics.*

/** Two frames per expression. All paths rasterized once at phone resolution. */
internal class Willow {
    private val atlas=Bitmap.createBitmap(800,2400,Bitmap.Config.ARGB_8888)
    private val src=Rect()
    private val dst=RectF()
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    init {
        val c=Canvas(atlas)
        for(i in 0..11){
            c.save()
            c.translate(i%2*400f,i/2*400f)
            c.scale(2f,2f)
            pose(c,i/2,i%2)
            c.restore()
        }
    }
    fun show(c:Canvas,x:Float,y:Float,pose:Int,frame:Int){
        src.set(frame*400,pose*400,frame*400+400,pose*400+400)
        dst.set(x-100,y-200,x+100,y)
        c.drawBitmap(atlas,src,dst,p)
    }
    private fun pose(c:Canvas,m:Int,f:Int){
        val fur=0xffed863e.toInt()
        val rust=0xffb5482b.toInt()
        val ink=0xff42263a.toInt()
        val milk=0xffffebc7.toInt()
        val pink=0xfffc9181.toInt()
        fun oval(x:Int,y:Int,w:Int,h:Int,color:Int){
            p.color=color
            c.drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),p)
        }
        fun curve(x:Int,y:Int,a:Int,b:Int,u:Int,v:Int,w:Int,color:Int){
            p.color=color
            p.strokeWidth=w.toFloat()
            p.strokeCap=Paint.Cap.ROUND
            p.style=Paint.Style.STROKE
            c.drawPath(Path().apply{moveTo(x.toFloat(),y.toFloat());quadTo(a.toFloat(),b.toFloat(),u.toFloat(),v.toFloat())},p)
            p.style=Paint.Style.FILL
        }
        val nap=m==4
        val leap=m==1 && f==1
        val happy=m==2 || nap || m==5
        curve(112,164,194,186,178,115+f*18,22,fur)
        curve(179,116+f*18,182,104+f*18,173,101+f*18,22,milk)
        oval(100,if(nap)162 else 144,if(nap)68 else 48,if(nap)26 else 43,fur)
        oval(100,149,30,32,milk)
        for(s in intArrayOf(-1,1)){
            val y=if(leap)106 else 175
            oval(100+s*(if(leap)62 else 29),y,21,13,milk)
        }
        c.translate(0f,if(nap)48f+f*3 else if(leap)-9f else f*4f)
        for(s in intArrayOf(-1,1)){
            c.save()
            c.translate(100f,0f)
            c.scale(s.toFloat(),1f)
            for(k in 0..1){
                p.color=if(k==0)fur else pink
                c.drawPath(Path().apply{
                    moveTo(17f+12*k,57f)
                    quadTo(66f-8*k,-22f+36*k,60f-7*k,82f)
                    close()
                },p)
            }
            c.restore()
        }
        oval(100,89,69,53,fur)
        oval(100,115,55,26,milk)
        for(i in -1..1)curve(100+i*16,41+3*i*i,100+i*14,47,100+i*13,58-i*i*5,7,rust)
        for(s in intArrayOf(-1,1)){
            val x=100+s*29
            if(happy)curve(x-10,88,x,if(nap)99 else 72,x+10,88,5,ink)
            else{
                oval(x,86,10,if(m==3)6 else 14,ink)
                oval(x-3,82,3,3,milk)
            }
            oval(x+s*12,103,10,5,pink)
            curve(100,109,100+s*7,121,100+s*13,111,3,ink)
            for(k in 0..1)curve(100+s*52,107+k*7,100+s*65,104+k*10,100+s*78,100+k*17,2,ink)
        }
        if(m==0 || m==5)oval(100,120,6,if(f==1)8 else 4,ink)
        oval(100,106,6,4,ink)
    }
}
