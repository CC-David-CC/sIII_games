package com.ksu.phonegames.top_down_space_shooter

import android.graphics.*

internal class Fleet {
    private val image=Bitmap.createBitmap(112*8,112,Bitmap.Config.ARGB_8888)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val boxes=Array(8){Rect(112*it,0,112*(it+1),112)}
    private val dest=RectF()
    init{
        val canvas=Canvas(image)
        val patterns=arrayOf(
            "...1.../...2.../1.232.1/1223221/1222221/12.1.21/.3...3.",
            "..111../.12221./2122212/2233322/2122212/.1...1./1.....1",
            "1.....1/21...12/1222221/.13331./.12221./.12.21./..1.1..",
            "...3.../..212../.21212./2233322/1212121/..212../...1...",
            ".1...1./121.121/1222221/.13331./1222221/121.121/.1...1.",
            "..121../.11211./2122212/1213121/2122212/.11211./..121..",
            "......./......./...2.../..232../...2.../......./.......",
            "......./..111../.12221./.12321./.12221./..111../.......")
        val colors=intArrayOf(0x58eadd,0xff9575,0xff699d,0xc297ff,0x98ef83,0xff536e,0x74faff,0xff9842)
        for((i,pattern) in patterns.withIndex()){
            for((j,c) in pattern.replace("/","").withIndex()){
                if(c=='.')continue
                val left=i*112f+(j%7)*16
                val top=j/7*16f
                p.color=when(c){
                    '1'->if(i==0)0xff457de3.toInt() else 0xffa23e6f.toInt()
                    '2'->colors[i] or 0xff000000.toInt()
                    else->Color.WHITE
                }
                canvas.drawRect(left,top,left+16,top+16,p)
            }
        }
    }
    fun draw(c:Canvas,i:Int,x:Double,y:Double,r:Int){
        dest.set(x.toFloat()-r,y.toFloat()-r,x.toFloat()+r,y.toFloat()+r)
        c.drawBitmap(image,boxes[i],dest,p)
    }
}
