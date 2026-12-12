package com.ksu.phonegames.pocket_band

import android.graphics.*
import kotlin.math.*

internal const val deep=0xff142447.toInt()
internal const val ink=0xff192e56.toInt()
internal const val tide=0xff315382.toInt()
internal const val foam=0xfffef6db.toInt()
internal const val aqua=0xff77eed2.toInt()
internal const val pink=0xffff879a.toInt()
internal const val gold=0xffffd35e.toInt()
private const val violet=0xffb59df6.toInt()
private const val sky=0xff72d4fb.toInt()
private const val papaya=0xffffae70.toInt()
private const val berry=0xffbc5477.toInt()

/** Three tiny musicians and six key shapes shared by the pads and score. */
internal class Reef {
    val colors=intArrayOf(gold,sky,pink,aqua,violet,papaya)
    val players=intArrayOf(sky,pink,violet)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private val backdrop=Bitmap.createBitmap(720,420,Bitmap.Config.ARGB_8888)
    private val field=Rect(0,0,360,210)
    private val star=Path().apply{
        for(i in 0..9){
            val r=if(i%2==0)32 else 16
            val a=PI*i/5
            if(i==0)moveTo(0f,-32f) else lineTo(sin(a).toFloat()*r,-cos(a).toFloat()*r)
        }
        close()
    }
    private val heart=Path().apply{
        moveTo(0f,29f)
        cubicTo(-64f,-11f,-18f,-46f,0f,-17f)
        cubicTo(18f,-46f,64f,-11f,0f,29f);close()
    }
    private val crescent=Path().apply{
        moveTo(7f,-30f);cubicTo(-39f,-33f,-37f,31f,0f,31f)
        cubicTo(18f,31f,29f,17f,30f,8f)
        cubicTo(3f,25f,-21f,-15f,7f,-30f);close()
    }
    private fun Canvas.d(x:Float,y:Float,r:Float,c:Int){p.color=c;drawCircle(x,y,r,p)}
    private fun Canvas.l(x:Float,y:Float,u:Float,v:Float,w:Float,c:Int){
        p.color=c;p.strokeWidth=w;drawLine(x,y,u,v,p)
    }
    private fun Canvas.oval(x:Float,y:Float,rx:Float,ry:Float,c:Int){
        p.color=c;drawOval(x-rx,y-ry,x+rx,y+ry,p)
    }
    private fun Canvas.plate(x:Float,y:Float,w:Float,h:Float,r:Float,c:Int){
        p.color=c;drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    fun shape(c:Canvas,id:Int,x:Float,y:Float,size:Float,col:Int)=with(c){
        save();translate(x,y);scale(size/32,size/32)
        p.color=col
        when(id){
            0->d(0f,0f,27f,col)
            1->drawPath(star,p)
            2->drawPath(heart,p)
            3->{rotate(45f);plate(-22f,-22f,44f,44f,4f,col)}
            4->drawPath(crescent,p)
            5->for(i in 0..5){rotate(60f);oval(0f,-15f,11f,17f,col)}
        }
        restore()
    }
    init{
        val c=Canvas(backdrop)
        with(c){
            scale(2f,2f)
            p.shader=LinearGradient(0f,12f,0f,210f,0xff219fc1.toInt(),0xff253f87.toInt(),Shader.TileMode.CLAMP)
            drawRect(0f,0f,360f,210f,p);p.shader=null
            for(k in 0..9){
                val u=15f+k*45
                l(u,-20f,u-87,222f,if(k%3==0)25f else 10f,0x154bffef)
            }
            val rng=java.util.Random(49)
            for(k in 0..170)d(rng.nextFloat()*360,rng.nextFloat()*207,.6f+rng.nextFloat(),0x67b0ffea)
            for(j in 0..25)d(j*15f,204f+rng.nextFloat()*11,20f+rng.nextFloat()*10,deep)
            for(j in 0..18){
                val x=5f+j*19
                val y=120f+rng.nextFloat()*77
                val tint=if(j%3==0)0xff206684.toInt() else 0xff244471.toInt()
                l(x,197f,x+4,y,7f,tint)
                l(x+1,y+32,x-6,y+18,6f,tint)
                l(x+3,y+18,x+12,y+6,6f,tint)
                d(x+4,y,4f,if(j%4==0)0xffc187b6.toInt() else tint)
            }
        }
    }
    fun sea(c:Canvas,t:Float)=with(c){
        drawBitmap(backdrop,null,field,p)
        for(k in 0..13){
            val x=k*27f+sin(t*2+k)*6
            val y=193f-(t*17+41*k)%123
            val r=2f+k%5
            d(x,y,r,0x77eaffff);d(x+.4f,y+.5f,r-1,0xff3179a3.toInt())
            d(x-r*.3f,y-r*.4f,1f,foam)
        }
        for(i in 0..4){
            val x=(t*14+17*i)%482-61
            val y=72f+(i%3)*12+sin(3*t+i)*1.9f
            oval(x,y,6f,3f,0x9fffe888.toInt())
            l(x-8,y-2,x-8,y+2,2f,gold)
        }
    }
    private fun Canvas.face(busy:Boolean,t:Float){
        for(k in -1..1 step 2){
            val x=k*14f
            if((t%4.6f)<.14f||busy){
                l(x-4,-1f,x,-4f,3.2f,deep);l(x,-4f,x+4,-1f,3.2f,deep)
            }else{
                oval(x,-2f,5.5f,7.4f,deep);d(x+1.5f,-4.4f,2.1f,foam)
            }
            oval(k*22f,6f,5f,3f,0x91fc6987.toInt())
        }
        if(busy){oval(0f,7f,6f,7f,deep);oval(0f,10f,4f,2f,pink)}
        else {l(-4f,4f,0f,6f,2f,deep);l(0f,6f,4f,4f,2f,deep)}
    }
    private fun Canvas.whale(t:Float,on:Boolean){
        save();translate(-27f,2f);rotate(sin(4*t)*10)
        oval(-10f,-9f,14f,6f,sky);oval(-15f,2f,11f,8f,sky);restore()
        oval(0f,0f,36f,30f,deep);oval(0f,0f,33f,27f,sky)
        oval(1f,12f,28f,14f,foam)
        for(i in -2..2)l(9f*i,14f,i*8f,20f,1.8f,0xffb3dcdf.toInt())
        plate(-15f,-33f,30f,11f,5f,deep);plate(-13f,-33f,26f,8f,4f,foam)
        l(-16f,-25f,15f,-25f,5f,deep);d(1f,-29f,3f,gold)
        face(on,t)
        for(i in 0..4){
            val x=-23f+i*11
            val y=24f+i*.8f
            plate(x-6,y,12f,19f-i*1.7f,3f,deep)
            plate(x-4,y+1,9f,15f-i*1.5f,2f,colors[i])
        }
        for(k in -1..1 step 2){
            val h=if(on)8*sin(t*19+k*2) else 0f
            l(k*31f,12f,k*18f,22f+h,3f,deep);d(k*18f,22f+h,4.5f,gold)
        }
    }
    private fun Canvas.otl(t:Float,on:Boolean){
        for(k in -1..1 step 2)for(j in -1..1){
            val y=15f*j+sin(5*t+k)*3-5
            l(k*21f,0f,k*(47f-6*abs(j)),y,10f,deep)
            l(k*21f,0f,k*(47f-6*abs(j)),y,6f,pink)
            d(k*(47f-6*abs(j)),y,6f,berry)
        }
        oval(0f,0f,36f,27f,deep);oval(0f,0f,33f,24f,pink)
        oval(0f,10f,26f,13f,0xffffd5bd.toInt())
        face(on,t)
        for(k in -1..1 step 2){
            plate(k*14f-14,24f,28f,16f,6f,deep);plate(k*14f-11,23f,22f,14f,3f,berry)
            oval(k*14f,23f,14f,6f,deep);oval(k*14f,22f,12f,4.3f,foam)
            val y=if(on)13+sin(t*24+k*2)*8 else 14f
            l(k*34f,11f,k*14f,y,4f,deep);d(k*14f,y,4f,gold)
        }
        l(-9f,-25f,-3f,-33f,3f,deep);l(1f,-25f,9f,-35f,3f,deep)
        d(9f,-35f,4f,gold);d(-3f,-33f,4f,gold)
    }
    private fun Canvas.octopus(t:Float,on:Boolean){
        for(k in -3..3){
            val y=28f+5*sin(k*1.8f+t*5)
            l(k*7f,5f,k*12f,y,15f,deep)
            l(k*7f,5f,k*12f,y,10f,violet)
            d(k*12f,y,2.5f,foam)
        }
        oval(0f,-5f,35f,30f,deep);oval(0f,-5f,32f,27f,violet)
        d(-10f,-22f,4f,0xffd8cbff.toInt());d(-19f,-17f,2.5f,foam)
        shape(this,1,21f,-24f,11f,gold)
        face(on,t)
        save();translate(4f,12f);rotate(if(on)-8f else 13f)
        l(0f,0f,29f,8f,6f,gold);l(18f,2f,18f,13f,5f,gold)
        for(k in 0..3)l(23f+k*3,5f-2*k,23f+k*3,10f+3*k,5f,gold)
        oval(34f,8f,5f,13f,gold);oval(36f,8f,3f,9f,0xffac6139.toInt());restore()
    }
    fun player(c:Canvas,index:Int,x:Float,y:Float,t:Float,on:Boolean,s:Float)=with(c){
        save();translate(x,y+sin(t*3+index)*2-if(on)4 else 0)
        scale(s,s)
        rotate(sin(t*2+index)*2)
        when(index){
            0->whale(t,on)
            1->otl(t,on)
            else->octopus(t,on)
        }
        restore()
    }
    fun pad(c:Canvas,voice:Int,n:Int,x:Float,y:Float,glow:Boolean,pressed:Boolean)=with(c){
        save();translate(x,y)
        val color=colors[n]
        if(glow)plate(-57f,-43f,114f,86f,21f,foam)
        plate(-53f,-39f,106f,78f,18f,tide)
        if(pressed)translate(0f,4f)
        when(voice){
            0->{
                plate(-51f,-38f,102f,71f,16f,color)
                l(-38f,-31f,-13f,-31f,2f,0x9effffff.toInt())
                for(j in -1..1 step 2){d(j*37f,-1f,5f,deep);d(j*37f,-2f,3f,foam)}
            }
            1->{
                plate(-47f,-8f,94f,39f,12f,deep)
                plate(-43f,-6f,86f,33f,9f,color)
                for(j in -2..2)l(j*18f,15f,j*18f,25f,3f,deep)
                oval(0f,-9f,49f,30f,deep);oval(0f,-10f,46f,27f,color)
                oval(0f,-10f,40f,24f,0x72fffce4)
            }
            2->{
                oval(0f,1f,42f,36f,deep)
                oval(0f,-2f,39f,34f,color)
                oval(0f,-1f,32f,27f,0x46fffde4)
                oval(-22f,-20f,8f,4f,foam);d(24f,16f,3f,foam)
            }
        }
        shape(this,n,0f,if(voice==1)-10f else -2f,if(pressed)16f else 20f,deep)
        restore()
    }
}
