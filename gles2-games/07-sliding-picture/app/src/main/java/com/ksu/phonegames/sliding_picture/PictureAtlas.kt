package com.ksu.phonegames.sliding_picture

import android.content.res.Resources
import android.graphics.*

internal class PictureAtlas(res:Resources){
    private val art=intArrayOf(R.drawable.meadow,R.drawable.night,R.drawable.harbor)
    private val pictures=Array(3){i->
        BitmapFactory.decodeResource(res,art[i],BitmapFactory.Options().apply{inSampleSize=2})
    }
    private val slices=Array(3){l->
        val n=pictures[l].width
        Array(9){val x=it%3;val y=it/3;Rect(x*n/3,y*n/3,(x+1)*n/3,(y+1)*n/3)}
    }
    private val rect=RectF()
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    fun draw(c:Canvas,l:Int,x:Float,y:Float,size:Int,id:Int=-1){
        rect.set(x,y,x+size,y+size)
        c.drawBitmap(pictures[l],if(id<0)null else slices[l][id],rect,paint)
    }
}
