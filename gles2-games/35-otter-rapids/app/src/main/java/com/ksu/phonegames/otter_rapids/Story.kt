package com.ksu.phonegames.otter_rapids

import android.graphics.*
import kotlin.math.*

/** Hand-drawn layers baked at twice play resolution. */
internal class Story {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        strokeCap=Paint.Cap.ROUND
        strokeJoin=Paint.Join.ROUND
    }
    private val line=0xff3e2634.toInt()
    private val cocoa=0xff9e5532.toInt()
    private val warm=0xffce7946.toInt()
    private val cream=0xffffedc0.toInt()
    private val white=0xfffffff5.toInt()
    private val yellow=0xffffdc48.toInt()
    private val orange=0xffff8424.toInt()
    private val peach=0xffffb77f.toInt()
    private val pink=0xffff5771.toInt()
    private val leaf=0xff71ca4e.toInt()
    private val pine=0xff145451.toInt()
    private val water=0xff1686ab.toInt()
    private val sky=0xff70e5f4.toInt()
    private val plum=0xff623a86.toInt()
    private val rect=RectF()
    private fun Canvas.oval(x:Float,y:Float,w:Float,h:Float,color:Int){
        p.color=color
        drawOval(x-w,y-h,x+w,y+h,p)
    }
    private fun Canvas.round(x:Float,y:Float,w:Float,h:Float,color:Int,border:Float=1.6f){
        oval(x,y,w+border,h+border,line)
        oval(x,y,w,h,color)
    }
    private fun Canvas.stroke(x:Float,y:Float,u:Float,v:Float,size:Float,color:Int){
        p.color=color;p.strokeWidth=size
        drawLine(x,y,u,v,p)
    }
    private fun Canvas.shape(path:Path,fill:Int,width:Float=0f){
        if(width>0){
            p.style=Paint.Style.STROKE
            p.strokeWidth=width*2;p.color=line
            drawPath(path,p)
            p.style=Paint.Style.FILL
        }
        p.color=fill
        drawPath(path,p)
    }
    private fun sprite(w:Int,h:Int,zoom:Int=2,paint:Canvas.()->Unit):Bitmap{
        val bmp=Bitmap.createBitmap(w*zoom,h*zoom,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        c.scale(zoom.toFloat(),zoom.toFloat())
        c.translate(w*.5f,h*.5f)
        c.paint()
        return bmp
    }
    fun stamp(c:Canvas,bmp:Bitmap,x:Float,y:Float,w:Float){
        val h=w*bmp.height/bmp.width
        rect.set(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f)
        p.alpha=255
        c.drawBitmap(bmp,null,rect,p)
    }
    private fun Canvas.eye(x:Float,y:Float,r:Float){
        oval(x,y,r,r*1.25f,line)
        oval(x-.25f*r,y-.42f*r,.38f*r,.45f*r,white)
    }
    private fun Canvas.sprout(x:Float,y:Float){
        stroke(x,y,x+3,y-11,3f,line)
        save();translate(x+8,y-9);rotate(-26f)
        round(0f,0f,7f,3.7f,leaf,1.1f)
        stroke(-4f,0f,1f,0f,1f,pine)
        restore()
    }
    val boats=Array(3){fruit->sprite(108,104,4){
        oval(0f,27f,43f,18f,0x490e5462)
        round(0f,20f,41f,20f,when(fruit){0->0xffe15222.toInt();1->0xffb5263d.toInt();else->pine},2.1f)
        round(0f,15f,41f,20f,when(fruit){0->orange;1->pink;else->leaf},1.1f)
        oval(0f,15f,37f,17f,cream)
        oval(0f,15f,34f,15f,when(fruit){0->yellow;1->0xffffd293.toInt();else->0xfffc4952.toInt()})
        for(i in 0..8){
            val a=PI*i/8
            val x=cos(a).toFloat();val y=sin(a).toFloat()
            if(fruit==0)stroke(20*x,15+7*y,33*x,15+15*y,1.8f,cream)
            else oval(29*x,15+12*y,1.3f,2f,line)
        }
        oval(0f,12f,24f,10f,line)
        if(fruit<2)sprout(32f,5f)
        round(0f,0f,15f,17f,cocoa)
        oval(0f,3f,10f,11f,cream)
        stroke(-12f,-1f,12f,-1f,6f,0xff1498aa.toInt())
        stroke(-4f,0f,-12f,9f,5f,sky)
        for(i in -1..1 step 2){
            val x=i.toFloat()
            round(17*x,-29f,7f,7f,cocoa)
            oval(17*x,-29f,4f,4f,peach)
        }
        round(0f,-19f,22.8f,18.8f,cocoa,2.2f)
        oval(0f,-21f,21.8f,16.4f,warm)
        oval(-8f,-22f,10f,11f,0xffec9751.toInt())
        oval(8f,-22f,10f,11f,0xffec9751.toInt())
        oval(0f,-12f,17f,10.5f,cream)
        for(i in -1..1 step 2){
            val x=i.toFloat()
            eye(9*x,-22f,3.2f)
            oval(16*x,-15.5f,3.1f,1.8f,0xffed8065.toInt())
            stroke(12*x,-12f,26*x,-15f,1f,line)
            stroke(12*x,-10f,25*x,-8f,1f,line)
            oval(6*x,-13f,.8f,.8f,cocoa)
            oval(9*x,-11f,.8f,.8f,cocoa)
        }
        oval(0f,-16f,5f,3.2f,line)
        oval(-1.5f,-17f,1.5f,.7f,white)
        shape(Path().apply{
            moveTo(-4f,-11f);quadTo(0f,-9f,4f,-11f);quadTo(0f,-2f,-4f,-11f);close()
        },pink,1f)
        save();translate(-5f,-36f);rotate(-11f)
        round(0f,-2f,11f,6f,leaf,1.2f)
        round(1f,2f,14f,2.6f,pine,1f)
        oval(-4f,-4f,3f,1.4f,0xffcef587.toInt())
        restore()
        save();translate(0f,12f);rotate(-9f)
        stroke(-36f,0f,34f,0f,5.4f,line)
        stroke(-36f,0f,34f,0f,2.7f,peach)
        round(-39f,0f,10f,5f,yellow)
        stroke(-43f,-1f,-35f,-1f,1.2f,white)
        for(i in -1..1 step 2){
            round(i*14f,0f,5f,5.5f,warm)
            stroke(i*14f,-3f,i*14f,0f,1f,cocoa)
        }
        restore()
        oval(0f,39f,10f,1.1f,0xafffffff.toInt())
    }}
    val duck=bird(false)
    val mama=bird(true)
    private fun bird(mother:Boolean)=sprite(52,54,3){
        oval(0f,15f,21f,5f,0x4b124959)
        round(-1f,8f,16f,10f,if(mother)cream else yellow)
        round(-10f,7f,9f,5.6f,if(mother)white else 0xffffed77.toInt(),1f)
        round(4f,-6f,12.8f,12f,if(mother)white else yellow)
        oval(3f,-10f,8f,5f,if(mother)cream else 0xffffec7c.toInt())
        round(13f,-2f,7.8f,3.2f,orange,1.1f)
        stroke(11f,-1.5f,19f,-1.5f,1f,cocoa)
        eye(6f,-8f,2.3f)
        oval(0f,-3f,2.6f,1.5f,0xffffa373.toInt())
        if(mother){
            round(-6f,-17f,4f,5f,pink,1.1f)
            round(3f,-17f,4f,5f,pink,1.1f)
            round(-1f,-17f,2f,2f,cream,1f)
        }else stroke(2f,-18f,-2f,-21f,2f,orange)
    }
    val star=sprite(42,42){
        val star=Path()
        for(i in 0..9){
            val a=PI*i/5-PI/2
            val r=if(i%2==0)18f else 10.5f
            val x=r*cos(a).toFloat();val y=r*sin(a).toFloat()
            if(i==0)star.moveTo(x,y)else star.lineTo(x,y)
        }
        star.close()
        shape(star,yellow,1.9f)
        eye(-4f,0f,1.5f);eye(4f,0f,1.5f)
        oval(-2f,-7f,2.1f,1.7f,white)
        stroke(-1f,4f,1f,4f,1.3f,orange)
    }
    val foam=sprite(64,56){
        oval(0f,16f,27f,7f,0x7404486c)
        shape(Path().apply{
            moveTo(-27f,14f);quadTo(-15f,12f,-13f,-5f)
            cubicTo(-10f,-24f,17f,-20f,20f,-4f)
            quadTo(9f,-9f,12f,1f);quadTo(13f,11f,26f,12f)
            quadTo(3f,23f,-27f,14f);close()
        },plum,2f)
        oval(-4f,8f,13f,6f,0xff9253bc.toInt())
        for(i in 0..4)oval(-9f+6*i,-10f-5*sin(PI*i/4).toFloat(),5.2f,5.8f,white)
        oval(-15f,-16f,3.3f,3.3f,sky)
        oval(19f,-20f,2.4f,2.4f,white)
        stroke(-9f,-1f,-4f,2f,2.5f,white)
        stroke(6f,-1f,1f,2f,2.5f,white)
        oval(-2f,7f,3.5f,2f,line)
    }
    val heart=sprite(34,34){
        shape(Path().apply{
            moveTo(0f,14f);cubicTo(-29f,-5f,-9f,-22f,0f,-9f)
            cubicTo(9f,-22f,29f,-5f,0f,14f)
        },pink,1.6f)
        oval(-7f,-7f,3f,2f,white)
    }
    val hand=sprite(50,52){
        round(0f,6f,12f,13f,cream)
        for(i in 0..3){
            val x=-9f+6*i
            val y=if(i==0)-20f else -5f+i
            stroke(x,5f,x,y,8f,line);stroke(x,7f,x,y,5f,cream)
        }
        stroke(-6f,12f,-17f,2f,9f,line)
        stroke(-3f,13f,-17f,2f,6f,cream)
        oval(0f,8f,11f,8f,cream)
        round(0f,19f,10f,3f,pink)
    }
    private val tile=Bitmap.createBitmap(720,840,Bitmap.Config.ARGB_8888)
    private var stretch=-1
    private fun paintBank(level:Int){
        val c=Canvas(tile)
        c.scale(2f,2f)
        val river=intArrayOf(water,0xff227f91.toInt(),0xff2c8eac.toInt(),0xff485f9e.toInt(),0xff2e77a9.toInt(),0xff34457d.toInt())[level]
        c.drawColor(river)
        val rng=java.util.Random(level.toLong())
        for(i in 0..78){
            val x=rng.nextInt(308)+24f
            val y=rng.nextInt(404)+7f
            c.stroke(x,y,x+5+rng.nextInt(14),y-1,1.6f,0x44e6ffff)
            if(i%3==0)c.oval(x-5,y,1.3f,1.3f,0x66ffffff)
        }
        for(side in 0..1){
            c.save()
            if(side==1){c.translate(360f,0f);c.scale(-1f,1f)}
            for(i in -1..15){
                val x=4+4*sin(i*1.4f)
                val y=15f+i*30
                c.oval(x,y,32f,28f,0x67163a49)
                c.oval(x-3,y,29f,25f,pine)
                c.oval(x-6,y-3,27f,23f,if(level%2==0)leaf else 0xff91b744.toInt())
                c.oval(x+6,y-6,7f,3f,0xffbede60.toInt())
                if(i%3==0){
                    for(j in 0..4){
                        val a=j*2*PI/5
                        c.oval(11+6*cos(a).toFloat(),y+6*sin(a).toFloat(),4f,4f,if(level%3==0)white else pink)
                    }
                    c.oval(11f,y,4f,4f,yellow)
                }else if(i%3==1){
                    c.oval(25f,y+4,9f,6f,pine)
                    c.oval(26f,y+1,8f,6f,0xff8ca8aa.toInt())
                    c.oval(23f,y-1,4f,2f,cream)
                }
            }
            c.restore()
        }
        if(level==3 || level==5)for(i in 0..24){
            val x=rng.nextInt(330)+15f;val y=rng.nextInt(385)+16f
            c.oval(x,y,6f,6f,0x22ffedb6);c.oval(x,y,1.6f,1.6f,yellow)
        }
    }
    fun river(c:Canvas,level:Int,offset:Float){
        if(stretch!=level){paintBank(level);stretch=level}
        val shift=offset%420f
        for(i in -1..1)stamp(c,tile,180f,210+shift+i*420,360f)
    }
}
