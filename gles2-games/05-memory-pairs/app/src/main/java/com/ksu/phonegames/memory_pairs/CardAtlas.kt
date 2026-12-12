package com.ksu.phonegames.memory_pairs

import android.graphics.*
import kotlin.math.*

internal class CardAtlas {
    val names=arrayOf("Whale","Crab","Puffer","Jelly","Star","Turtle","Squid","Fish","Shell")
    private val atlas=Bitmap.createBitmap(480,552,Bitmap.Config.ARGB_8888)
    private val cells=Array(9){ val x=it%3*160; val y=it/3*184; Rect(x,y,x+160,y+184) }
    private val dest=RectF()
    private val c=Canvas(atlas)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ink=0xff102d52.toInt()
    private val foam=0xfffff8db.toInt()
    private fun oval(x:Int,y:Int,w:Int,h:Int,color:Int) {
        p.color=color
        c.drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),p)
    }
    private fun poly(color:Int,vararg pts:Int){
        val path=Path()
        path.moveTo(pts[0].toFloat(),pts[1].toFloat())
        for(i in 2 until pts.size step 2)path.lineTo(pts[i].toFloat(),pts[i+1].toFloat())
        path.close()
        p.color=color
        c.drawPath(path,p)
    }
    private fun eyes(x:Int,y:Int,gap:Int) {
        for(a in intArrayOf(x-gap,x+gap)){
            oval(a,y,4,5,Color.WHITE)
            oval(a,y+1,3,4,ink)
            oval(a+1,y,1,1,Color.WHITE)
        }
    }
    init {
        for(i in cells.indices){
            c.save()
            c.translate(cells[i].left.toFloat(),cells[i].top.toFloat())
            c.scale(2f,2f)
            p.color=if(i==8)0xff68ded9.toInt() else foam
            c.drawRoundRect(0f,0f,80f,92f,10f,10f,p)
            p.color=if(i==8)0xff095579.toInt() else 0xffffedc0.toInt()
            c.drawRoundRect(3f,3f,77f,89f,8f,8f,p)
            oval(40,47,32,32,if(i==8)0xff106789.toInt() else foam)
            val red=0xffef5754.toInt()
            val sun=0xffffb22d.toInt()
            val blue=0xff307bd5.toInt()
            val cyan=0xff57e1d2.toInt()
            val mint=0xff57ba73.toInt()
            val lilac=0xffa277de.toInt()
            val pink=0xffff8ba6.toInt()
            when(i){
                0->{
                    poly(blue,44,52,60,46,55,31,65,37,74,32,69,50,50,61)
                    oval(32,47,24,19,blue)
                    oval(32,58,16,7,0xff99e3fa.toInt())
                    oval(30,22,2,6,cyan)
                    oval(23,26,3,3,cyan)
                    eyes(27,45,10)
                }
                1->{
                    for(x in intArrayOf(14,66)){
                        oval(x,36,9,11,red)
                        poly(foam,x-6,24,x+5,24,x,35)
                        for(y in 49..61 step 6)oval(x,y,8,2,red)
                    }
                    oval(40,52,25,15,red)
                    oval(40,57,12,6,0xffff9371.toInt())
                    eyes(40,37,11)
                }
                2->{
                    for(j in 0..11){
                        c.save();c.rotate(30f*j,40f,46f)
                        poly(sun,34,26,40,14,46,26)
                        c.restore()
                    }
                    oval(40,46,25,25,sun)
                    oval(40,57,18,11,0xffffdf93.toInt())
                    eyes(40,42,12)
                    oval(40,53,4,4,ink)
                }
                3->{
                    for(j in 0..4)oval(20+j*10,54,4,if(j%2==0)14 else 21,lilac)
                    oval(40,38,27,20,pink)
                    oval(30,28,8,3,foam)
                    eyes(40,41,10)
                }
                4->{
                    val pts=IntArray(20)
                    for(j in 0..9){
                        val r=if(j%2==0)35 else 16
                        pts[j*2]=(40+sin(j*PI/5)*r).roundToInt()
                        pts[j*2+1]=(47-cos(j*PI/5)*r).roundToInt()
                    }
                    poly(0xfff87728.toInt(),*pts)
                    oval(40,46,13,14,sun)
                    eyes(40,46,7)
                }
                5->{
                    for(x in intArrayOf(23,57))for(y in intArrayOf(30,63))oval(x,y,8,9,mint)
                    oval(32,47,23,22,0xff16865e.toInt())
                    poly(mint,18,45,27,32,39,34,46,48,36,61,23,59)
                    oval(59,45,14,13,mint)
                    eyes(59,43,7)
                }
                6->{
                    poly(lilac,40,12,67,51,13,51)
                    oval(40,39,17,23,lilac)
                    for(x in 25..55 step 10)oval(x,58,4,12,lilac)
                    eyes(40,45,9)
                }
                7->{
                    poly(red,47,47,72,30,68,46,72,64)
                    poly(red,22,34,41,18,46,33)
                    oval(34,46,26,19,red)
                    oval(39,46,5,18,foam)
                    oval(52,46,3,12,foam)
                    eyes(22,44,6)
                }
                else->{
                    for(j in -3..3){
                        c.save(); c.rotate(j*21f,40f,62f)
                        oval(40,44,5,20,cyan)
                        oval(40,49,1,13,0xff1182a2.toInt())
                        c.restore()
                    }
                    oval(40,65,11,4,foam)
                    for(y in intArrayOf(10,82))for(x in 10..70 step 10)oval(x,y,1,1,cyan)
                }
            }
            c.restore()
        }
    }
    fun card(canvas:Canvas,id:Int,x:Int,y:Int,scale:Float=1f) {
        dest.set(x-37*scale,y-43f,x+37*scale,y+43f)
        canvas.drawBitmap(atlas,cells[id],dest,p)
    }
}
