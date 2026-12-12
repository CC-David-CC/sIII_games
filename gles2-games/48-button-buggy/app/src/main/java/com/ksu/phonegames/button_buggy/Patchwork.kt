package com.ksu.phonegames.button_buggy

import android.graphics.*
import kotlin.math.*

internal const val ink=0xff292b43.toInt()
internal const val paper=0xfffff4d5.toInt()
internal const val mint=0xff8eeac5.toInt()
internal const val gold=0xffffd254.toInt()
internal const val blue=0xff3a5970.toInt()
internal const val rose=0xfff45655.toInt()
internal const val fir=0xff177466.toInt()

/** Layers of cut felt, wood, button hubs and brass fittings. */
internal class Patchwork {
    val shades=intArrayOf(rose,0xff018887.toInt(),0xffa353a4.toInt(),0xff3767c1.toInt(),0xffed873e.toInt())
    val skies=intArrayOf(0xff6dd8d5.toInt(),0xffffa979.toInt(),0xff79c6f7.toInt(),0xffabd997.toInt(),0xffbda4e0.toInt(),0xff555598.toInt())
    private val velvet=intArrayOf(0xff7abf78.toInt(),0xffd56854.toInt(),0xff409bbb.toInt(),0xff419988.toInt(),0xff8b73ad.toInt(),0xff454678.toInt())
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val field=Rect(0,0,360,433)
    private val quilt=Bitmap.createBitmap(720,866,Bitmap.Config.ARGB_8888)
    private var old=-1
    private val star=Path().apply {
        for(i in 0..9){
            val r=if(i%2==0)32 else 16
            val a=PI*i/5
            if(i==0)moveTo(0f,-32f) else lineTo(r*sin(a).toFloat(),-r*cos(a).toFloat())
        }
        close()
    }
    fun Canvas.d(x:Float,y:Float,r:Float,color:Int){p.color=color;drawCircle(x,y,r,p)}
    fun Canvas.l(x:Float,y:Float,a:Float,b:Float,w:Float,color:Int){
        p.color=color;p.strokeWidth=w;drawLine(x,y,a,b,p)
    }
    fun Canvas.b(x:Float,y:Float,w:Float,h:Float,r:Float,color:Int){
        p.color=color;drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    fun Canvas.oval(x:Float,y:Float,w:Float,h:Float,color:Int){
        p.color=color;drawOval(x-w,y-h,x+w,y+h,p)
    }
    fun Canvas.star(x:Float,y:Float,r:Float,color:Int){
        save();translate(x,y);scale(r/32,r/32);p.color=color;drawPath(star,p);restore()
    }
    private fun Canvas.cloud(x:Float,y:Float,u:Float){
        save();translate(x,y);scale(u,u)
        b(-43f,-7f,86f,23f,12f,0xd9fff6dc.toInt())
        d(-8f,-6f,19f,paper);d(12f,-2f,14f,paper)
        restore()
    }
    private fun Canvas.patch(x:Float,y:Float,r:Float,tint:Int){
        d(x,y,r,tint)
        for(i in 0..21){
            val a=(i*2+1)*.064
            l(x-(r-4)*cos(a).toFloat(),y-(r-4)*sin(a).toFloat(),x-(r-4)*cos(a+.062).toFloat(),
                y-(r-4)*sin(a+.062).toFloat(),1.5f,0x66fff3bc)
        }
    }
    private fun Canvas.tree(x:Float,y:Float,u:Float){
        save();translate(x,y);scale(u,u)
        b(-4f,-58f,8f,58f,3f,ink)
        oval(0f,-59f,26f,42f,fir);oval(-7f,-66f,15f,30f,0xff34a07a.toInt())
        l(0f,-23f,0f,-77f,3f,ink)
        for(i in 0..2)l(0f,-32f-i*12,if(i%2==0)12f else -12f,-44f-i*12,3f,ink)
        d(-14f,-74f,4f,gold);d(13f,-53f,4f,rose)
        restore()
    }
    fun sky(c:Canvas,route:Int,distance:Float,time:Float){
        if(route!=old){
            old=route
            with(Canvas(quilt)){
                scale(2f,2f)
                p.shader=LinearGradient(0f,0f,0f,339f,skies[route],if(route==5)0xffcc92ac.toInt() else 0xffffe69f.toInt(),Shader.TileMode.CLAMP)
                drawRect(0f,0f,360f,433f,p);p.shader=null
                val sun=if(route==5)paper else gold
                d(276f,133f,54f,0x36fff9a6);d(276f,133f,41f,0x55fff9a6);d(276f,133f,32f,sun)
                if(route==5){
                    d(261f,124f,27f,skies[route])
                    for(i in 0..32)star(1f+((i*107)%360),18f+((i*47)%179),2f+i%4,paper)
                }else{
                    cloud(54f,112f,.8f);cloud(176f,82f,.48f);cloud(315f,171f,.72f)
                }
                for(i in 0..4){
                    val x=i*100f-28f
                    val y=193f+27*((route+i)%3)
                    l(x-89,y+117,x,y,48f,velvet[route])
                    l(x,y,x+90,y+117,48f,velvet[route])
                    b(x-35,y+25,70f,118f,14f,velvet[route])
                    l(x-10,y+9,x,y,24f,paper);l(x,y,x+13,y+18,23f,paper)
                }
                for(j in 0..4)patch(j*101f-21f,316f+(j%2)*18,88f,if(j%2==0)0xff8abd70.toInt() else 0xff67aa78.toInt())
                b(0f,327f,360f,118f,0f,fir)
                // Cloth grain only touches the small cached scenery bitmap.
                val random=java.util.Random(42L)
                for(j in 0..1550){
                    val x=random.nextFloat()*360;val y=random.nextFloat()*360
                    l(x,y,x+2,y-1,1f,if(j%2==0)0x18ffffff else 0x100e3440)
                }
            }
        }
        with(c){
            drawBitmap(quilt,null,field,p)
            for(i in 0..5){
                val x=((i*103f+600-distance*.31f)%514)-74
                tree(x,333f,.62f+.16f*(i%3))
            }
            for(i in 0..3){
                val x=(i*91f+430-time*13%430)%430-15
                val y=162f+i*11
                val dy=sin(time*4+i)*4
                l(x-7,y+dy,x,y+2,2f,ink);l(x,y+2,x+6,y+dy,2f,ink)
            }
        }
    }
    private fun Canvas.wheel(n:Int,angle:Float){
        save();rotate(angle)
        val edge=when(n){1->fir;2->gold;else->rose}
        d(0f,0f,17f,ink)
        if(n!=0)for(i in 0..9){
            rotate(36f)
            b(-4f,-20f,8f,7f,2f,if(n==1)ink else 0xffc16533.toInt())
        }
        d(0f,0f,13f,edge)
        d(0f,0f,10f,paper)
        d(0f,0f,8f,edge)
        for(i in 0..3){rotate(90f);d(3f,3f,1.7f,ink)}
        restore()
    }
    fun obstacle(c:Canvas,id:Int,x:Float,y:Float)=with(c){
        save();translate(x,y)
        when(id){
            0->{for(j in -1..1){l(-4f+j*6,-6f,j*6f,0f,3f,ink);l(-4f+j*6,6f,j*6f,0f,3f,ink)}}
            1->{d(-4f,2f,7f,ink);d(5f,4f,5f,blue);d(-6f,0f,2f,paper)}
            2->{for(j in -1..1){l(-9f,6f*j,0f,j*6f+2,3f,blue);l(0f,j*6f+2,9f,j*6f-1,3f,blue)}}
            3->{b(-10f,-10f,20f,20f,7f,ink);d(4f,-1f,2f,gold);d(-4f,-1f,2f,gold)}
            4->{for(j in 0..3)l(-10f+4*j,8f,3f,4f-4*j,4f,fir);l(4f,-7f,9f,8f,5f,fir)}
            5->{for(j in -1..1)l(-8f,6f*j,7f-3*j,j*6f,2.8f,ink);d(-7f,-3f,4f,ink);d(-7f,-3f,1.5f,paper)}
            6->{for(j in -1..1)l(7f*j,8f,j*7f,-8f,4f,rose);l(-10f,-3f,10f,-3f,2f,ink)}
            7->{b(-11f,-4f,8f,11f,2f,ink);b(4f,-4f,8f,11f,2f,ink);l(-6f,-9f,6f,-9f,2f,rose)}
            8->{d(0f,0f,11f,ink);d(0f,0f,8f,gold);d(0f,0f,4f,ink)}
        }
        restore()
    }
    fun part(c:Canvas,id:Int,x:Float,y:Float,s:Float,t:Float=0f)=with(c){
        save();translate(x,y);scale(s,s)
        when(id){
            0,1,2->wheel(id,t*44)
            3->{
                d(0f,-3f,15f,ink);d(0f,-3f,12f,gold)
                d(-4f,-7f,4f,paper)
                b(-8f,7f,16f,11f,3f,ink)
                for(k in 0..1)l(-5f,10f+4*k,5f,10f+4*k,2f,paper)
            }
            4->{
                rotate(-t*120)
                for(i in 0..7){rotate(45f);b(-4f,-20f,8f,9f,1f,ink)}
                d(0f,0f,15f,ink);d(0f,0f,12f,gold);d(0f,0f,6f,ink)
            }
            5->{
                rotate(t*387)
                for(i in 0..2){
                    rotate(120f);oval(0f,-10f,8f,11f,ink);oval(-1f,-10f,5f,8f,fir)
                }
                d(0f,0f,6f,ink);d(0f,0f,4f,gold)
            }
            6->{
                for(k in 0..4)l(-10f,-12f+6*k,10f,-16f+6*k,4f,ink)
                l(-14f,-16f,14f,-16f,7f,rose);l(-14f,14f,14f,14f,7f,rose)
            }
            7->{
                l(0f,7f,0f,19f,2f,ink);oval(0f,-5f,15f,17f,ink);oval(0f,-5f,13f,15f,rose)
                oval(0f,-5f,6f,15f,gold);d(-6f,-12f,3f,paper)
                b(-6f,13f,12f,7f,2f,ink)
            }
            8->{
                b(-18f,-16f,32f,32f,12f,ink);b(-14f,-13f,27f,26f,10f,rose)
                b(-7f,-7f,23f,14f,7f,ink)
                for(i in 0..1)b(7f,-13f+i*20,6f,6f,1f,paper)
            }
        }
        restore()
    }
    private fun Canvas.panda(t:Float){
        // Ears, eye patches, eye glints and a scarf fluttering in the wind.
        val orange=0xffd97535.toInt()
        val brown=0xff833539.toInt()
        l(-12f,-28f,-44f,-32f+sin(t*9)*5,8f,rose)
        oval(0f,-17f,16f,20f,brown)
        val blink=t%3.7f<.1f
        save();translate(0f,-45f+sin(t*4)*1.3f)
        for(j in -1..1 step 2){
            d(j*17f,-13f,10f,ink);d(j*17f,-13f,8f,paper);d(j*17f,-13f,5f,brown)
        }
        oval(0f,0f,26f,22f,ink);oval(0f,0f,24f,20f,orange)
        oval(3f,6f,20f,12f,paper)
        for(j in -1..1 step 2){
            val x=4f+j*10
            oval(x,3f,7f,8f,brown)
            if(blink)l(x-3,2f,x+3,2f,2f,ink)
            else{d(x+1,1f,4.5f,ink);d(x+2,-1f,1.8f,paper)}
            l(x-4,-7f,x+1,-8f,2.8f,paper)
        }
        oval(5f,8f,4f,2.8f,ink)
        l(3f,12f,6f,14f,1.4f,brown);l(6f,14f,10f,12f,1.4f,brown)
        b(-17f,-22f,35f,12f,7f,ink);b(-14f,-20f,29f,8f,4f,fir)
        l(-17f,-12f,23f,-12f,4f,mint)
        restore()
        b(-14f,-28f,29f,7f,3f,rose)
        l(5f,-24f,21f,-17f,8f,brown);d(23f,-18f,5f,paper)
    }
    fun car(c:Canvas,g:Trail,x:Float,y:Float,scale:Float,t:Float,tilt:Float=0f)=with(c){
        save();translate(x,y);rotate(tilt);scale(scale,scale)
        val color=shades[g.paint]
        val wheel=g.parts[0]
        val running=g.state==Trail.DRIVE
        val roll=if(running)(g.angle*57.29578).toFloat() else sin(t*.91f)*14
        val option=g.part(2)
        if(option==7){
            l(-43f,-16f,-55f,-45f,2f,ink)
            part(c,7,-56f,-58f,1.04f,t)
        }
        if(g.part(1)==5){l(-46f,-14f,-59f,-28f,6f,ink);part(c,5,-59f,-29f,.88f,t)}
        panda(t)
        b(-53f,-18f,106f,26f,8f,ink)
        b(-50f,-15f,100f,20f,6f,color)
        l(-45f,-11f,43f,-11f,2f,0x90ffeed1.toInt())
        b(23f,-25f,33f,28f,8f,ink);b(25f,-22f,28f,21f,7f,color)
        for(j in 0..3)l(29f+4*j,-16f,29f+4*j,-10f,2f,ink)
        b(50f,-18f,9f,9f,2f,gold)
        if(g.part(1)!=5)part(c,g.part(1),-38f,-25f,.64f,t)
        if(option==6)part(c,6,0f,4f,.61f,t)
        if(option==8)part(c,8,53f,-21f,.7f,t)
        if(option==7)star(0f,-4f,10f,paper)
        for(k in -1..1 step 2){
            save();translate(k*37f,0f)
            wheel(wheel,roll);restore()
        }
        restore()
    }
}
