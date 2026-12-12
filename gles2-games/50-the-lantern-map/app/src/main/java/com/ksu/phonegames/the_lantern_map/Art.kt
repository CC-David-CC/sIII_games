package com.ksu.phonegames.the_lantern_map

import android.graphics.*
import kotlin.math.*

/** Paper cutouts, drawn in points. Paths reuse one buffer and the landscape is baked once per spread. */
internal class Art {
    val night=0x16243f
    val cream=0xffedc8
    val gold=0xffbf42
    val ink=0x452e42
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {strokeCap=Paint.Cap.ROUND}
    private val path=Path()
    private val backdrop=Bitmap.createBitmap(720,1280,Bitmap.Config.RGB_565)
    private var scene=-3
    lateinit var c: Canvas

    private fun paint(color:Int,alpha:Int=255):Paint {
        p.color=color or -0x1000000
        p.alpha=alpha
        return p
    }
    fun oval(x:Int,y:Int,w:Int,h:Int,color:Int,a:Int=255) =
        c.drawOval((x-w).toFloat(),(y-h).toFloat(),(x+w).toFloat(),(y+h).toFloat(),paint(color,a))
    fun dot(x:Int,y:Int,r:Int,color:Int,a:Int=255)=oval(x,y,r,r,color,a)
    fun bar(x:Int,y:Int,u:Int,v:Int,weight:Int,color:Int) {
        p.strokeWidth=weight.toFloat()
        c.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),paint(color))
    }
    fun poly(color:Int,vararg xy:Int) {
        path.rewind()
        path.moveTo(xy[0].toFloat(),xy[1].toFloat())
        for(i in 2 until xy.size step 2) path.lineTo(xy[i].toFloat(),xy[i+1].toFloat())
        path.close()
        c.drawPath(path,paint(color))
    }
    fun at(x:Int,y:Int,s:Float=1f,angle:Float=0f) {
        c.save()
        c.translate(x.toFloat(),y.toFloat())
        c.scale(s,s)
        if(angle!=0f)c.rotate(angle)
    }
    fun up()=c.restore()
    fun star(x:Int,y:Int,r:Int,color:Int) {
        at(x,y,r/20f)
        poly(color,0,-22,6,-7,21,-6,10,5,13,20,0,12,-13,20,-10,5,-21,-6,-6,-7)
        up()
    }
    private fun pine(x:Int,y:Int,h:Int,tone:Int,snow:Boolean){
        at(x,y,h/100f)
        bar(0,0,0,-60,7,tone)
        for(i in 0..2){
            val b= -12-i*20
            val w=32-i*6
            poly(tone,-w,b,0,b-48,w,b,1,b-4)
            if(snow)poly(0xdff9f4,-w,b,0,b-48,0,b-32,-w/2,b-13)
        }
        up()
    }

    fun landscape(canvas:Canvas,b:Int,t:Double) {
        if(scene!=b) {
            scene=b
            c=Canvas(backdrop)
            c.scale(2f,2f)
            val snow=b==2
            val sea=b==1
            val forest=b==0
            val sky=when(b){
                0 -> intArrayOf(0x356a68,0xffce73,0xffe2a2)
                1 -> intArrayOf(0x282050,0xb65b88,0xffb381)
                2 -> intArrayOf(0x13527c,0x76d6da,0xf4f8dc)
                else -> intArrayOf(0x101933,0x265486,0xf28775)
            }.map{it or -0x1000000}.toIntArray()
            p.isDither=true
            p.shader=LinearGradient(0f,0f,0f,342f,sky,null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,360f,640f,paint(0xffffff))
            p.shader=null
            val sun=if(b==-1)69 else if(sea)117 else 212
            val sy=if(b==-1)187 else 201
            for(i in 1..6)dot(sun,sy,39+12*i,cream,15)
            dot(sun,sy,42,0xffefb5)
            if(!forest){
                dot(sun-9,sy+16,8,0xfbd99f)
                dot(sun+21,sy-6,5,0xfbd99f)
                dot(sun-25,sy+4,4,0xfbd99f)
            }
            for(i in 0..9) {
                val x=i*217%410-25
                val y=106+i*53%176
                oval(x,y,24+i*3,3+i%5,cream,60)
                oval(x-15,y+5,29,3,cream,60)
            }
            val ridge=when(b){0->0x93a567;1->0x985782;2->0x71b0c3;else->0x4b5483}
            val hill=when(b){0->0x508166;1->0x46406c;2->0x4b86a2;else->0x263e67}
            val dark=when(b){0->0x24565b;1->0x323056;2->0x295675;else->0x172a4b}
            for(i in 0..6){
                val x=66*i
                val y=208+(i*73%97)+(if(sea)46 else 0)
                poly(ridge,x-100,369,x,y,x+105,369)
                if(!sea)poly(if(snow)0xe8f9f0 else 0xffdd9a,x-30,y+45,x,y,x+30,y+45,x+3,y+33,x-7,y+46,x-13,y+35)
            }
            if(sea){
                oval(315,318,101,29,hill)
                at(305,289)
                poly(cream,-16,0,-10,-69,10,-69,16,0)
                poly(0xeb5842,-13,-20,-12,-34,12,-34,13,-20)
                poly(ink,-18,-68,18,-68,13,-64,-13,-64)
                bar(0,-69,0,-85,16,ink)
                dot(0,-77,6,0xffe988)
                poly(0xe66753,-16,-87,0,-100,16,-87)
                up()
            }else{
                for(i in 0..19)pine(20*i,340,70+(i*41%93),hill,snow)
            }
            oval(16,336,128,74,hill)
            oval(323,375,154,76,dark)
            c.drawRect(0f,314f,360f,640f,paint(if(sea)0x336586 else if(snow)0x4792ad else 0x3d8484))
            for(i in 0..100) {
                val x=i*97%380
                val y=316+(i*73%146)
                oval(x,y,4+i%15,1,if(abs(x-sun)<41)0xffdc8a else 0x9bded7,85+i%140)
            }
            if(!sea){
                for(side in 0..1) {
                    at(side*360,0)
                    if(side==1)c.scale(-1f,1f)
                    poly(dark,-6,0,33,0,22,122,27,260,66,377,-7,388)
                    bar(18,199,74,118,13,dark)
                    bar(13,268,53,231,6,dark)
                    for(i in 0..16) {
                        val x=(i*67%126)-18
                        val y=32+(i*31%94)-x/3
                        dot(x,y,21+i%19,dark)
                        dot(x,y-12,13+i%17,if(i%2==0)hill else ridge,125)
                    }
                    for(i in 0..9)oval(18+i*21%80,165+i*39%74,4,8,if(forest)0xffac4e else cream,130)
                    up()
                }
            }
            val ground=if(snow)0xe5f4e9 else if(forest)0x94b051 else if(sea)0xf2ac6a else 0x293954
            oval(46,491,219,106,ground)
            oval(340,512,190,118,ground)
            for(i in 0..48){
                val x=i*107%365
                val y=426+(i*167%91)
                oval(x,y,4+i%5,2,dark,65)
                if((x<55 || x>311)&& !sea){
                    bar(x,y,x-6,y-18,3,hill)
                    bar(x,y,x+6,y-10,4,hill)
                    if(i%2==0)dot(x-6,y-18,4,gold)
                }
            }
            if(b==-1) {
                oval(60,350,248,103,night)
                oval(318,360,140,99,night)
                for(i in 0..9)pine(25*i+184,331,58+i*91%82,night,false)
                for(i in 0..13)dot(i*47%364,283+i*53%38,2,gold,180)
            }
            c.drawRect(0f,520f,360f,640f,paint(night))
        }
        c=canvas
        c.drawBitmap(backdrop,null,full,null)
        for(i in 0..26){
            val x=4+(i*71)%353
            val y=55+i*183%310+(sin(t+i)*5).toInt()
            val a=(149+100*sin(t*2+i)).toInt()
            dot(x,y,if(i%4==0)2 else 1,cream,a)
            if(i%5==0)dot(x,y,5,gold,a/5)
        }
    }
    private val full=Rect(0,0,360,640)

    fun landing(id:Int,t:Double) {
        when(id) {
            0,1,5 -> {
                val icy=id==5
                oval(180,387,98,15,0x1f5363,110)
                oval(180,380,94,15,if(icy)0x78b6bf else 0x865039)
                oval(180,375,94,15,if(icy)0xf5f8df else 0xafd254)
                for(i in 0..8) oval(117+i*16,374+i*37%12,5,2,0x345763,92)
                oval(180,379,if(id==0)24 else 53,5,night,70)
            }
            3->{
                oval(180,389,74,8,0x1c5a82)
                for(i in 0..7)oval(123+i*17+(sin(t*3+i)*4).toInt(),391+i*3%10,9,1,cream,185)
            }
            4->bar(167,324,110,425,2,ink)
        }
    }

    fun fox(x:Int,y:Int,s:Float,t:Double) {
        val rust=0xb53b2a
        val fur=0xf96a2f
        val bib=0xffefc8
        at(x,y,s)
        oval(-1,0,60,8,night,70)
        at(-18,-23,1f,(6*sin(t*2)).toFloat())
        path.rewind()
        path.moveTo(0f,3f)
        path.cubicTo(-70f,40f,-77f,-9f,-65f,-45f)
        path.cubicTo(-42f,-11f,-21f,-43f,0f,3f)
        c.drawPath(path,paint(fur))
        poly(bib,-65,-45,-47,-30,-56,-28,-49,-20,-63,-23,-68,-13,-70,-26)
        up()
        bar(-14,-22,-14,-6,12,ink)
        bar(12,-22,12,-6,12,ink)
        oval(-10,-4,10,5,ink)
        oval(15,-4,10,5,ink)
        at(0,(-2+2*sin(3*t)).toInt())
        poly(0xd47626,-26,-62,-43,-14,31,-13,23,-59)
        poly(gold,-25,-61,-36,-22,-18,-14,26,-20,14,-65)
        poly(0xffd85b,-18,-56,-19,-20,0,-13,20,-22,9,-61)
        bar(1,-45,1,-23,2,0xe59135)
        dot(6,-33,3,rust)
        bar(10,-49,37,-31,12,rust)
        dot(37,-31,7,ink)
        bar(37,-33,37,-20,4,ink)
        dot(37,-21,26,gold,46)
        dot(37,-21,18,gold,98)
        bar(37,-24,37,-16,16,ink)
        bar(37,-23,37,-17,11,0xffde52)
        bar(37,-22,37,-19,6,0xfffcd7)
        poly(0x127e79,-34,-52,-62,-51,-52,-43,-61,-38,-26,-41)
        oval(0,-52,32,10,0x209c92)
        poly(fur,-31,-76,-33,-121,-1,-97,36,-116,31,-76,46,-71,28,-57,4,-50,-22,-55,-44,-70)
        poly(rust,-26,-111,-10,-92,-29,-86)
        poly(rust,29,-105,16,-91,30,-84)
        oval(0,-78,35,27,fur)
        poly(bib,-44,-70,-31,-72,-10,-64,2,-61,25,-68,45,-71,24,-55,4,-49,-19,-54)
        oval(6,-63,18,11,bib)
        if(t%3.8<.14){
            bar(-16,-74,-10,-74,3,ink)
            bar(17,-74,23,-74,3,ink)
        } else {
            oval(-13,-74,3,5,ink)
            oval(20,-74,3,5,ink)
        }
        oval(7,-68,6,4,ink)
        oval(-22,-68,6,3,0xff9061)
        oval(27,-68,5,3,0xff9061)
        dot(4,-69,1,cream)
        up()
        up()
    }

    fun friend(book:Int,x:Int,y:Int,s:Float,t:Double) {
        at(x,y+(sin(t*3)*2).toInt(),s)
        val pink=0xfc9d8a
        val coat=if(book==0)0xa86954 else if(book==1)0x437bb5 else 0x724777
        oval(1,28,37,6,night,60)
        if(book==0) {
            bar(19,16,43,9,4,pink)
            for(i in intArrayOf(-1,1)){
                dot(23*i,-22,17,coat)
                dot(23*i,-22,11,pink)
                oval(13*i,23,10,6,pink)
            }
        }else if(book==1){
            poly(coat,18,0,51,-23,58,-20,54,-8,68,-7,72,0,49,8,22,23)
            oval(3,2,47,27,coat)
            oval(0,13,41,15,cream)
            oval(11,14,15,8,0x344983)
            for(i in -1..1)oval(-9+i*10,-37+abs(i)*5,4,8,0x89dded)
        }else{
            poly(coat,-30,-38,-13,-26,13,-26,30,-38,28,4,-28,4)
            oval(0,3,32,29,coat)
            oval(0,8,23,21,cream)
            for(i in intArrayOf(-1,1)){
                oval(10*i,27,7,4,gold)
                oval(27*i,9,9,15,coat)
            }
        }
        if(book!=1)oval(0,-4,31,27,coat)
        if(book==1)c.translate(-15f,2f)
        for(i in intArrayOf(-1,1)){
            if(book==2)dot(i*12,-8,13,cream)
            if(t%3.1<.14)bar(i*13-3,-6,i*13+3,-6,3,night)
            else {
                dot(i*13,-6,if(book==2)7 else 4,night)
                dot(i*13-1,-8,2,0xffffff)
            }
            oval(i*20,2,5,3,pink)
        }
        when(book){
            0->{oval(0,6,12,8,cream);oval(0,1,6,4,ink)}
            1->{bar(-4,1,0,3,2,night);bar(0,3,4,1,2,night)}
            2->poly(gold,-6,1,6,1,0,9)
        }
        up()
    }

    fun token(i:Int,x:Int,y:Int,s:Float=1f) {
        at(x,y,s)
        when(i){
            0->{
                bar(-1,-13,3,-23,5,0x7b4831)
                oval(9,-19,7,4,0x87bd49)
                poly(0xc05b23,-11,7,12,6,0,21)
                oval(0,0,15,17,0xe77d2b)
                oval(-6,4,3,6,0xffbc58)
                oval(0,-10,18,8,0x743633)
                bar(-10,-11,-5,-13,3,0xa56749)
            }
            1->{
                star(0,1,21,0xe77731)
                star(0,-2,19,0xffce41)
                star(-4,-3,6,0xfffa97)
            }
            2->{
                dot(0,-14,7,0xa94c52)
                dot(0,13,6,ink)
                oval(0,-2,13,14,0xe55752)
                poly(0xe55752,-12,-3,-19,10,19,10,12,-3)
                bar(-16,10,16,10,5,gold)
                oval(-5,-6,3,5,0xffac7e)
            }
        }
        up()
    }

    /** The same illustrations serve as route signs, construction steps, and album stamps. */
    fun craft(id:Int,x:Int,y:Int,s:Float,k:Int) {
        at(x,y,s)
        val red=0xd84948
        val leaf=0x2a8467
        val wood=0x8a4736
        when(id){
            0 -> {
                if(k>0){bar(0,48,0,-18,13,wood);bar(1,25,-23,5,8,wood)}
                if(k>1){dot(1,-25,36,leaf);dot(-27,-5,24,leaf);dot(27,-8,28,leaf);dot(-12,-28,26,0x77b63d)}
                if(k>2)for(i in 0..2)token(0,28*(i-1),if(i==1)-34 else -8,.65f)
            }
            1 -> {
                if(k>0){
                    oval(0,36,67,15,cream)
                    for(i in -2..2)oval(24*i,37,8,9,red)
                }
                if(k>1){
                    oval(0,-3,32,34,wood)
                    oval(0,-3,24,26,cream)
                    poly(0xd57b32,-48,-5,48,-5,34,34,-34,34)
                    bar(-41,6,41,6,5,gold)
                    bar(-37,21,37,21,5,gold)
                }
                if(k>2) for(i in -1..1)token(0,24*i,-20-abs(i)*2,.79f)
            }
            2 -> {
                if(k>1)bar(-49,15,0,-34,4,cream)
                if(k>2)bar(0,-34,48,3,4,cream)
                if(k>0)token(1,-49,15)
                if(k>1)token(1,0,-34)
                if(k>2)token(1,48,3)
            }
            3 -> {
                if(k>0){
                    poly(red,-63,14,61,14,36,42,-35,42)
                    bar(-48,22,47,22,5,cream)
                }
                if(k>1){
                    bar(-7,12,-7,-57,6,wood)
                    poly(cream,-2,8,-2,-53,47,8)
                    poly(gold,-12,7,-12,-36,-49,7)
                }
                if(k>2)token(1,-7,-51,.85f)
            }
            4 -> {
                if(k>0)bar(0,-2,-8,46,3,ink)
                if(k>1){
                    poly(red,0,-64,42,-27,0,20,-42,-27)
                    poly(cream,0,-64,-42,-27,0,-27,0,20,42,-27,0,-27)
                }
                if(k>2){token(2,-7,42,.6f);token(2,-44,-26,.65f);token(2,44,-26,.65f)}
            }
            5 -> {
                if(k>0){dot(0,17,37,0x92c7ce);dot(-3,14,35,0xfffdf0)}
                if(k>1){
                    dot(0,-26,26,0xfffdf0)
                    bar(-21,-5,19,-5,9,red)
                    bar(11,-6,16,13,9,red)
                    poly(0xf97b32,-5,-23,3,-17,-24,-20)
                    dot(-10,-32,3,ink)
                    dot(8,-32,3,ink)
                }
                if(k>2){
                    oval(0,-47,24,7,ink)
                    bar(0,-47,0,-61,19,ink)
                    for(i in 0..2)token(2,0,6+i*15,.35f)
                }
            }
        }
        up()
    }
}
