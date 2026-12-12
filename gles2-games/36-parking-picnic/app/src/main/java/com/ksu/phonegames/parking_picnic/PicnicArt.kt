package com.ksu.phonegames.parking_picnic

import android.graphics.*
import kotlin.math.*

/** Vehicles face right in the local coordinate system. A quarter turn places
 * the same body in a vertical parking space. */
internal class PicnicArt {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink=0xff243e50.toInt()
    private val cream=0xfffff3cf.toInt()
    private val glass=0xff406477.toInt()
    private val red=0xffea483d.toInt()
    private val gold=0xffffd353.toInt()
    private val green=0xff518c47.toInt()
    private val pale=0xffa9d574.toInt()
    private val colors=intArrayOf(red,0xff40b49a.toInt(),gold,0xff70bde2.toInt(),0xffed985c.toInt(),
        0xffbc91dd.toInt(),0xff74b758.toInt(),0xffff9eb3.toInt(),0xff48b6d4.toInt(),
        0xffeba047.toInt(),0xff82cfa4.toInt(),0xffefa5cb.toInt(),0xff929cd6.toInt())
    private val path=Path()
    private fun Canvas.rect(x:Int,y:Int,w:Int,h:Int,r:Int,c:Int){
        p.color=c
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r.toFloat(),r.toFloat(),p)
    }
    private fun Canvas.oval(x:Int,y:Int,w:Int,h:Int,c:Int){
        p.color=c
        drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),p)
    }
    private fun Canvas.star(x:Int,y:Int,r:Int,c:Int){
        p.color=c
        path.reset()
        for(i in 0 until 10){
            val a=i*PI/5-PI/2
            val d=if(i%2==0)r.toFloat() else r*.52f
            val px=x+d*cos(a).toFloat();val py=y+d*sin(a).toFloat()
            if(i==0)path.moveTo(px,py) else path.lineTo(px,py)
        }
        path.close()
        drawPath(path,p)
    }
    private fun Canvas.flower(x:Int,y:Int){
        oval(x,y,3,7,cream);oval(x,y,7,3,cream);oval(x,y,3,3,gold)
    }
    private fun Canvas.tomato(x:Int,y:Int){
        oval(x,y+1,12,11,red)
        oval(x-5,y-3,3,2,cream)
        star(x,y-8,7,green)
    }
    private fun Canvas.grass(){
        drawColor(0xffa8d5bf.toInt())
        oval(288,60,42,42,0xffffdd71.toInt())
        oval(181,93,56,11,cream)
        oval(194,80,25,20,cream)
        oval(158,84,19,15,cream)
        oval(286,172,204,70,green)
        oval(31,188,216,91,pale)
        rect(0,171,360,470,0,0xff86bb60.toInt())
        for(k in 0 until 42){
            val x=k*61%360
            val y=k*83%450+185
            oval(x,y,5,3,green);oval(x+6,y-5,2,4,pale)
            if(k%2==0)flower(x+8,y)
        }
    }
    private fun Canvas.checks(top:Int){
        rect(0,top,360,640-top,0,cream)
        for(x in 0..360 step 36)rect(x,top,18,640-top,0,0x43e44b3b)
        for(y in top..640 step 36)rect(0,y,360,18,0,0x43e44b3b)
    }
    private val background by lazy{
        val b=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
        Canvas(b).apply{
            scale(2f,2f);grass();checks(489)
            rect(6,131,324,324,13,ink)
            for(k in 0..35){
                val x=12+k%6*52
                val y=137+k/6*52
                rect(x,y,52,52,0,if((k+k/6)%2==0)0xffb5c1b3.toInt() else 0xffc0ccbf.toInt())
                rect(x+3,y+3,8,3,1,cream);rect(x+3,y+3,3,8,1,cream)
            }
        }
        b
    }
    private val menu by lazy{
        val b=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
        Canvas(b).apply{scale(2f,2f);grass();checks(222)}
        b
    }
    private val full=Rect(0,0,360,640)
    private val sprites=HashMap<Int,Bitmap>()
    private fun body(id:Int,len:Int):Bitmap{
        val b=Bitmap.createBitmap(len*104,104,Bitmap.Config.ARGB_8888)
        val w=len*52
        val color=colors[id%colors.size]
        with(Canvas(b)){
            scale(2f,2f)
            rect(5,10,w-9,40,13,0x55323935)
            for(y in intArrayOf(2,41)){
                rect(14,y,18,9,4,ink)
                rect(w-36,y,18,9,4,ink)
            }
            rect(3,5,w-6,42,12,ink)
            rect(5,7,w-10,37,10,color)
            rect(11,8,w-38,3,2,0x70ffffff)
            rect(w-37,9,17,34,7,glass)
            rect(w-31,12,5,16,3,0xff91d8df.toInt())
            rect(w-20,21,10,10,4,0x50ffffff)
            for(y in intArrayOf(11,34)){
                rect(w-11,y,5,7,3,cream)
                rect(5,y,4,7,2,if(id==0)gold else red)
            }
            if(id==0){
                rect(11,9,53,34,5,cream)
                for(y in 10..39 step 25)for(x in 12..59 step 10)rect(x,y,5,7,1,red)
                tomato(37,26)
            }else{
                rect(14,11,13,30,5,glass)
                if(len==3)for(x in 33..w-49 step 19){
                    rect(x,11,13,6,2,glass);rect(x,35,13,6,2,glass)
                }
                when(id%3){
                    0->star(w/2,26,11,cream)
                    1->flower(w/2,26)
                    else->{
                        rect(w/2-9,9,6,34,2,cream)
                        rect(w/2+2,9,6,34,2,cream)
                    }
                }
            }
        }
        return b
    }
    private val target=RectF()
    fun car(c:Canvas,id:Int,x:Float,y:Float,len:Int,vertical:Boolean,lift:Boolean)=with(c){
        val key=id*4+len
        val sprite=sprites.getOrPut(key){body(id,len)}
        save();translate(x+26,y+26)
        if(vertical)rotate(90f)
        target.set(-26f,-26f,len*52f-26,26f)
        if(lift){
            p.color=gold;drawRoundRect(target,14f,14f,p)
        }
        drawBitmap(sprite,null,target,null)
        restore()
    }
    fun bush(c:Canvas,x:Int,y:Int)=with(c){
        oval(x,y+5,24,18,green);oval(x-10,y-4,14,15,green)
        oval(x+8,y-6,15,17,0xff6eac4d.toInt());oval(x-7,y-10,13,10,pale)
        flower(x+7,y-6);oval(x-9,y+11,4,4,red)
    }
    fun arrow(c:Canvas,x:Float,y:Float,angle:Float,color:Int)=with(c){
        save();translate(x,y);rotate(angle)
        oval(0,0,17,17,color)
        p.color=cream;p.strokeWidth=4f
        drawLine(-10f,0f,9f,0f,p);drawLine(2f,-8f,9f,0f,p);drawLine(2f,8f,9f,0f,p)
        restore()
    }
    fun field(c:Canvas,row:Int,t:Double)=with(c){
        drawBitmap(background,null,full,null)
        val y=137+52*row
        rect(324,y,36,52,0,cream)
        for(j in 0..3)for(k in 0..1)rect(323+k*6,y+2+j*12+k*6,6,6,0,ink)
        arrow(this,344+sin(t*5).toFloat()*2,y+26f,0f,green)
    }
    fun picnic(c:Canvas,t:Double)=with(c){
        drawBitmap(menu,null,full,null)
        save();translate(0f,2*sin(t*4).toFloat())
        for(x in intArrayOf(94,224)){
            oval(x,192,20,20,ink);oval(x,192,11,11,cream);oval(x,192,6,6,glass)
            save();translate(x.toFloat(),192f);rotate((t*122%360).toFloat())
            for(k in 0..3){oval(0,-8,2,2,ink);rotate(90f)}
            restore()
        }
        rect(51,114,140,75,9,red)
        rect(65,127,107,41,4,glass)
        rect(186,131,58,58,11,red)
        rect(197,138,39,28,4,cream);rect(238,163,29,24,6,red)
        rect(254,167,11,9,2,gold)
        rect(98,169,35,3,1,cream)
        for(x in 80..158 step 39)tomato(x,158)
        for(i in 0..8)rect(46+i*17,112,17,25,6,if(i%2==0)cream else red)
        oval(214,149,11,10,brown)
        oval(207,141,5,5,brown);oval(221,141,5,5,brown)
        oval(214,154,7,6,cream)
        oval(210,148,2,2,ink);oval(218,148,2,2,ink);oval(214,152,2,2,ink)
        restore()
        bush(this,308,183)
    }
    private val brown=0xffbb7541.toInt()
}
