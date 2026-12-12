package com.ksu.phonegames.moon_bounce

import android.graphics.*
import kotlin.math.*

/** Original paper-cut characters and a painted proscenium. */
internal class Stage{
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val edge=0xff311d3f.toInt()
    private val gold=0xffffc954.toInt()
    private val honey=0xffe88227.toInt()
    private val paper=0xffffedc7.toInt()
    private val blush=0xffff8784.toInt()
    private val blue=0xff5ddaef.toInt()
    private val berry=0xffe14169.toInt()
    private val sea=0xff21879a.toInt()
    private val snow=0xfffffdf6.toInt()
    private val velvet=0xff90345b.toInt()
    private val dst=RectF()
    private fun Canvas.oval(x:Float,y:Float,w:Float,h:Float,color:Int){
        p.color=color;drawOval(x-w,y-h,x+w,y+h,p)
    }
    private fun Canvas.round(x:Float,y:Float,w:Float,h:Float,color:Int,border:Float=1.35f){
        oval(x,y,w+border,h+border,edge);oval(x,y,w,h,color)
    }
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,color:Int){
        p.color=color;p.strokeWidth=w;drawLine(x,y,u,v,p)
    }
    private fun Canvas.fill(path:Path,color:Int,border:Float=0f){
        if(border>0){
            p.color=edge;p.style=Paint.Style.STROKE;p.strokeWidth=border*2
            drawPath(path,p)
            p.style=Paint.Style.FILL
        }
        p.color=color
        drawPath(path,p)
    }
    private fun Canvas.triangle(x:Float,y:Float,u:Float,v:Float,b:Float,d:Float,color:Int,border:Float=0f){
        fill(Path().apply{moveTo(x,y);lineTo(u,v);lineTo(b,d);close()},color,border)
    }
    private fun sprite(w:Int,h:Int,z:Int=3,build:Canvas.()->Unit):Bitmap{
        val bmp=Bitmap.createBitmap(w*z,h*z,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp)
        c.scale(z.toFloat(),z.toFloat());c.translate(w*.5f,h*.5f);c.build()
        return bmp
    }
    fun stamp(c:Canvas,image:Bitmap,x:Float,y:Float,w:Float){
        val h=w*image.height/image.width
        dst.set(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f)
        p.alpha=255;c.drawBitmap(image,null,dst,p)
    }
    private fun Canvas.eye(x:Float,y:Float,r:Float){
        oval(x,y,r,r*1.45f,edge)
        oval(x-r*.22f,y-r*.6f,r*.4f,r*.46f,snow)
    }
    val mice=Array(2){i->sprite(82,92,4){
        val fur=if(i==0)0xffb6a4cb.toInt() else 0xffda8a60.toInt()
        val coat=if(i==0)blue else berry
        val shade=if(i==0)sea else velvet
        val tail=Path().apply{moveTo(-7f,22f);cubicTo(-39f,36f,-37f,0f,-25f,12f)}
        p.style=Paint.Style.STROKE;p.color=edge;p.strokeWidth=4.8f;drawPath(tail,p)
        p.color=blush;p.strokeWidth=2.6f;drawPath(tail,p);p.style=Paint.Style.FILL
        for(j in -1..1 step 2){
            val s=j.toFloat()
            line(4*s,24f,8*s,35f,8f,edge)
            line(4*s,24f,8*s,35f,5f,paper)
            round(9*s,36f,6.5f,3.7f,shade)
            line(6*s,30f,9*s,29f,2f,coat)
            line(8*s,10f,21*s,2f,8f,edge)
            line(8*s,10f,21*s,2f,5f,coat)
            round(22*s,1f,4f,4.7f,paper)
            round(17*s,-20f,11.5f,12f,fur,2f)
            oval(17*s,-20f,8f,8.4f,blush)
            oval(17*s,-18f,6f,6.1f,0xfff6b5a7.toInt())
        }
        round(0f,16f,11f,13f,shade)
        oval(-1f,14f,10f,11.5f,coat)
        round(0f,16f,2.1f,2.1f,gold,.65f)
        round(0f,22f,1.7f,1.7f,gold,.65f)
        for(j in -2..2)round(j*4f,8f+2*cos(j.toFloat()),3.5f,3.5f,paper,.7f)
        round(0f,-10f,19f,17.4f,fur,1.9f)
        oval(1f,-5f,16.4f,11.3f,paper)
        for(j in -1..1 step 2){
            val s=j.toFloat()
            oval(7*s,-12f,6.5f,9f,paper)
            eye(7*s,-12f,2.65f)
            oval(13*s,-6f,3.9f,2.6f,blush)
            line(10*s,-4f,23*s,-7f,.9f,edge)
            line(10*s,-2f,22*s,0f,.9f,edge)
        }
        oval(1f,-7f,4.5f,3f,edge);oval(0f,-8f,1.2f,.7f,snow)
        fill(Path().apply{moveTo(-3f,-2f);quadTo(1f,0f,5f,-2f);quadTo(1f,5f,-3f,-2f)},blush,.9f)
        save();translate(1f,-25f);rotate(if(i==0)-15f else 15f)
        triangle(-9f,0f,0f,-15f,9f,0f,coat,1.4f)
        line(-4f,-5f,4f,-5f,2f,gold)
        round(0f,0f,10f,2.1f,shade,1f)
        round(0f,-15f,3f,3f,gold,1f)
        restore()
    }}
    val star=sprite(58,60){
        val path=Path()
        for(i in 0..9){
            val a=i*PI/5-PI/2
            val r=if(i%2==0)25f else 13f
            val x=r*cos(a).toFloat();val y=r*sin(a).toFloat()
            if(i==0)path.moveTo(x,y)else path.lineTo(x,y)
        }
        path.close()
        fill(path,honey,2f)
        save();scale(.92f,.92f);translate(0f,-1.4f);fill(path,gold);restore()
        eye(-5f,-1f,1.6f);eye(5f,-1f,1.6f)
        line(-2f,4f,0f,5f,1.5f,edge);line(0f,5f,2f,4f,1.5f,edge)
        oval(-3f,-10f,2f,2.7f,paper)
        oval(10f,3f,2.6f,1.7f,blush);oval(-10f,3f,2.6f,1.7f,blush)
    }
    val treats=Array(3){k->sprite(50,50){
        if(k==0){
            round(0f,1f,19f,19f,0xffac5132.toInt(),2f)
            oval(0f,-1f,18.5f,17f,0xffffb953.toInt())
            for(i in 0..6){
                val a=i*2*PI/7
                oval(12*cos(a).toFloat(),12*sin(a).toFloat()-2,2.7f,2.8f,0xff753627.toInt())
            }
            oval(0f,-2f,3.8f,3.8f,0xff753627.toInt())
        }else if(k==1){
            triangle(-14f,-14f,0f,0f,-20f,8f,blue,2f)
            triangle(14f,14f,0f,0f,20f,-8f,blue,2f)
            round(0f,0f,13f,13f,berry,2f)
            line(-7f,8f,3f,-10f,4f,paper);line(2f,10f,10f,-5f,3f,paper)
            oval(-6f,-7f,3f,2f,snow)
        }else{
            round(0f,1f,19f,18f,honey,2f)
            oval(0f,-2f,18f,15f,blush)
            round(0f,0f,6f,6f,edge)
            for(i in 0..9){
                val a=i*PI/5
                val x=12*cos(a).toFloat();val y=12*sin(a).toFloat()-1
                line(x-1,y-1,x+1,y+1,2f,if(i%2==0)paper else berry)
            }
        }
    }}
    val heart=sprite(34,34){
        fill(Path().apply{moveTo(0f,14f);cubicTo(-28f,-6f,-10f,-22f,0f,-8f);cubicTo(10f,-22f,28f,-6f,0f,14f)},blush,1.7f)
        oval(-7f,-7f,3f,2f,paper)
    }
    val beam=sprite(180,34){
        line(-78f,2f,78f,2f,16f,edge)
        line(-78f,2f,78f,2f,12f,0xffcf6843.toInt())
        line(-78f,-2f,78f,-2f,4f,0xffffb454.toInt())
        for(i in -3..3)oval(i*14f,3f,2f,2f,paper)
        for(i in -1..1 step 2){
            line(i*44f,-7f,i*76f,-7f,14f,edge)
            line(i*44f,-7f,i*76f,-7f,10f,if(i<0)blue else blush)
            line(i*44f,-9f,i*73f,-9f,2f,paper)
        }
    }
    val base=sprite(74,66){
        oval(0f,25f,35f,6f,0x900e0b21.toInt())
        triangle(-26f,23f,0f,-28f,26f,23f,honey,2.7f)
        triangle(-13f,21f,0f,-20f,14f,21f,berry)
        line(-26f,23f,26f,23f,5f,edge)
    }
    private val backdrop=Bitmap.createBitmap(720,914,Bitmap.Config.ARGB_8888)
    private var act=-1
    private fun build(level:Int){
        act=level
        val c=Canvas(backdrop)
        c.scale(2f,2f)
        val a=intArrayOf(0xff353675.toInt(),0xff70386a.toInt(),0xff2c5181.toInt(),0xff46316d.toInt(),0xff3a3a69.toInt(),0xff512562.toInt())[level]
        p.shader=LinearGradient(0f,0f,0f,450f,a,0xff141632.toInt(),Shader.TileMode.CLAMP)
        p.color=snow;c.drawRect(0f,0f,360f,457f,p);p.shader=null
        for(i in 0..90){
            val x=(i*211)%360f;val y=(i*79)%335f
            c.oval(x,y,1f,1.3f,0x72fff2cd)
            if(i%4==0)c.line(x,y-3,x,y+3,1.2f,0x54fff4b4)
        }
        c.oval(256f,81f,50f,50f,0x1bffe580)
        c.oval(256f,81f,36f,36f,0xffffdaa2.toInt())
        c.oval(266f,73f,32f,32f,a)
        for(i in 0..18){
            val x=i*20f;val y=367f+10*cos(i*2f)
            c.oval(x,y,14f,29f,edge)
            c.oval(x-9,y-21,6f,6f,edge)
            c.oval(x+9,y-21,6f,6f,edge)
            c.oval(x-4,y-9,1.5f,2f,0x88fffac4.toInt())
            c.oval(x+4,y-9,1.5f,2f,0x88fffac4.toInt())
        }
        for(j in 0..1){
            c.save()
            if(j==1){c.translate(360f,0f);c.scale(-1f,1f)}
            c.oval(56f,-18f,128f,78f,edge)
            c.oval(56f,-23f,128f,77f,berry)
            c.oval(57f,-32f,121f,71f,velvet)
            for(i in 0..10)c.oval(i*16f,(47-19*((i-3.5)/7).pow(2)).toFloat(),2.6f,3.2f,gold)
            c.oval(-44f,127f,65f,162f,berry)
            c.oval(-38f,109f,54f,163f,velvet)
            c.oval(-60f,323f,80f,119f,velvet)
            c.line(0f,255f,12f,261f,6f,gold)
            c.restore()
        }
        p.color=0xff893958.toInt()
        c.drawRect(0f,385f,360f,457f,p)
        c.line(0f,385f,360f,385f,4f,gold)
        for(i in 0..12)c.line(i*31f,401f,i*35f-20,456f,2f,0x4820183e)
    }
    fun stage(c:Canvas,n:Int){
        if(n!=act)build(n)
        stamp(c,backdrop,180f,298.5f,360f)
    }
    fun mouse(c:Canvas,side:Int,x:Float,y:Float,angle:Float,w:Float=51f){
        c.save();c.translate(x,y);c.rotate(angle)
        if(side>0)c.scale(-1f,1f)
        stamp(c,mice[if(side<0)0 else 1],0f,0f,w)
        c.restore()
    }
    fun seesaw(c:Canvas,x:Float,tilt:Float){
        stamp(c,base,x,469f,74f)
        c.save();c.translate(x,452f);c.rotate(-16.33f*tilt)
        stamp(c,beam,0f,0f,180f)
        c.round(0f,0f,9f,9f,gold,2f)
        c.oval(0f,0f,4f,4f,edge)
        c.restore()
    }
}
