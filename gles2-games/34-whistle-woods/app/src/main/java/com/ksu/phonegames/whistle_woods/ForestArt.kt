package com.ksu.phonegames.whistle_woods

import android.graphics.*
import kotlin.math.*

/** Miniature wooden railway, illustrated at the phone's native scale. */
internal class ForestArt {
    private val ink=0xff49372e.toInt()
    private val green=0xff286449.toInt()
    private val red=0xffd84f35.toInt()
    private val cream=0xfffff4d7.toInt()
    private val gold=0xffffca52.toInt()
    private val brown=0xff945231.toInt()
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val sky=LinearGradient(0f,0f,0f,200f,0xff81ced3.toInt(),0xffffeab3.toInt(),Shader.TileMode.CLAMP)
    private val coats=intArrayOf(0xfff5daba.toInt(),0xffed833a.toInt(),0xffbd7042.toInt())
    private val scarf=intArrayOf(red,green,0xff4886ad.toInt())
    private val tiles=Array(11){ tile(it) }
    private val square=RectF(-36f,-36f,36f,36f)
    private fun Canvas.oval(x:Int,y:Int,w:Int,h:Int,c:Int) {
        pen.color=c
        drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),pen)
    }
    private fun Canvas.rect(x:Int,y:Int,w:Int,h:Int,r:Int,c:Int){
        pen.color=c
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r.toFloat(),r.toFloat(),pen)
    }
    private fun Canvas.tri(x:Int,y:Int,w:Int,h:Int,c:Int){
        pen.color=c;path.reset()
        path.moveTo(x.toFloat(),y.toFloat())
        path.lineTo((x-w).toFloat(),(y+h).toFloat());path.lineTo((x+w).toFloat(),(y+h).toFloat())
        path.close();drawPath(path,pen)
    }
    private fun Canvas.pine(x:Int,y:Int,s:Float){
        save();translate(x.toFloat(),y.toFloat());scale(s,s)
        rect(-4,-13,8,15,2,brown)
        for(i in 0..2){
            val a=22-i*4
            val b=-34-i*13
            tri(0,b,a,25,green)
            tri(-3,b,a-4,21,if(i==2)0xff97bc53.toInt() else 0xff589649.toInt())
            oval(-3,b+20,a-5,3,0xff73a749.toInt())
        }
        restore()
    }
    private fun Canvas.puff(x:Int,y:Int,s:Float){
        save();translate(x.toFloat(),y.toFloat());scale(s,s)
        oval(0,0,43,11,cream);oval(-18,-8,16,14,cream)
        oval(5,-13,24,20,cream);oval(28,-4,13,12,cream)
        restore()
    }
    private val viewport=Rect(0,0,360,640)
    private val scenery by lazy{
        val image=Bitmap.createBitmap(720,1280,Bitmap.Config.ARGB_8888)
        Canvas(image).apply{scale(2f,2f);landscape()}
        image
    }
    fun view(c:Canvas)=c.drawBitmap(scenery,null,viewport,null)
    private fun Canvas.landscape(){
        pen.shader=sky
        drawRect(0f,0f,360f,210f,pen)
        pen.shader=null
        oval(287,66,34,34,0xffffd475.toInt())
        for(i in 0..2)puff(i*173-42,62+i*17,.6f)
        for(i in 0..3){
            val x=i*115
            val y=if(i%2==0)78 else 104
            tri(x,y,106,116,0xff72a99a.toInt());tri(x,y,27,30,cream)
        }
        oval(100,202,253,79,0xffa8bb55.toInt())
        oval(311,192,158,62,0xff77a74b.toInt())
        rect(0,189,360,453,0,0xff5e9143.toInt())
        for(x in -15..380 step 32)pine(x,182+abs(x%19),.68f+(x%5)*.07f)
        for(x in 0..360 step 347)for(i in 0..3)pine(x,263+i*61,.83f)
    }
    private fun tile(kind:Int):Bitmap{
        val bitmap=Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888)
        with(Canvas(bitmap)){
            scale(2f,2f);translate(36f,36f)
            if(kind>=7){
                drawColor(if(kind%2==0)0xff85aa47.toInt() else 0xff90b34e.toInt())
                oval(-1,16,26,11,0xff628a41.toInt())
                when(kind){
                    7->pine(-2,20,.8f)
                    8->{pine(-10,17,.66f);pine(10,24,.55f)}
                    9->{
                        rect(-4,-11,8,35,3,brown)
                        oval(-10,-5,15,15,green);oval(10,-6,14,15,green)
                        oval(0,-14,19,18,0xff4c934d.toInt())
                        oval(-6,-22,10,8,0xff8eb949.toInt())
                        for(x in -11..14 step 12)oval(x,-9,3,3,red)
                    }
                    else->{
                        oval(3,10,16,9,0xffb5bd8a.toInt());oval(-6,5,10,7,cream)
                        rect(-14,9,7,15,2,cream)
                        oval(-10,8,12,7,red);oval(-14,6,3,2,cream)
                        pine(10,8,.55f)
                    }
                }
                oval(19,23,4,4,cream);oval(19,23,2,2,gold)
                return bitmap
            }
            drawColor(ink)
            if(kind==0){
                rect(-32,-30,64,62,9,0xff805434.toInt())
                for(x in -19..20 step 13)for(y in -20..21 step 40)oval(x,y,3,3,gold)
                return bitmap
            }
            rect(-35,-35,70,70,7,0xffb1763d.toInt())
            rect(-35,-35,70,66,8,0xffffda89.toInt())
            rect(-33,-31,66,60,7,0xffefbb66.toInt())
            for(y in -24..27 step 13)rect(-29,y,56,2,1,0xffe4a95a.toInt())
            path.reset()
            when(kind){
                1->{path.moveTo(-36f,0f);path.lineTo(36f,0f)}
                2->{path.moveTo(0f,-36f);path.lineTo(0f,36f)}
                else->{
                    val x=if(kind<5)36f else -36f
                    val y=if(kind==4 || kind==5)36f else -36f
                    val a=when(kind){3->90f;4->180f;5->270f;else->0f}
                    path.arcTo(x-36,y-36,x+36,y+36,a,90f,true)
                }
            }
            pen.style=Paint.Style.STROKE
            fun stroke(w:Float,color:Int){pen.color=color;pen.strokeWidth=w;drawPath(path,pen)}
            pen.pathEffect=DashPathEffect(floatArrayOf(6f,6f),0f)
            stroke(35f,brown);pen.pathEffect=null
            stroke(24f,ink);stroke(21f,cream);stroke(16f,ink)
            pen.pathEffect=DashPathEffect(floatArrayOf(6f,6f),0f)
            stroke(12f,brown);pen.pathEffect=null
            pen.style=Paint.Style.FILL
        }
        return bitmap
    }
    fun drawTile(c:Canvas,x:Float,y:Float,kind:Int,fixed:Boolean,slot:Int){
        c.save();c.translate(x,y)
        c.drawBitmap(tiles[if(kind==Woods.TREE)7+(slot*7+slot/4)%4 else kind],null,square,null)
        if(fixed && kind!=Woods.TREE)for(s in -1..1 step 2){
            c.oval(s*27,24,4,4,ink);c.oval(s*27,23,2,2,cream)
        }
        c.restore()
    }
    fun pet(c:Canvas,x:Float,y:Float,i:Int,s:Float)=with(c){
        val color=coats[i]
        save();translate(x,y);scale(s,s)
        oval(0,15,18,6,0x55362217)
        for(d in -1..1 step 2)when(i){
            0->{oval(d*9,-17,6,15,color);oval(d*9,-18,3,10,0xffed9584.toInt())}
            1->{tri(d*13,-24,7,20,color);tri(d*13,-20,4,13,ink)}
            else->{oval(d*13,-12,8,8,color);oval(d*13,-12,5,5,ink)}
        }
        rect(-13,9,26,9,5,scarf[i])
        oval(0,-1,19,16,color)
        if(i==1)for(d in -1..1 step 2)oval(d*12,4,8,7,cream)
        oval(0,6,9,8,cream)
        for(d in -1..1 step 2){
            oval(d*8,-3,3,4,ink);oval(d*8+1,-5,1,1,cream)
            oval(d*12,4,3,2,0xffef9983.toInt())
        }
        oval(0,4,3,2,ink);oval(0,8,2,1,brown)
        restore()
    }
    fun engine(c:Canvas,x:Float,y:Float,a:Float,t:Double,s:Float)=with(c){
        save();translate(x,y);rotate(a);scale(s,s)
        oval(0,5,31,19,0x553b2f24)
        rect(-29,-13,57,28,4,ink)
        rect(-21,-15,41,29,7,red)
        rect(-3,-13,20,26,5,green)
        rect(2,-14,4,28,2,gold)
        rect(-27,-19,24,38,5,ink)
        rect(-26,-18,21,35,5,red)
        rect(-21,-13,11,25,4,0xfff07742.toInt())
        oval(15,0,10,10,gold);oval(15,0,8,8,ink)
        oval(27,0,5,6,cream)
        for(j in 0..2){
            val q=((t+j*.33)%1).toFloat()
            oval(15-(q*20).toInt(),-(q*8).toInt(),3+j,3+j,0x8affffff.toInt())
        }
        restore()
    }
    fun station(c:Canvas,x:Float,y:Float)=with(c){
        save();translate(x,y)
        rect(-13,-20,26,52,2,cream)
        rect(-9,-10,18,19,5,ink)
        rect(-15,25,30,7,2,brown)
        tri(0,-35,19,18,red)
        oval(0,-20,6,6,ink);oval(0,-20,4,4,gold)
        restore()
    }
    fun parade(c:Canvas,t:Double)=with(c){
        rect(0,205,360,38,0,brown)
        rect(0,205,360,6,1,gold)
        for(j in 0..2){
            val x=43+j*65
            pet(this,x.toFloat(),158f+2*sin(t*3+j).toFloat(),j,1.25f)
            rect(x-31,169,62,28,6,if(j==1)red else green)
            rect(x-31,170,62,5,3,gold)
        }
        rect(220,136,96,55,6,red)
        rect(231,138,30,30,4,cream)
        rect(214,126,60,13,5,ink)
        rect(270,154,59,38,8,green)
        rect(292,132,19,24,3,ink)
        rect(285,126,33,11,3,brown)
        rect(210,181,127,15,3,gold)
        for(j in 0..7){
            val x=30+40*j
            oval(x,194,15,15,ink);oval(x,194,10,10,red)
            oval(x+(5*cos(t*3)).toInt(),194+(5*sin(t*3)).toInt(),4,4,cream)
        }
        for(j in 0..2){
            val u=(t*.46+j/3.0)%1
            puff(303-(56*u).toInt(),125-(67*u).toInt(),.18f+u.toFloat()*.3f)
        }
    }
}
