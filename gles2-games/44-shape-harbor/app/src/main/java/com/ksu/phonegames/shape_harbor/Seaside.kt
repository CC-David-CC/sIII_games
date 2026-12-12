package com.ksu.phonegames.shape_harbor

import android.graphics.*
import kotlin.math.*

/** Toy scenery drawn into a single reusable backing when the boat arrives.
 * Moving pieces and the tugboat share the same logical art coordinates. */
internal class Seaside {
    val navy=0xff143857.toInt()
    val ivory=0xfffff7db.toInt()
    val white=0xfffffff9.toInt()
    val sun=0xffffcc4b.toInt()
    val red=0xffef544d.toInt()
    val sea=0xff1387a6.toInt()
    val mint=0xff65e1c8.toInt()
    val pink=0xffff8ca2.toInt()
    private val bark=0xff995433.toInt()
    private val pine=0xff146460.toInt()
    private val grass=0xff53bd81.toInt()
    private val purple=0xff8062bc.toInt()
    private val sky=intArrayOf(0xff4fc6e5.toInt(),0xff62d9d4.toInt(),0xfff69880.toInt(),
        0xff779eda.toInt(),0xff84d8e2.toInt(),0xff474483.toInt())
    private val haze=intArrayOf(0xfffcf4c7.toInt(),0xfffff8cc.toInt(),0xffffde9c.toInt(),
        0xffd3f9ff.toInt(),0xffffefb8.toInt(),0xffffb9a0.toInt())
    private val tint=intArrayOf(0xffffbb39.toInt(),0xffff6960.toInt(),0xff52ceb3.toInt(),
        0xff7f94ff.toInt(),0xffffcb41.toInt(),0xffff7097.toInt(),0xff55c5f1.toInt())
    private val dark=intArrayOf(0xffc97526.toInt(),0xffbf3940.toInt(),0xff148476.toInt(),
        0xff3857b9.toInt(),0xffdc7722.toInt(),0xffbd375f.toInt(),0xff2d73ad.toInt())
    private val tile=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
    private val base=Canvas(tile).apply{scale(2f,2f)}
    private val area=RectF(0f,0f,360f,640f)
    private lateinit var c:Canvas
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val path=Path()
    private val shapes=Array(7){k->
        Path().apply{
            when(k){
                0->addCircle(0f,0f,38f,Path.Direction.CW)
                1->{moveTo(0f,-40f);lineTo(42f,32f);lineTo(-42f,32f)}
                2->addRoundRect(-35f,-35f,35f,35f,8f,8f,Path.Direction.CW)
                3->{moveTo(0f,-43f);lineTo(38f,0f);lineTo(0f,43f);lineTo(-38f,0f)}
                4->for(i in 0 until 10){
                    val a=(i*PI/5-PI/2).toFloat()
                    val r=if(i%2==0)43f else 23f
                    if(i==0)moveTo(0f,-r)else lineTo(cos(a)*r,sin(a)*r)
                }
                5->{
                    moveTo(0f,38f)
                    cubicTo(-10f,32f,-46f,8f,-40f,-16f)
                    cubicTo(-35f,-39f,-10f,-37f,0f,-20f)
                    cubicTo(10f,-37f,35f,-39f,40f,-16f)
                    cubicTo(46f,8f,10f,32f,0f,38f)
                }
                6->{
                    moveTo(-35f,36f);lineTo(-35f,-2f)
                    cubicTo(-35f,-48f,35f,-48f,35f,-2f)
                    lineTo(35f,36f)
                }
            }
            close()
        }
    }
    private var cached=-1
    private fun circle(x:Int,y:Int,r:Int,color:Int){
        p.color=color;c.drawCircle(x.toFloat(),y.toFloat(),r.toFloat(),p)
    }
    private fun oval(x:Int,y:Int,w:Int,h:Int,color:Int){
        p.color=color;c.drawOval((x-w).toFloat(),(y-h).toFloat(),x+w.toFloat(),y+h.toFloat(),p)
    }
    private fun rect(x:Int,y:Int,w:Int,h:Int,color:Int,r:Int=0){
        p.color=color;c.drawRoundRect(x.toFloat(),y.toFloat(),x+w.toFloat(),y+h.toFloat(),r.toFloat(),r.toFloat(),p)
    }
    private fun line(x:Int,y:Int,x2:Int,y2:Int,w:Int,color:Int){
        p.strokeWidth=w.toFloat();p.color=color
        c.drawLine(x.toFloat(),y.toFloat(),x2.toFloat(),y2.toFloat(),p)
    }
    private fun poly(color:Int,vararg xy:Int){
        path.rewind()
        path.moveTo(xy[0].toFloat(),xy[1].toFloat())
        for(i in 2 until xy.size step 2)path.lineTo(xy[i].toFloat(),xy[i+1].toFloat())
        path.close();p.color=color;c.drawPath(path,p)
    }
    private fun cloud(x:Int,y:Int){
        circle(x,y,20,0xbffefff2.toInt())
        circle(x+24,y+4,15,0x9afffff2.toInt())
        rect(x-33,y+4,83,12,0xfffef7ec.toInt(),6)
    }
    private fun fir(x:Int,y:Int,s:Int){
        rect(x-3,y-18,6,20,bark)
        for(i in 0..2)poly(if(i==1)pine else grass,x-s+i*3,y-13-i*14,x,y-53-i*14,x+s-i*3,y-13-i*14)
    }
    private fun house(x:Int,y:Int,r:Int,color:Int){
        rect(x-r,y-25,2*r,35,ivory,3)
        poly(color,x-r-4,y-23,x,y-41,x+r+4,y-23)
        rect(x-5,y-9,10,19,bark,3)
        circle(x,y-19,4,sea)
    }
    private fun kiosk(x:Int,y:Int){
        line(x,y,x,y-56,4,bark)
        for(i in -2..2){
            c.save()
            c.rotate(i*32f,x.toFloat(),y-56f)
            oval(x,y-74,9,25,if(i%2==0)grass else pine)
            c.restore()
        }
        circle(x-5,y-55,6,bark);circle(x+6,y-53,7,bark)
    }
    private fun baseIsland(h:Harbor){
        val k=h.island()
        p.alpha=255
        p.shader=LinearGradient(0f,0f,0f,342f,sky[k],haze[k],Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,360f,341f,p);p.shader=null
        val sx=if(k==1 || k==3)173 else 247
        val sy=if(k==3)86 else 109
        if(k==5){
            for(i in 0..71)circle(i*89%360,12+i*37%180,if(i%3==0)2 else 1,ivory)
            circle(179,107,31,ivory);circle(188,95,28,0xff8b6da0.toInt())
        }else if(k!=0 || h.count()<3){
            circle(sx,sy,41,0x40fffacc);circle(sx,sy,32,0xffffe88d.toInt())
        }
        cloud(19,108);cloud(320,185)
        for(i in 0..6){
            val x=i*70-30
            val y=246+(i*113)%38
            poly(0x33357986,x-86,327,x,y-33,x+99,327)
            if(k==3)poly(white,x-23,y-4,x,y-33,x+26,y-4,x+8,y-10,x-3,y-2)
        }
        p.alpha=255
        p.shader=LinearGradient(0f,302f,0f,640f,0xff5cded1.toInt(),0xff066494.toInt(),Shader.TileMode.CLAMP)
        c.drawRect(0f,300f,360f,640f,p);p.shader=null
        for(i in 0..47)rect((i*199%394)-24,303+i*47%318,9+31*i%25,3,0x40eafff8,2)
        oval(180,353,174,27,0x28205d65)
        oval(180,343,173,21,0xffb5643e.toInt())
        oval(180,335,174,22,0xffedaa56.toInt())
        oval(180,327,170,23,if(k==3)white else if(k==1)sun else grass)
        for(i in 0..23)circle(17+i*14,313+(i*53)%16,5+i%6,if(k==3)white else if(i%2==0)grass else pine)
        island(k,h.count())
        for(i in 0..14){
            val x=21+i*23
            val y=338+i*17%8
            oval(x,y,4+i%3,2,if(i%3==0)white else 0x5f855532)
        }
    }
    private fun island(k:Int,n:Int){
        when(k){
            0->{
                house(238,312,26,red);house(285,311,16,sun)
                fir(194,321,19);fir(321,323,22)
                poly(ivory,47,329,75,174,145,174,173,329)
                poly(0x1b784028,134,174,145,174,173,329,143,329)
                poly(red,71,197,149,197,153,218,67,218)
                rect(59,306,102,20,red,4)
                rect(63,165,94,20,navy,5)
                for(i in 0..6)rect(67+i*13,146,3,27,navy)
                rect(50,178,120,10,bark,5)
                line(107,119,107,77,4,bark)
                poly(red,108,75,146,83,108,96)
                if(n==3){
                    line(258,169,244,228,2,ivory);line(244,228,265,261,2,ivory)
                    for(i in 0..2)poly(if(i%2==0)red else sea,236+i*5,220+i*14,258+i*5,232+i*14,258+i*5,220+i*14,236+i*5,232+i*14)
                }
            }
            1->{
                kiosk(36,305);kiosk(303,301);kiosk(218,309)
                rect(41,190,119,139,0xffff994b.toInt(),9)
                for(i in 0..8)rect(46+i*13,206,3,122,0x396c391e)
                poly(red,24,202,97,131,178,202)
                for(i in 0..9)rect(24+i*15,186,16,24,if(i%2==0)red else ivory,8)
                circle(101,171,11,navy);circle(101,171,7,mint)
                line(241,143,258,227,2,ivory)
                if(n<3)house(262,308,25,sea)
                else rect(251,286,18,45,bark,3)
            }
            2->{
                fir(330,325,19);fir(303,321,21)
                rect(19,327,320,7,navy,3)
                rect(45,149,95,111,red,10)
                rect(30,182,122,14,navy,6)
                rect(60,203,65,44,mint,8);rect(89,203,6,44,navy)
                rect(141,212,161,71,sea,17)
                rect(214,166,33,58,navy,4);rect(205,161,52,20,bark,7)
                rect(33,263,286,38,navy,8)
                rect(161,273,29,15,sun,4)
                circle(271,235,15,sun);circle(271,235,10,ivory)
                if(n==2){rect(35,135,114,42,navy,12);rect(68,133,46,27,sun,6)}
            }
            3->{
                oval(207,318,118,109,0xffb7e2f9.toInt())
                oval(209,305,109,110,white)
                rect(100,244,218,6,0xffbbe2ed.toInt(),4)
                rect(99,284,225,6,0xffbbe2ed.toInt(),4)
                for(i in 0..3)rect(122+i*57,247,5,42,0xffbbe2ed.toInt())
                rect(169,206,5,39,0xffbbe2ed.toInt());rect(247,206,5,39,0xffbbe2ed.toInt())
                oval(208,324,125,15,white)
                oval(77,272,54,57,navy);circle(77,220,35,navy)
                for(i in -1..1 step 2){
                    circle(77+i*12,218,15,white);circle(77+i*12,219,5,navy)
                    oval(77+i*24,326,17,7,sun)
                }
                poly(sun,64,226,90,226,77,236)
                if(n==2)oval(77,274,33,37,ivory)
            }
            4->{
                house(300,309,24,red);fir(317,316,18)
                poly(ivory,40,328,80,150,134,150,175,328)
                poly(red,45,190,107,130,170,190)
                line(260,240,260,326,9,pine)
                oval(237,302,23,9,pine);oval(279,314,20,8,pine)
                for(i in 0..11){
                    c.save();c.rotate(i*30f,260f,241f)
                    oval(260,192,12,19,if(i%2==0)sun else 0xffff9033.toInt());c.restore()
                }
                if(n==2)circle(260,241,39,bark)
            }
            else->{
                rect(45,218,271,114,purple,7)
                for(i in 0..9)rect(61+i*25,202,17,25,purple,3)
                for(x in intArrayOf(76,284)){
                    rect(x-40,163,80,166,pink,8)
                    for(i in 0..2)rect(x-36,222+i*33,72,5,0x44ffffff)
                    rect(x-11,243,22,44,navy,10)
                    rect(x-7,247,14,36,sun,9)
                    line(x,162,x,82,4,ivory)
                    poly(sun,x,80,x+39,90,x,104)
                }
                if(n==2){rect(151,236,58,92,navy,29);rect(147,296,67,41,bark,7)}
            }
        }
    }
    fun world(canvas:Canvas,h:Harbor,t:Float){
        if(cached!=h.stage){
            c=base
            baseIsland(h)
            cached=h.stage
        }
        c=canvas
        p.alpha=255
        c.drawBitmap(tile,null,area,p)
        if(h.island()==4){
            c.save();c.translate(107f,151f);c.rotate(t*16)
            repeat(4){
                rect(-4,-93,9,94,bark,3)
                rect(2,-92,22,48,ivory,2)
                for(i in 0..3)rect(2,-88+i*12,22,3,bark,1)
                c.rotate(90f)
            }
            c.restore()
        }
        if(h.island()==2)for(i in 0..3){
            val f=(t*.46f+i*.25f)%1
            circle((230+48*f).toInt(),(144-61*f).toInt(),(10+f*14).toInt(),0x92fff9ec.toInt())
        }
        if(h.island()!=5)for(i in 0..1){
            val x=((t*13+i*177)%400-20).toInt()
            val y=77+i*32
            val dy=(5*sin(5*t+i)).toInt()
            line(x-7,y-dy,x,y,2,navy);line(x,y,x+7,y-dy,2,navy)
        }
        for(i in 0..12){
            val x=(i*171+11*sin(t+i)).toInt()%361
            val y=373+i*31%221
            oval(x,y,7+i%5,2,0x9adefffb.toInt())
        }
    }
    private fun outline(kind:Int,color:Int,width:Float){
        p.style=Paint.Style.FILL_AND_STROKE;p.strokeWidth=width;p.color=color
        c.drawPath(shapes[kind],p)
        p.style=Paint.Style.FILL
    }
    fun block(kind:Int,x:Float,y:Float,scale:Float,hole:Boolean,shine:Boolean=false){
        c.save();c.translate(x,y);c.scale(scale,scale)
        if(hole){
            outline(kind,bark,17f)
            outline(kind,if(shine)sun else ivory,12f)
            outline(kind,navy,5f)
            c.translate(0f,4f)
            outline(kind,0xff315374.toInt(),1f)
            if(shine){
                circle(-7,4,3,ivory);circle(7,4,3,ivory)
                line(-4,13,4,13,2,sun)
            }
        }else{
            c.translate(0f,5f)
            outline(kind,navy,10f)
            outline(kind,dark[kind],6f)
            c.translate(0f,-7f)
            outline(kind,if(shine)white else navy,9f)
            outline(kind,tint[kind],4f)
            val y0=if(kind==1)10 else 1
            rect(-8,-15+y0,15,4,0x80ffffff.toInt(),2)
            for(i in -1..1 step 2){
                circle(i*10,y0,4,navy);circle(i*10+1,y0-1,1,white)
                oval(i*16,y0+8,4,2,0x77be394b)
            }
            p.style=Paint.Style.STROKE;p.color=navy;p.strokeWidth=2.8f
            c.drawArc(-6f,y0+1f,6f,y0+12f,10f,160f,false,p)
            p.style=Paint.Style.FILL
        }
        c.restore()
    }
    fun tug(h:Harbor,t:Float,shift:Float,held:Int,pick:Int,tip:Int){
        val bob=sin(t*2f)*2f
        c.save();c.translate(shift,bob)
        // Foamy wake, striped stack and flag
        for(i in 0..19)circle(i*19,590+(5*sin(t*3+i)).toInt(),9+i%8,0xc9eefffa.toInt())
        rect(244,380,33,88,navy,8);rect(245,395,31,21,red);rect(237,375,47,13,navy,5)
        for(i in 0..2){
            val f=(t*.51f+.333f*i)%1
            circle((260+41*f).toInt(),(362-31*f).toInt(),(5+f*8).toInt(),0xaffffdf3.toInt())
        }
        line(49,449,49,368,4,bark)
        poly(red,49,368,11,374+(3*sin(t*4)).toInt(),49,389)
        rect(93,407,126,53,navy,9);rect(97,410,118,46,ivory,6)
        for(i in 0..2)rect(102+i*38,417,31,27,mint,5)
        // A sea otter with a soft cap, whiskers and a real wheel
        c.save();c.translate(146f,407f+sin(3*t)*2)
        for(i in -1..1 step 2){circle(i*30,-18,12,bark);circle(i*30,-18,7,pink)}
        oval(0,0,39,33,0xffbd7246.toInt())
        oval(0,11,28,18,0xffffd29b.toInt())
        for(i in -1..1 step 2){
            oval(i*16,-2,4,if(t%4.4f<.15f)1 else 6,navy)
            line(i*20,8,i*43,5,2,ivory);line(i*19,12,i*43,15,2,ivory)
            oval(i*18,33,10,8,bark)
        }
        oval(0,6,7,5,navy)
        line(0,9,0,15,2,bark);line(-4,16,4,16,2,bark)
        oval(0,-30,29,12,ivory)
        rect(-27,-30,54,13,navy,6);circle(0,-27,6,sun)
        circle(0,40,18,bark);circle(0,40,13,ivory)
        c.rotate(sin(t)*26f,0f,40f)
        repeat(4){line(0,40,0,22,4,bark);c.rotate(90f,0f,40f)}
        circle(0,40,5,sun);c.restore()
        // Painted mahogany deck with a red gunwale
        poly(navy,5,460,355,460,332,567,302,599,58,599,28,567)
        poly(red,12,467,348,467,325,566,300,593,60,593,35,566)
        poly(ivory,34,554,326,554,321,569,39,569)
        rect(9,444,342,129,0xff743c30.toInt(),23)
        rect(13,447,334,118,0xffffb061.toInt(),22)
        rect(17,453,326,109,0xffd07d43.toInt(),16)
        for(i in 0..2)rect(21,481+i*31,318,2,0xffad5a39.toInt())
        if(!h.done())for(i in 0 until h.count()){
            val x=h.deckX(i)
            oval(x,512,46,45,0xff874934.toInt())
            if(h.filled(h.socket(i))){
                circle(x,512,20,ivory);circle(x,512,13,sea)
                for(j in -1..1 step 2){rect(x+15*j-4,509,8,6,red);rect(x-3,509+j*15,6,7,red)}
            }else if(held!=i){
                val selected=i==pick || i==tip
                val y=if(selected)501f+sin(5*t)*3 else 510f
                block(h.piece(h.socket(i)),x.toFloat(),y,if(selected)1.07f else 1f,false,selected)
            }
        }
        for(i in 0..6)circle(90+i*30,583,4,ivory)
        c.restore()
    }
}
