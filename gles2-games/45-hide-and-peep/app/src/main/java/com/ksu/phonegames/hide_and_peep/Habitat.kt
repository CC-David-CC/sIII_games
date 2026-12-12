package com.ksu.phonegames.hide_and_peep

import android.graphics.*
import kotlin.math.*

/** Layered storybook scenery. A single cached panorama sits behind the puppets. */
internal class Habitat{
    val ink=0xff273352.toInt()
    val milk=0xfffff5d8.toInt()
    val gold=0xffffce51.toInt()
    val mint=0xff93efbf.toInt()
    val white=0xfffffdf4.toInt()
    val blush=0xfff78e92.toInt()
    private val red=0xffe45746.toInt()
    private val umber=0xff8a4735.toInt()
    private val moss=0xff216758.toInt()
    private val spring=0xff66b45e.toInt()
    private val amber=0xffffad40.toInt()
    private val sky=intArrayOf(0xff66cece.toInt(),0xff669bd5.toInt(),0xff3a367b.toInt(),0xffff9983.toInt())
    private val skyEnd=intArrayOf(0xfff8ecaf.toInt(),0xfffff3bd.toInt(),0xffa783c0.toInt(),0xffffe5a3.toInt())
    private val turf=intArrayOf(0xff92cd63.toInt(),0xff5bcfc1.toInt(),0xff477484.toInt(),0xffb4bc64.toInt())
    private val deep=intArrayOf(0xff337c54.toInt(),0xff227895.toInt(),0xff212f53.toInt(),0xff547244.toInt())
    private val fur=intArrayOf(white,0xffe99b49.toInt(),white,0xffffd951.toInt(),
        0xff178e87.toInt(),0xff89d657.toInt(),0xff7dd978.toInt(),0xff59b5e2.toInt(),
        0xffaf795d.toInt(),0xffaba2da.toInt(),0xfff97936.toInt(),0xffb3c2d9.toInt())
    private val coat=intArrayOf(ink,umber,0xff726078.toInt(),amber,
        0xff9b5434.toInt(),0xff3d975f.toInt(),0xff1f7760.toInt(),0xff355a98.toInt(),
        0xff694063.toInt(),0xff6f5ca3.toInt(),0xffb83c2c.toInt(),0xff707eab.toInt())
    private lateinit var c:Canvas
    private val sheet=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
    private val forest=Canvas(sheet).apply{scale(2f,2f)}
    private val area=RectF(0f,0f,360f,640f)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val path=Path()
    private var cached=-1
    private var clock=0f
    private fun disk(x:Int,y:Int,r:Int,color:Int){
        p.color=color;c.drawCircle(x.toFloat(),y.toFloat(),r.toFloat(),p)
    }
    private fun oval(x:Int,y:Int,w:Int,h:Int,color:Int){
        p.color=color;c.drawOval(x-w.toFloat(),y-h.toFloat(),x+w.toFloat(),y+h.toFloat(),p)
    }
    private fun slab(x:Int,y:Int,w:Int,h:Int,color:Int,r:Int=0){
        p.color=color;c.drawRoundRect(x.toFloat(),y.toFloat(),x+w.toFloat(),y+h.toFloat(),r.toFloat(),r.toFloat(),p)
    }
    private fun line(x:Int,y:Int,x2:Int,y2:Int,w:Int,color:Int){
        p.strokeWidth=w.toFloat();p.color=color
        c.drawLine(x.toFloat(),y.toFloat(),x2.toFloat(),y2.toFloat(),p)
    }
    private fun arc(x:Int,y:Int,w:Int,h:Int,a:Int,b:Int,weight:Int,color:Int){
        p.style=Paint.Style.STROKE;p.strokeWidth=weight.toFloat();p.color=color
        c.drawArc(x-w.toFloat(),y-h.toFloat(),x+w.toFloat(),y+h.toFloat(),a.toFloat(),b.toFloat(),false,p)
        p.style=Paint.Style.FILL
    }
    private fun tri(x:Int,y:Int,w:Int,h:Int,color:Int){
        p.color=color
        path.rewind();path.moveTo(x.toFloat(),y.toFloat())
        path.lineTo(x-w.toFloat(),y+h.toFloat());path.lineTo(x+w.toFloat(),y+h.toFloat())
        path.close();c.drawPath(path,p)
    }
    private fun leaf(x:Int,y:Int,degrees:Int,color:Int,size:Int=14){
        c.save();c.translate(x.toFloat(),y.toFloat());c.rotate(degrees.toFloat())
        oval(0,-size,size*2/5,size,color)
        line(0,0,0,-size,2,0x47ffffff)
        c.restore()
    }
    private fun flower(x:Int,y:Int,r:Int,hue:Int){
        for(i in 0..4){
            val a=i*2*PI/5
            disk(x+(cos(a)*r*1.4).roundToInt(),y+(sin(a)*r*1.4).roundToInt(),r,hue)
        }
        disk(x,y,r,gold)
    }
    private fun fir(x:Int,y:Int,h:Int){
        slab(x-4,y-h,8,h,umber)
        for(i in 0..2)tri(x,y-h-i*16,h/2-i*3,h-12,if(i==1)moss else deep[2])
    }
    private fun farm(){
        for(x in intArrayOf(22,56,302,345)){
            slab(x-4,140,8,72,umber)
            oval(x,132,28,57,if(x%2==0)moss else spring)
            oval(x-8,128,16,41,0x2667e875)
            disk(x+8,149,4,red);disk(x-9,108,5,red)
        }
        slab(137,110,86,82,red,3)
        for(i in 0..6)slab(139+i*13,124,4,65,0x44ffdf93)
        tri(180,74,57,51,umber)
        tri(180,85,43,38,red)
        slab(162,137,36,55,umber,2)
        line(164,142,194,183,4,ivory);line(164,183,194,142,4,ivory)
        disk(180,113,9,milk);disk(180,113,6,ink)
        for(i in 0..12)slab(i*30-5,188,9,48,milk,4)
        slab(0,202,360,9,milk)
    }
    private val ivory get()=milk
    private fun landscape(k:Int){
        p.alpha=255
        p.shader=LinearGradient(0f,0f,0f,222f,sky[k],skyEnd[k],Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,247f,p);p.shader=null
        disk(249,111,42,0x4afef7d1);disk(249,111,30,if(k==2)white else gold)
        if(k==2){
            for(i in 1..93)disk(i*97%360,i*61%200,if(i%3==0)1 else 2,0xb7ffe5a3.toInt())
            for(i in 0..9)fir(i*45-19,234,60+i*59%65)
        }else{
            for(i in 0..2){
                val x=37+i*142
                val y=102+25*(i%2)
                disk(x,y,19,ivory);disk(x+26,y+2,15,ivory)
                slab(x-29,y+1,83,13,ivory,7)
            }
            for(i in 0..3)oval(i*127-25,243,142,67+i%2*29,if(i%2==0)0xff509776.toInt() else spring)
        }
        if(k==0)farm()
        if(k==3){
            for(i in 0..13){
                val x=i*27
                val y=(70+33*sin(x/360.0*PI)).toInt()
                line(x,y,x+27,(70+33*sin((x+27)/360.0*PI)).toInt(),3,milk)
                tri(x,y+24,10,-23,when(i%3){0->red;1->milk;else->gold})
            }
        }
        p.alpha=255
        p.shader=LinearGradient(0f,210f,0f,640f,turf[k],deep[k],Shader.TileMode.CLAMP)
        c.drawRect(0f,221f,360f,640f,p);p.shader=null
        for(i in 0..56){
            val x=(i*131)%359
            val y=227+(i*89)%388
            if(k==1){
                slab(x,y,7+i%7*3,3,0x51e9fff6,2)
                if(i%6==0)oval(x,y,32,9,moss)
            }else{
                line(x,y,x-3,y-5,2,0x600c5b51);line(x,y,x+4,y-6,2,0x600c5b51)
                if(i%4==0)flower(x,y,3,if(i%3==0)white else blush)
            }
        }
        if(k==1){
            for(i in 0..15){
                val x=if(i<8)i*6 else 353-i%8*6
                val y=126+i*71%70
                line(x,y,x,244,4,moss);slab(x-5,y-31,10,38,umber,6)
            }
        }
        for(i in 0..3){
            val x=90+180*(i%2)
            val y=236+188*(i/2)
            oval(x,y+74,83,19,0x37203442)
            for(j in 0..7){
                val dir=if(j%2==0)-1 else 1
                leaf(x+dir*(39+j*2),y+62,dir*(9+j*6),if(j%3==0)spring else moss,29+j)
            }
        }
        for(i in 0..19)leaf(i*21-17,640,33-(i*43%67),if(i%3==0)moss else deep[k],29+i*53%35)
    }
    fun world(canvas:Canvas,k:Int,t:Float){
        if(cached!=k){c=forest;landscape(k);cached=k}
        c=canvas;clock=t
        p.alpha=255;c.drawBitmap(sheet,null,area,p)
        if(k==2)for(i in 0..26){
            val f=i+clock*.93f
            val x=(i*43%360+sin(f)*7).toInt()
            val y=(110+i*73%400+cos(f)*11).toInt()
            disk(x,y,5,0x43ffe561);disk(x,y,2,ivory)
        }else{
            for(i in 0..3){
                val f=i*41+clock*1.3f
                val x=(i*119%340+sin(f)*15).toInt()
                val y=(125+i*79%382+cos(f)*17).toInt()
                val w=2+(abs(sin(f*7))*4).toInt()
                for(d in -1..1 step 2)oval(x+d*w,y-4,w,6,if(i%2==0)blush else gold)
                line(x,y-6,x,y+3,2,ink)
            }
        }
    }
    private fun eyes(x:Int,y:Int,spacing:Int,blink:Boolean,size:Int=8){
        for(side in -1..1 step 2){
            val a=x+spacing*side
            if(blink)arc(a,y+2,size,4,200,140,4,ink)
            else{
                oval(a,y,size,size+2,ink)
                disk(a-2,y-3,max(2,size/3),white)
                if(size>6)disk(a+3,y+3,1,white)
            }
        }
    }
    private fun songMouth(x:Int,y:Int,open:Int){
        if(open<=1)arc(x,y-1,8,6,16,148,3,ink)
        else{
            oval(x,y+2,9,open,ink)
            oval(x,y+open/2+3,5,open/3+1,blush)
        }
    }
    private fun ear(dir:Int,color:Int,inside:Int){
        c.save();c.scale(dir.toFloat(),1f)
        tri(43,-57,20,49,color);tri(43,-47,11,31,inside)
        c.restore()
    }
    private fun head(a:Int,open:Int,blink:Boolean){
        val f=fur[a];val shade=coat[a]
        when(a){
            0->{
                for(d in -1..1 step 2){
                    oval(d*43,-20,18,11,shade)
                    oval(d*45,-21,9,5,blush)
                    tri(31*d,-49,10,26,amber)
                }
                oval(0,0,48,41,white)
                oval(-20,-11,20,23,0xff795b56.toInt())
                oval(-20,-5,12,14,white)
                eyes(0,-6,20,blink)
                oval(0,17,33,17,0xffffb29d.toInt())
                for(d in -1..1 step 2)oval(d*14,13,3,4,umber)
                songMouth(0,20,open)
            }
            1->{
                oval(0,0,45,43,f)
                for(d in -1..1 step 2){
                    c.save();c.rotate(d*(-17f-open*2),d*38f,-24f)
                    oval(d*45,0,15,35,shade);c.restore()
                }
                oval(0,-5,10,36,milk)
                oval(0,15,27,19,milk)
                eyes(0,-6,18,blink)
                oval(0,7,10,7,ink)
                songMouth(0,21,open)
            }
            2->{
                for(i in 0..11)disk((cos(i*PI/6)*38).toInt(),(sin(i*PI/6)*33).toInt(),16,white)
                for(d in -1..1 step 2)oval(44*d,-7,16,9,shade)
                oval(0,3,37,33,shade)
                for(i in 0..3)disk(-23+i*15,-26,12,milk)
                for(d in -1..1 step 2)disk(d*17,0,10,white)
                eyes(0,0,17,blink,6)
                tri(0,12,6,-5,ink);songMouth(0,18,open)
            }
            3,4,7->{
                for(i in -1..1)leaf(i*5,-31,i*23,if(a==3)amber else shade,11)
                oval(0,0,47,40,f)
                if(a==7){
                    oval(-18,4,25,23,white);oval(18,4,25,23,white)
                }
                if(a==4)arc(0,3,43,34,221,88,5,0xff6ac872.toInt())
                eyes(0,-3,19,blink,if(a==3)7 else 8)
                for(d in -1..1 step 2)oval(32*d,10,7,4,blush)
                val w=if(a==4)27 else 15
                oval(0,15+open/2,w,8+open/2,if(open>2)umber else red)
                oval(0,17+open,w-3,5,red)
                oval(0,11,w,8,if(a==3)0xffff843b.toInt() else amber)
                for(d in -1..1 step 2)disk(d*5,9,1,umber)
            }
            5->{
                oval(0,3,52,35,f)
                for(d in -1..1 step 2){
                    disk(26*d,-19,21,f)
                    disk(26*d,-19,15,white)
                    oval(37*d,8,7,4,blush)
                }
                eyes(0,-19,26,blink,8)
                oval(0,25,25+open,13+open,0xffe0f291.toInt())
                if(open>1)songMouth(0,14,open)
                else arc(0,3,26,14,20,140,3,ink)
                for(d in -1..1 step 2)disk(6*d,-4,2,shade)
            }
            6->{
                for(d in -1..1 step 2){
                    arc(33*d,-38,17,20,if(d==1)180 else 270,90,3,ink)
                    disk(33*d,-58,5,shade)
                }
                oval(0,0,45,36,f)
                for(d in -1..1 step 2)oval(19*d,-6,15,20,milk)
                eyes(0,-6,18,blink)
                songMouth(0,17,open)
            }
            8->{
                for(d in -1..1 step 2)ear(d,shade,f)
                oval(0,0,52,45,f)
                for(d in -1..1 step 2){
                    disk(d*22,-2,24,shade);disk(d*22,-2,21,milk)
                    arc(d*22,-3,15,15,204,131,3,gold)
                }
                eyes(0,-2,22,blink,13)
                tri(0,26+open,10,-18-open,if(open>2)red else amber)
            }
            9,10->{
                for(d in -1..1 step 2)ear(d,if(a==9)shade else ink,blush)
                oval(0,0,49,39,f)
                if(a==9)for(i in -1..1)slab(i*11-3,-37,6,16-abs(i)*4,shade,4)
                for(d in -1..1 step 2){
                    oval(22*d,16,24,15,white)
                    if(a==9){
                        line(26*d,12,54*d,9,2,ink);line(27*d,19,53*d,24,2,ink)
                    }else{
                        line(33*d,8,49*d,5,5,white);line(33*d,16,48*d,15,5,white)
                    }
                }
                oval(0,20,21,16,white)
                eyes(0,-5,20,blink,7)
                tri(0,14,8,-8,ink);songMouth(0,20,open)
            }
            else->{
                for(d in -1..1 step 2){
                    disk(37*d,-26,25,f);disk(37*d,-26,17,blush)
                }
                oval(0,0,43,39,f)
                oval(0,15,25,18,white)
                eyes(0,-5,16,blink)
                for(d in -1..1 step 2)line(21*d,12,47*d,9,2,ink)
                oval(0,8,7,5,blush);songMouth(0,20,open)
            }
        }
    }
    fun portrait(a:Int,x:Float,y:Float,scale:Float){
        c.save();c.translate(x,y);c.scale(scale,scale)
        head(a,0,false);c.restore()
    }
    fun puppet(k:Int,slot:Int,a:Int,rise:Float,song:Float,highlight:Boolean){
        val x=90+180*(slot%2)
        val y=236+188*(slot/2)
        val f=clock*2.3f+1.65f*slot
        val fidget=sin(f)
        val open=(10*song*abs(sin(16*clock))).toInt()
        c.save();c.translate(x.toFloat(),y.toFloat())
        if(highlight){
            oval(0,0,78,76,0x65fff58a)
            for(i in 0..11){
                val a0=i*PI/6+clock
                disk((cos(a0)*74).toInt(),(sin(a0)*72).toInt(),4,white)
            }
        }
        // Reveal from behind foliage, with a spring on song onset.
        c.save();c.clipRect(-89f,-92f,89f,55f)
        c.translate(0f,43f-55*rise+fidget*3f-song*8f)
        c.rotate(fidget*4+sin(clock*17)*song*6)
        val color=fur[a]
        val shade=coat[a]
        if(a==1 || a==9 || a==10){
            c.save();c.rotate(fidget*13,30f,48f)
            oval(41,44,17,36,color)
            oval(42,24,15,14,if(a==10)white else shade)
            c.restore()
        }
        oval(0,50,39,42,if(a==2)milk else if(a==4)shade else color)
        oval(0,55,25,29,if(a==5 || a==6)0xffdeef98.toInt() else milk)
        for(d in -1..1 step 2){
            c.save();c.rotate(d*(16f+song*45),d*32f,29f)
            oval(37*d,42,13,23,if(a==2)white else shade);c.restore()
        }
        if(a==0 || a==1 || a==9){
            line(-24,35,24,35,8,red);disk(0,44,7,gold)
        }
        if(a==8)for(i in -1..1)tri(i*12,57,6,-9,shade)
        head(a,open,f%4.3f<.13f && song<.1f)
        c.restore()
        if(k==1){
            oval(0,61,77,20,moss)
            oval(0,54,72,16,spring)
            for(i in 0..3)arc(0,65+i*6,66+i*4,10,12,155,2,0x8eeaffff.toInt())
            flower(48,56,6,blush)
        }else{
            val dark=if(k==2)0xff233c58.toInt() else moss
            val light=if(k==2)0xff417874.toInt() else 0xff4eaa5f.toInt()
            oval(0,61,74,19,dark)
            for(i in 0..4){
                disk(i*27-54,58-(i%2)*5,19,dark)
                disk(i*27-54,56-(i%2)*6,16,light)
            }
            for(i in -1..1 step 2)leaf(49*i,63,i*48,light,17)
            flower(42,57,5,if(slot%2==0)blush else milk)
            flower(58,60,3,white)
        }
        if(song>.1f){
            for(i in 0..1){
                val xx=if(i==0)-64 else 59
                val yy=(-69+24*song-12*i).toInt()
                oval(xx,yy,6,4,gold)
                line(xx+4,yy,xx+4,yy-15,3,gold)
                line(xx+4,yy-15,xx+11,yy-12,3,gold)
            }
        }
        c.restore()
    }
}
