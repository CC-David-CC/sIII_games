package com.ksu.phonegames.mini_golf_3d

import android.graphics.*
import kotlin.math.*

/** Cache a perspective rendering of the height mesh. Raised boxes and
 * contact shadows use the same camera and world coordinates as the ball. */
internal class Fairway {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val mesh=Path()
    private val layer=Bitmap.createBitmap(720,720,Bitmap.Config.ARGB_8888)
    private val dest=RectF(0f,91f,360f,451f)
    private var index=-1
    private lateinit var h:Green.Hole
    private val ink=0xff0d2942.toInt()
    private val cream=0xfffff3cb.toInt()
    private val gold=0xffffca52.toInt()
    private val mint=0xff64edb9.toInt()
    private val red=0xffff4b47.toInt()
    private val lake=intArrayOf(0xff21728b.toInt(),0xff214e5c.toInt(),0xff754932.toInt())
    private val turf=intArrayOf(0xff45ae76.toInt(),0xff269565.toInt(),0xff80aa4e.toInt())
    private val high=intArrayOf(0xff59c584.toInt(),0xff39ad69.toInt(),0xff95be5c.toInt())
    private val preview=Green.Ball()
    val previewText get()=when{
        preview.cupped->"Cup in reach • release gently"
        preview.fast->"Too fast at the cup • ease back"
        preview.rolling->"Two banks • preview ends here"
        preview.rebounds>0->"Gold diamonds mark the banks"
        else->"The circle marks your stop"
    }
    val previewHot get()=preview.fast && !preview.cupped
    private val trailX=FloatArray(9)
    private val trailY=FloatArray(9)
    private var trail=0
    fun clearTrail(){trail=0}
    private val shade=RadialGradient(-.32f,-.38f,1.36f,intArrayOf(Color.WHITE,
        0xfff6fbff.toInt(),0xffb4d7da.toInt(),0xff608096.toInt()),floatArrayOf(0f,.32f,.73f,1f),Shader.TileMode.CLAMP)
    private fun Canvas.dot(x:Float,y:Float,r:Float,c:Int){p.color=c;drawCircle(x,y,r,p)}
    private fun Canvas.line(x:Float,y:Float,u:Float,v:Float,w:Float,c:Int){
        p.color=c;p.strokeWidth=w;drawLine(x,y,u,v,p)
    }
    private fun point(x:Double,z:Double,e:Double=0.0,first:Boolean=false){
        val y=h.height(x,z)+e
        val px=Green.px(x,y,z).toFloat()
        val py=Green.py(y,z).toFloat()
        if(first){mesh.rewind();mesh.moveTo(px,py)}else mesh.lineTo(px,py)
    }
    private fun Canvas.fill(c:Int){
        mesh.close()
        p.color=c
        drawPath(mesh,p)
        p.strokeWidth=.55f;p.style=Paint.Style.STROKE
        drawPath(mesh,p)
        p.style=Paint.Style.FILL
    }
    private fun Canvas.tile(x:Double,z:Double,u:Double,v:Double,e:Double,c:Int){
        point(x,z,e,true);point(x,v,e);point(u,v,e);point(u,z,e)
        fill(c)
    }
    private fun Canvas.rail(x:Double,z:Double,u:Double,v:Double){
        val e=.32
        // Tessellate long parapets along the grade so the top follows the bank.
        val nx=ceil((u-x)*2).toInt()
        val nz=ceil((v-z)*2).toInt()
        val side=if(x>0)x else u
        for(i in 0 until nz){
            val a=z+(v-z)*i/nz;val b=z+(v-z)*(i+1)/nz
            point(side,a,0.0,true);point(side,b);point(side,b,e);point(side,a,e);fill(0xff976747.toInt())
        }
        for(i in 0 until nx){
            val a=x+(u-x)*i/nx;val b=x+(u-x)*(i+1)/nx
            point(a,z,0.0,true);point(b,z);point(b,z,e);point(a,z,e);fill(0xff81523d.toInt())
            for(j in 0 until nz){
                val c=z+(v-z)*j/nz;val d=z+(v-z)*(j+1)/nz
                tile(a,c,b,d,e,if((i+j)%4==0)0xffedb36a.toInt() else cream)
            }
        }
    }
    private fun Canvas.cup(x:Double,z:Double,r:Double,c:Int){
        for(i in 0..30){
            val angle=i*PI/15
            point(x+r*cos(angle),z+r*sin(angle),0.0,i==0)
        }
        fill(c)
    }
    private fun Canvas.backdrop(g:Green){
        drawColor(lake[g.course])
        for(i in 0..220){
            val x=(i*197)%360f;val y=92+(i*143)%360f
            line(x,y,x+9,y,1.4f,0x338bedff)
        }
        for(i in 0..11){
            val x=if(i%2==0)5f else 355f
            val y=102f+i*30
            dot(x,y+2,11f,0x56214438)
            dot(x,y,11f,0xff429455.toInt())
            dot(x-2,y-3,7f,0xff83b94a.toInt())
            dot(x,y,3.5f,cream)
            dot(x,y,2f,gold)
        }
        tile(-5.35,-5.34,5.35,5.34,-.32,ink)
        for(i in -10..9)for(j in -10..9){
            val x=i*.5;val z=j*.5
            val color=if(((i+10)/2+(j+10)/2)%2==0)turf[g.course] else high[g.course]
            tile(x,z,x+.5,z+.5,0.0,color)
        }
        if(h.bank!=0){
            for(i in -4..4 step 2)for(j in -4..4 step 2){
                val x=i.toDouble();val z=j.toDouble()
                val y=h.height(x,z)
                if(abs(y)<.01)continue
                save()
                translate(Green.px(x,y,z).toFloat(),Green.py(y,z).toFloat())
                rotate(when(h.bank){1->0f;2->-90f;3->180f;else->90f})
                line(-4f,3f,0f,-2f,2f,0x9df1ffcd.toInt())
                line(0f,-2f,4f,3f,2f,0x9df1ffcd.toInt())
                restore()
            }
        }
        rail(-5.33,5.0,5.33,5.33)
        rail(-5.33,-5.0,-5.0,5.0)
        rail(5.0,-5.0,5.33,5.0)
        rail(-5.33,-5.33,5.33,-5.0)
        val w=h.walls
        for(i in w.indices step 4){
            tile(w[i]-.05,w[i+1]-.1,w[i+2]+.07,w[i+3],0.0,0xff31784f.toInt())
            rail(w[i],w[i+1],w[i+2],w[i+3])
        }
        cup(h.teeX,h.teeZ,.31,0x70ffffff)
        cup(h.cupX,h.cupZ,Green.CUP+.06,cream)
        cup(h.cupX,h.cupZ,Green.CUP,ink)
        val sign=if(h.cupX>=0)-1f else 1f
        val post=h.cupX+.52*sign
        val y=h.height(post,h.cupZ)
        val px=Green.px(post,y,h.cupZ).toFloat()
        val py=Green.py(y,h.cupZ).toFloat()
        line(px,py,px,py-37f,3.6f,ink)
        line(px,py,px,py-37f,1.7f,cream)
        mesh.rewind()
        mesh.moveTo(px,py-37);mesh.lineTo(px+sign*24,py-31);mesh.lineTo(px,py-24)
        fill(red)
        dot(px,py-37,2.5f,gold)
    }
    fun sphere(c:Canvas,x:Float,y:Float,r:Float){
        c.save();c.translate(x,y);c.scale(r,r)
        p.color=Color.WHITE
        p.shader=shade
        c.drawCircle(0f,0f,1f,p)
        p.shader=null
        for(i in 0..5){
            c.rotate(60f)
            c.dot(.1f,.68f,.063f,0x30628291)
            c.dot(.24f,.31f,.05f,0x29628291)
        }
        c.restore()
    }
    fun draw(c:Canvas,g:Green){
        if(index!=g.number){
            index=g.number;h=g.hole()
            val l=Canvas(layer)
            l.scale(2f,2f);l.translate(0f,-91f);l.backdrop(g)
        }
        p.alpha=255
        c.drawBitmap(layer,null,dest,p)
        val b=g.ball
        if(b.cupped){
            val y=h.height(h.cupX,h.cupZ)
            val x=Green.px(h.cupX,y,h.cupZ).toFloat()
            val cy=Green.py(y,h.cupZ).toFloat()
            c.save()
            c.translate(x,cy)
            for(i in 0..11){
                c.rotate(30f)
                c.line(0f,16f,0f,if(i%2==0)27f else 22f,2.5f,if(i%2==0)gold else cream)
            }
            c.restore()
            return
        }
        if(g.valid)guide(c,g)
        val y=h.height(b.x,b.z)
        val x=Green.px(b.x,y+Green.R,b.z).toFloat()
        val cy=Green.py(y+Green.R,b.z).toFloat()
        val r=(Green.scale(y+Green.R,b.z)*Green.R).toFloat()
        if(g.state==Green.ROLL){
            for(i in 1..min(trail,trailX.size)){
                val j=(trail-i)%trailX.size
                c.dot(trailX[j],trailY[j],3.2f-.22f*i,0x63fff8d5)
            }
            val j=trail++%trailX.size
            trailX[j]=x
            trailY[j]=cy
        }
        if(g.state==Green.AIM && !g.valid){
            c.dot(x,cy,r+6,0x75fff493)
            p.style=Paint.Style.STROKE;p.strokeWidth=1.6f
            c.dot(x,cy,r+6,gold)
            p.style=Paint.Style.FILL
        }
        c.dot(x+1,cy+3,r+.8f,0x700d3036)
        sphere(c,x,cy,r)
    }
    private fun guide(c:Canvas,g:Green){
        preview.launch(g.ball.x,g.ball.z,g.shotX,g.shotZ)
        var distance=0.0
        var x=0f;var y=0f
        while(preview.rolling){
            val ox=preview.x;val oz=preview.z
            val before=preview.rebounds
            preview.tick(h)
            val bank=preview.rebounds!=before
            distance+=hypot(preview.x-ox,preview.z-oz)
            if(distance<.34 && preview.rolling && !bank)continue
            distance=0.0
            val ht=h.height(preview.x,preview.z)+.04
            x=Green.px(preview.x,ht,preview.z).toFloat()
            y=Green.py(ht,preview.z).toFloat()
            if(bank){
                c.save()
                c.translate(x,y)
                c.rotate(45f)
                p.color=ink
                c.drawRect(-5f,-5f,5f,5f,p)
                p.color=gold
                c.drawRect(-3f,-3f,3f,3f,p)
                c.restore()
            }else{
                c.dot(x,y,2.6f,ink)
                c.dot(x,y,1.5f,if(preview.rebounds==0)cream else gold)
            }
            if(!g.practice && preview.rebounds>=2)break
        }
        if(!preview.rolling){
            p.style=Paint.Style.STROKE;p.strokeWidth=2f
            c.dot(x,y,7f,if(preview.cupped)mint else ink)
            p.style=Paint.Style.FILL
        }
    }
}
