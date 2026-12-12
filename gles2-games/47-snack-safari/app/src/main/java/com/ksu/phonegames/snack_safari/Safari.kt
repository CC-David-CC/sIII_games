package com.ksu.phonegames.snack_safari

import android.graphics.*
import kotlin.math.*

internal const val ink=0xff292038.toInt()
internal const val plum=0xff593a56.toInt()
internal const val cream=0xfffff4d9.toInt()
internal const val milk=0xfffffdf3.toInt()
internal const val mint=0xff6be0ad.toInt()
internal const val gold=0xffffcd58.toInt()
internal const val berry=0xffef6d77.toInt()

/** All art uses the same space as the touch targets. The hills, foliage and
 * blanket are rasterized once per setting. Guests are jointed paper shapes. */
internal class Safari {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val path=Path()
    private val land=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
    private val rect=Rect(0,0,360,640)
    private var cached=-1
    private val skies=intArrayOf(0xff58bee0.toInt(),0xfff68979.toInt(),0xff48427d.toInt())
    private val hills=intArrayOf(0xff65baa4.toInt(),0xffca7275.toInt(),0xff494476.toInt())
    private val leaves=intArrayOf(0xff225956.toInt(),0xff77454f.toInt(),0xff243555.toInt())
    private val coat=intArrayOf(0xff89beda.toInt(),0xffffbd4c.toInt(),0xffb391c3.toInt(),
        0xffffce68.toInt(),0xfff1eacd.toInt(),0xffe9985f.toInt())
    private val shade=intArrayOf(0xff5892bd.toInt(),0xffdc7f38.toInt(),0xff835694.toInt(),
        0xffe08645.toInt(),0xffc5b9b7.toInt(),0xffb86948.toInt())
    private fun Canvas.dot(x:Float,y:Float,r:Float,c:Int){p.color=c;drawCircle(x,y,r,p)}
    private fun Canvas.oval(x:Float,y:Float,w:Float,h:Float,c:Int){
        p.color=c;drawOval(x-w,y-h,x+w,y+h,p)
    }
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,col:Int){
        p.strokeWidth=w;p.color=col;drawLine(x,y,u,v,p)
    }
    private fun Canvas.arc(x:Float,y:Float,w:Float,h:Float,a:Float,b:Float,s:Float,c:Int){
        p.style=Paint.Style.STROKE;p.color=c;p.strokeWidth=s
        drawArc(x-w,y-h,x+w,y+h,a,b,false,p);p.style=Paint.Style.FILL
    }
    private fun Canvas.tri(x:Float,y:Float,u:Float,v:Float,a:Float,b:Float,c:Int){
        path.rewind();path.moveTo(x,y);path.lineTo(u,v);path.lineTo(a,b);path.close()
        p.color=c;drawPath(path,p)
    }
    fun star(c:Canvas,x:Float,y:Float,size:Float,color:Int){
        path.rewind()
        for(i in 0..9){
            val a=i*PI/5
            val r=if(i%2==0)size else size*.51f
            val u=x+(r*sin(a)).toFloat();val v=y-(r*cos(a)).toFloat()
            if(i==0)path.moveTo(u,v)else path.lineTo(u,v)
        }
        path.close();p.color=color;c.drawPath(path,p)
    }
    private fun Canvas.tree(x:Float,y:Float,s:Float,color:Int){
        save();translate(x,y);scale(s,s)
        line(0f,0f,-3f,-44f,6f,color)
        line(-3f,-18f,19f,-40f,3f,color)
        line(-2f,-25f,-23f,-44f,4f,color)
        for(i in -2..2)oval(i*11f,-43f-5*(2-abs(i)),18f,8f,color)
        restore()
    }
    private fun rebuild(k:Int){
        val c=Canvas(land)
        c.scale(2f,2f)
        p.shader=LinearGradient(0f,0f,0f,238f,skies[k],if(k==2)0xffc391aa.toInt() else 0xffffdf9e.toInt(),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,640f,p)
        p.shader=null
        c.dot(290f,124f,47f,0x42ffebae)
        c.dot(290f,124f,35f,cream)
        if(k==2){
            c.dot(279f,113f,31f,0xff826393.toInt())
            for(i in 0..34)star(c,(i*167%360).toFloat(),(i*47%176).toFloat(),2.1f+i%3,cream)
        }
        for(i in 0..3){
            val x=37f+91*i;val y=91f+57*(i%2)
            c.oval(x,y,35f,5f,0x77fff8df)
            c.oval(x-6,y-5,18f,6f,0x77fff8df)
        }
        c.oval(115f,294f,228f,103f,hills[k])
        c.oval(312f,288f,167f,115f,hills[k])
        c.tree(55f,225f,.9f,leaves[k])
        c.tree(285f,222f,.59f,leaves[k])
        c.tree(322f,228f,1.3f,leaves[k])
        c.oval(180f,288f,269f,68f,if(k==2)0xff466881.toInt() else 0xff5bbbb5.toInt())
        for(i in 0..39){
            val x=(i*127%362).toFloat();val y=(i*31%61+223).toFloat()
            c.line(x,y,x+17,y,1.4f,0x40ffffdd)
        }
        for(i in 0..20)c.oval(20f*i,294f,25f,17f+i*19%12,leaves[k])
        for(sign in -1..1 step 2){
            c.save();c.translate(180f+177*sign,298f)
            for(i in 0..7){
                c.save()
                c.rotate(sign*(i*19f-39))
                c.oval(0f,-39f,9f,48f,if(i%2==0)leaves[k] else 0xff428b65.toInt())
                c.line(0f,-7f,0f,-64f,1.5f,0x77d7df81);c.restore()
            }
            c.restore()
        }
        // A blanket with stitched binding and repeating gingham checks.
        p.color=0xffc24f5b.toInt();c.drawRect(0f,287f,360f,640f,p)
        p.color=0x25ffe9a4
        for(i in 0..10){
            c.drawRect(i*36f,287f,i*36f+18f,640f,p)
            c.drawRect(0f,287f+i*36,360f,305f+i*36,p)
        }
        for(i in 0..32)c.line(i*12f,292f,i*12f+6,292f,1.5f,cream)
    }
    fun backdrop(c:Canvas,level:Int,time:Float){
        val k=when{level<8->0;level<15->1;else->2}
        if(k!=cached){rebuild(k);cached=k}
        p.color=milk
        c.drawBitmap(land,null,rect,p)
        for(i in 0..5){
            val x=((time*9+i*83)%426)-33
            val y=114f+i*23%82+sin(i+time*1.7f)*6
            if(k==2){
                c.dot(x,y,5f,0x40ffef9d);c.dot(x,y,2f+sin(3*time+i),gold)
            }else{
                val flap=sin(time*4+i)*3
                for(j in -1..1 step 2)c.line(x,y,x+j*5,y-3+flap,1.5f,0x9363495b.toInt())
            }
        }
    }
    fun animal(c:Canvas,id:Int,x:Float,y:Float,s:Float,t:Float,happy:Boolean,mouth:Float,look:Float=0f){
        val main=coat[id];val dark=shade[id]
        val bob=sin(t*2+id)*1.7f
        with(c){
            save();translate(x,y);scale(s,s)
            oval(0f,62f,41f,7f,0x461c1930)
            oval(0f,36f,32f,31f,dark)
            oval(0f,32f,31f,30f,main)
            oval(0f,41f,20f,18f,cream)
            if(id==3)for(i in 0..2)dot(-21f+i*13,42f+i%2*6,4f,dark)
            for(side in -1..1 step 2){
                val y0=50f-if(happy)12+sin(t*8+side)*6 else 0f
                line(side*21f,32f,side*31f,y0,16f,dark)
                dot(side*31f,y0,8f,main)
                dot(side*31f,58f,8f,dark)
                dot(side*31f,55f,8f,main)
            }
            translate(0f,bob-6*mouth)
            rotate(2.2f*sin(t*1.4f+id))
            if(id==1){
                for(i in 0..11){
                    rotate(30f)
                    dot(0f,-33f,17f,0xffac483b.toInt())
                    dot(0f,-33f,14.8f,0xffe96736.toInt())
                }
            }
            for(i in -1..1 step 2){
                when(id){
                    0->{
                        oval(i*39f,0f,25f,32f,dark)
                        oval(i*40f,-3f,23f,30f,main)
                        oval(i*44f,-3f,16f,24f,0xffe596a7.toInt())
                    }
                    3,4->{
                        save();translate(i*31f,-26f);rotate(i*52f)
                        oval(0f,-11f,10f,17f,main)
                        oval(0f,-12f,5f,11f,berry)
                        restore()
                        if(id==3){
                            line(i*14f,-20f,i*16f,-43f,7f,main)
                            dot(i*16f,-43f,6f,plum)
                        }
                    }
                    else->{
                        val dy=if(id==2)-35f else -26f
                        dot(i*26f,dy,12f,dark);dot(i*26f,dy-2,10f,main)
                        dot(i*26f,dy-2,6f,plum)
                    }
                }
            }
            oval(0f,2f,38f,35f,dark)
            oval(0f,-1f,38f,35f,main)
            if(id==4 || id==3){
                for(i in -1..1 step 2){
                    if(id==4){
                        tri(i*31f,-22f,i*37f,-9f,i*16f,-12f,ink)
                        tri(i*38f,-2f,i*37f,7f,i*20f,3f,ink)
                        tri(i*13f,-34f,i*24f,-29f,i*11f,-15f,ink)
                    }else{
                        dot(i*23f,-21f,6f,dark)
                        dot(i*30f,-10f,4f,dark)
                    }
                }
                if(id==4)for(i in -1..1)line(i*5f,-31f,i*6f+3,-40f,7f,ink)
            }
            if(id==2)for(i in -1..1 step 2)dot(i*15f,-22f,15f,main)
            val eyeY=if(id==2)-18f else -6f
            for(i in -1..1 step 2){
                val u=i*15f
                if(id==5)oval(u,eyeY,13f,12f,plum)
                oval(i*25f,6f,6f,3.5f,0x96ff6b6e.toInt())
                if(happy || (t+id*.37f)%4.2f<.115f)
                    arc(u,eyeY+2,6f,6f,201f,138f,3.2f,if(id==5)cream else ink)
                else{
                    oval(u,eyeY,8.3f,9f,milk)
                    dot(u+look*2,eyeY+1,6.3f,ink);dot(u-1.6f+look*2,eyeY-2,2.3f,milk)
                }
            }
            if(id==2 || id==3 || id==4){
                val muzzle=if(id==4)plum else if(id==2)0xffca9cc9.toInt() else cream
                oval(0f,14f,if(id==2)40f else 28f,if(id==2)24f else 18f,muzzle)
                for(i in -1..1 step 2)oval(i*(if(id==2)19f else 12f),8f,3f,4.3f,if(id==4)cream else plum)
            }
            if(id==1 || id==5){
                for(i in -1..1 step 2)dot(i*7f,13f,10f,cream)
                tri(-6f,5f,6f,5f,0f,12f,plum)
            }
            if(mouth>.08f){
                oval(0f,20f,7f,8f*mouth,ink)
                oval(0f,20f+mouth*4,5f,mouth*3,berry)
            }else arc(0f,17f,7f,5f,16f,148f,2.6f,if(id==4)cream else plum)
            if(id==0){
                val tip=9+sin(3*t)*4
                arc(11f,22f,12f,14f,-15f,197f,13f,dark)
                arc(11f,20f,12f,14f,-15f,197f,11f,main)
                line(0f,9f,0f,20f,13f,main)
                line(23f,20f,25f,tip,10f,main);oval(25f,tip,5f,3f,dark)
                line(-4f,10f,3f,10f,1.8f,dark);line(-4f,15f,3f,15f,1.8f,dark)
            }
            restore()
        }
    }
    fun fruit(c:Canvas,id:Int,x:Float,y:Float,r:Float){
        with(c){
            save();translate(x,y);scale(r/16f,r/16f)
            oval(0f,12f,12f,3.6f,0x37292038)
            when(id){
                0,1,5->{
                    val col=when(id){0->0xffffab30.toInt();1->0xffeb4453.toInt();else->0xffa2cf46.toInt()}
                    val dark=when(id){0->0xffe56e21.toInt();1->0xffb02f4e.toInt();else->0xff638e37.toInt()}
                    if(id==0)rotate(24f)
                    if(id==5){oval(0f,-5f,8f,10f,col);oval(0f,6f,13f,10f,dark)}
                    else oval(0f,3f,14f,13f,dark)
                    oval(0f,if(id==5)4f else 1f,if(id==0)12.8f else 13.5f,if(id==5)10f else 13f,col)
                    line(0f,-8f,2f,-15f,2.6f,plum)
                    rotate(22f,0f,-12f);oval(7f,-12f,6f,3.5f,0xff378348.toInt())
                    dot(-7f,0f,3.1f,0xaafffff1.toInt())
                }
                2->{
                    arc(0f,-3f,13f,14f,0f,180f,6f,0xff378348.toInt())
                    arc(0f,-3f,12f,12f,0f,180f,4f,cream)
                    p.color=0xfff25762.toInt();drawArc(-12f,-15f,12f,9f,0f,180f,true,p)
                    for(i in -1..1)oval(i*6f,1f+if(i==0)3 else 0,1.1f,1.7f,ink)
                }
                3->{
                    arc(-2f,-3f,12f,13f,-5f,155f,9f,0xffd5872b.toInt())
                    arc(-2f,-5f,12f,13f,0f,155f,8f,gold)
                    arc(-2f,-6f,11f,12f,20f,104f,2.6f,cream)
                    line(10f,-4f,10f,-12f,5f,gold);dot(10f,-12f,2.6f,plum)
                }
                else->{
                    line(0f,-8f,6f,-15f,3f,0xff498546.toInt())
                    for(i in -1..1){
                        val u=i*7f;val v=if(i==0)6f else -3f
                        dot(u,v,8.2f,plum);dot(u,v-1,7.5f,0xff7864cb.toInt())
                        dot(u-2,v-4,2.6f,0xffcdb3f4.toInt())
                    }
                }
            }
            restore()
        }
    }
}
