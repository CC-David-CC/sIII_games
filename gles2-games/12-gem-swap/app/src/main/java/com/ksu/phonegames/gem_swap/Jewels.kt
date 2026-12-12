package com.ksu.phonegames.gem_swap

import android.graphics.*

/** Five silhouettes cut from different stones. Bake the facets once at phone resolution. */
internal class Jewels {
    private val rims=arrayOf(
        intArrayOf(-21,-5,-12,-17,12,-17,21,-5,0,21),
        intArrayOf(-15,-18,15,-18,20,-11,20,11,15,18,-15,18,-20,11,-20,-11),
        intArrayOf(0,-22,18,-1,0,22,-18,-1),
        intArrayOf(0,-22,7,-9,22,-7,12,4,14,20,0,12,-14,20,-12,4,-22,-7,-7,-9),
        intArrayOf(-21,4,-19,-7,-10,-16,0,-19,10,-16,19,-7,21,4,15,15,0,20,-15,15)
    )
    private val colors=intArrayOf(0xfff24567.toInt(),0xff15d88f.toInt(),0xff4597ff.toInt(),
        0xffffa834.toInt(),0xffb376ff.toInt())
    private fun shade(color:Int,f:Float):Int{
        fun tone(v:Int)=if(f<=1f)(f*v).toInt() else (v+(f-1f)*(255-v)).toInt()
        return Color.rgb(tone(Color.red(color)),tone(Color.green(color)),tone(Color.blue(color)))
    }
    private val atlas=Bitmap.createBitmap(500,100,Bitmap.Config.ARGB_8888)
    private val cells=Array(5){Rect(it*100,0,it*100+100,100)}
    private val rect=RectF()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    init{
        val canvas=Canvas(atlas)
        val face=Path()
        for(i in rims.indices){
            canvas.save()
            canvas.translate(100f*i+50f,50f);canvas.scale(2f,2f)
            val v=rims[i]
            fun polygon(color:Int,vararg points:Float){
                face.rewind()
                face.moveTo(points[0],points[1])
                for(j in 2 until points.size step 2)face.lineTo(points[j],points[j+1])
                face.close()
                paint.color=color
                canvas.drawPath(face,paint)
            }
            canvas.save()
            canvas.translate(0f,2f)
            polygon(0xff100f26.toInt(),*FloatArray(v.size){v[it].toFloat()})
            canvas.restore()
            val color=colors[i]
            polygon(shade(color,.76f),*FloatArray(v.size){v[it].toFloat()})
            val inside=FloatArray(v.size){v[it]*.59f-if(it%2==1)2 else 0}
            for(j in v.indices step 2){
                val k=(j+2)%v.size
                val strength=1f-(v[j]+v[k])*.009f-(v[j+1]+v[k+1])*.011f
                polygon(shade(color,strength),v[j].toFloat(),v[j+1].toFloat(),v[k].toFloat(),v[k+1].toFloat(),inside[k],inside[k+1])
                polygon(shade(color,strength*.83f),v[j].toFloat(),v[j+1].toFloat(),inside[k],inside[k+1],inside[j],inside[j+1])
            }
            polygon(color,*inside)
            polygon(0x7affffff,-9f,-6f,-4f,-10f,6f,-6f)
            canvas.drawCircle(-6f,-7f,1.85f,Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=Color.WHITE})
            canvas.restore()
        }
        // The last facet uses translucent white. Composite the baked sprite at full opacity.
        paint.alpha=255
    }
    fun draw(c:Canvas,id:Int,x:Float,y:Float,scale:Float){
        val r=25f*scale
        rect.set(x-r,y-r,x+r,y+r)
        c.drawBitmap(atlas,cells[id],rect,paint)
    }
}
