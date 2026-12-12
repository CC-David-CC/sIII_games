package com.ksu.phonegames.thermal_glider

import com.ksu.phonegames.core.mesh.*
import kotlin.math.*

internal fun sailplane() = Model().apply {
    val ivory = 0xfff6dc
    val orange = 0xff5428
    val blue = 0x193952
    fun section(z: Double, y: Double, rx: Double, ry: Double) = Array(10) { i ->
        V(cos(i*PI/5)*rx,y+sin(i*PI/5)*ry,z)
    }
    fun join(a: Array<V>, b: Array<V>, color: Int) {
        for (i in a.indices) {
            val j = (i+1)%a.size
            quad(a[i],a[j],b[j],b[i],color,.78+.22*sin((i+.5)*PI/5))
        }
    }
    val nose = section(-.56,.0,.105,.10)
    val seat = section(-.16,.0,.135,.14)
    val spine = section(.24,.02,.082,.07)
    val tail = section(.94,.09,.029,.03)
    join(section(-.71,0.0,.01,.01),nose,orange)
    join(nose,seat,ivory)
    join(seat,spine,ivory)
    join(spine,tail,orange)
    join(tail,section(1.01,.09,.01,.01),ivory)
    taper(0.0,-.26,.08,.13,.115,.216,.32,blue,10)
    taper(0.0,-.26,.21,.01,.04,.07,.2,0x93e5e5,10)
    for (s in listOf(-1,1)) {
        fun wing(x: Double) = arrayOf(V(s*x,.04+x*.067,-.21+x*.16),
            V(s*x,.081+x*.05,-.07+x*.11),V(s*x,.04+x*.067,.155-.027*x))
        var a=wing(.02)
        for (end in listOf(.82,.92,1.08,1.32)) {
            val b=wing(end)
            val c=if(end==.92 || end>1.2) orange else ivory
            quad(a[0],a[1],b[1],b[0],c)
            quad(a[1],a[2],b[2],b[1],c,.87)
            quad(a[2],a[0],b[0],b[2],c,.64)
            a=b
        }
        tri(a[0],a[2],V(s*1.32,.24,.12),orange)
        quad(V(.0,.115,.66),V(.0,.115,.97),V(s*.45,.145,.95),V(s*.42,.145,.83),ivory)
        val x=.018*s
        quad(V(x,.09,.67),V(x,.39,.91),V(x,.39,1.0),V(x,.09,.97),orange)
        tri(V(x,.2,.8),V(x,.2,.98),V(x,.25,.85),ivory)
    }
    taper(0.0,-.13,-.222,.145,.052,.082,.8,blue)
}.mesh()

internal fun hoop(g: Route.Gate, color: Int) = Model().apply {
    val radius=Route.OPENING
    fun at(i: Int, r: Double, depth: Double): V {
        val angle=i*PI/24
        val lateral=cos(angle)*r
        return V(g.x-g.nz*lateral+depth*g.nx, g.y+r*sin(angle),g.z+g.nx*lateral+depth*g.nz)
    }
    for (i in 0..47) {
        val stripe=if(i%12<2) 0xfff9e4 else color
        quad(at(i,radius,.0),at(i+1,radius,.0),at(i+1,radius+.35,.0),at(i,radius+.35,.0),stripe)
        quad(at(i,radius,.0),at(i+1,radius,.0),at(i+1,radius,.32),at(i,radius,.32),stripe,.65)
        quad(at(i,radius,.32),at(i+1,radius,.32),at(i+1,radius+.35,.32),at(i,radius+.35,.32),stripe,.75)
    }
}.mesh()

internal fun ocean(route: Route) = Model().apply {
    val sea=if(route.index==4) 0x347d9b else 0x238aa6
    quad(V(-300.0,-.09,-400.0),V(300.0,-.09,-400.0),V(300.0,-.09,300.0),V(-300.0,-.09,300.0),sea)
    for(i in 0..42) {
        val angle=i*2.4
        val x=148*cos(angle)
        val z=155*sin(angle)-75
        taper(x,z,-.4,8+19*abs(cos(angle*4)),21.0,19.0,.06,0x377586,8)
    }
    // High banks of cloud give the pilot a horizon when climbing.
    // All are above the 30 m ceiling and share the static ocean batch.
    for(i in 0..13){
        val x=sin(i*4.3)*97
        val z=cos(i*4.3)*119-78
        val y=35+4*sin(i*2.0)
        taper(x,z,y,3.5,18.0,6.0,.43,if(route.index==4)0xffd59d else 0xfff9df,7)
        taper(x+2,z,y+2,4.1,8.0,5.0,.28,if(route.index==4)0xffedd5 else 0xf6feff,7)
    }
    for (i in 1..150) {
        val x=sin(i*141.0)*85
        val z=cos(i*97.0)*150-72
        tri(V(x-2,-.065,z),V(x+2,-.065,z),V(x,-.065,z+.31),0x58b9c7)
    }
}.mesh()

internal fun island(x: Double,z: Double,rx: Double,rz: Double,level: Int) = Model().apply {
    val colors=intArrayOf(0x6dc48c,0xffd797,0x87c86f,0x64bd91,0xbbad6c,0x66b6a0)
    taper(x,z,-.12,.11,rx+3,rz+3,.98,0x65d9cb,18)
    taper(x,z,-.05,.055,rx+1,rz+1,.99,0xffdb98,18)
    taper(x,z,.006,.012,rx,rz,.96,colors[level],18)
    for (i in 0..12) {
        val a=i*2.4
        val px=x+cos(a)*rx*.76
        val pz=z+sin(a)*rz*.76
        taper(px,pz,.02,.007,.86,1.9,.9,0x589975,6)
    }
}.mesh()

internal fun field(r: Route) = Model().apply {
    val width=Route.HALF_WIDTH
    val x=r.stripX
    val z=r.stripZ
    box(x,.025,z-18,width,.008,18.0,0x39485c)
    for (i in 0..7) box(x,.034,z-2-i*4,.13,.004,1.05,0xfffaea)
    for (side in listOf(-1,1)) {
        // Approach arrows lead to the threshold, set below wing height.
        for(i in 1..3){
            val anchor=z+3*i
            val a=x+side*5.0
            tri(V(a+.96,.04,anchor+.65),V(a-.96,.04,anchor+.65),V(a,.04,anchor-1.1),0xffdc5e)
        }
        box(x+side*5.8,.035,z-18,.12,.004,18.0,0xffffff)
        for(i in 1..5) box(x+side*i,.036,z-1.6,.31,.005,1.4,0xfff8e0)
        for(i in 0..8) box(x+side*6.2,.03,z-i*4,.28,.04,.28,if(i==0) 0x58ffb9 else 0xff823b)
    }
}.mesh()

internal fun updraft(route: Route) = Model().apply {
    val x=route.liftX
    val z=route.liftZ
    fun at(angle: Double, y: Double, r: Double) = V(x+cos(angle)*r,y,z+sin(angle)*r)
    for(i in 0..63) {
        val a=i*PI/32
        quad(at(a,.06,11.35),at(a,.06,12.0),at(a+PI/32,.06,12.0),at(a+PI/32,.06,11.35),0x54ffdf)
    }
    for(i in 0..11) for (j in 0..5) {
        val a=i*PI/6+j*.15
        val h=j*4.0+.7
        val c=if (j%2==0) 0x37ffe0 else 0xdffffb
        for(s in listOf(-1,1)) {
            quad(at(a,h+.6,12.0),at(a+s*.05,h,12.0),at(a+s*.05,h+.27,12.0),at(a,h+.87,12.0),c)
        }
    }
}.mesh()
