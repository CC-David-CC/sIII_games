package com.ksu.phonegames.game42

import android.opengl.GLES20.*
import kotlin.math.*

/** Bounded screen-facing Gaussians in world space. Each quad is clipped by opaque depth.
 * UV coordinates encode three standard deviations. No point cloud or learned weights. */
internal class Halo {
    private var program=0
    private var transform=0
    private val data=Batch.buffer(96*6*24)
    private val order=intArrayOf(0,1,2,2,1,3)
    fun create(compile:(Int,String)->Int){
        program=glCreateProgram()
        glAttachShader(program,compile(GL_VERTEX_SHADER,"""
            uniform mat4 pv;
            attribute vec3 center;
            attribute vec2 extent;
            attribute vec4 rgba;
            varying mediump vec2 d;
            varying lowp vec4 light;
            void main(){
                vec4 p=pv*vec4(center,1.);
                p.xy+=extent*vec2(2.196,1.235);
                gl_Position=p;
                d=sign(extent);
                light=rgba;
            }
        """))
        glAttachShader(program,compile(GL_FRAGMENT_SHADER,"""
            varying mediump vec2 d;
            varying lowp vec4 light;
            void main(){
                gl_FragColor=vec4(light.rgb,light.a*exp2(-6.492*dot(d,d)));
            }
        """))
        glBindAttribLocation(program,0,"center")
        glBindAttribLocation(program,1,"extent")
        glBindAttribLocation(program,2,"rgba")
        glLinkProgram(program)
        transform=glGetUniformLocation(program,"pv")
    }
    private fun glow(x:Double,y:Double,z:Double,w:Float,h:Float,color:Int){
        if(data.remaining()<144)return
        for(k in order){
            data.putFloat(x.toFloat()).putFloat(y.toFloat()).putFloat(z.toFloat())
            data.putFloat(if(k%2==0)-w else w).putFloat(if(k<2)-h else h)
            data.putInt((color and 0xff00ff00.toInt()) or ((color and 255) shl 16) or ((color shr 16) and 255))
        }
    }
    fun draw(d:Drive,pv:FloatArray,normal:Int):Int{
        data.clear()
        val p=d.player
        for(i in 0 until d.count){
            val car=d.cars[i]
            if(abs(car.x-p.x)+abs(car.z-p.z)>78)continue
            val a=d.last[i];val t=d.blend
            val yaw=a.yaw+Chase.wrap(car.yaw-a.yaw)*t
            val u=sin(yaw);val v=cos(yaw)
            val x=Pose.mix(a.x,car.x,t);val z=Pose.mix(a.z,car.z,t)
            val back=car.length*.5+.04
            val pitch=Pose.mix(a.pitch,car.pitch,t)
            val y=Pose.mix(a.y,car.y,t)+car.height*(if(car.model==2).52 else .595)-.15
            val braking=car.brake>.05||car.hand>.2
            for(side in -1..1 step 2){
                val dx=side*car.width*.34
                glow(x+v*dx-u*back,y-pitch*back,z+u*dx+v*back,
                    if(braking).74f else .43f,if(braking).55f else .24f,
                    if(braking)0xfaff390d.toInt() else 0x83ff260c.toInt())
                if(i>0)glow(x+v*dx+u*back,y+pitch*back,z+u*dx-v*back,.68f,.43f,0xc5ffdc8a.toInt())
                if(i==0&&car.airtime==0.0&&abs(car.speed())>3&&(car.slip>.43||car.material==World.LOOSE)){
                    for(j in 0..3){
                        val age=((d.ticks+j*6)%24)/24.0
                        val r=(.26+age*.96).toFloat()
                        glow(x+v*dx-u*back-car.vx*age*.18,car.y+.18+age*.55,z+u*dx+v*back-car.vz*age*.18,
                            r,r,(((1-age)*116).toInt() shl 24) or 0xffe0a5)
                    }
                }
            }
        }
        val g=d.race.next()
        if(g!=null)for(i in -1..1 step 2)glow(g.x+i*g.half*g.dz,g.y+3.3,g.z-i*g.half*g.dx,1.3f,1.3f,0xffffce68.toInt())
        val vertices=data.position()/24
        if(vertices==0)return 0
        glUseProgram(program)
        glUniformMatrix4fv(transform,1,false,pv,0)
        glEnableVertexAttribArray(2)
        data.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,24,data)
        data.position(12);glVertexAttribPointer(1,2,GL_FLOAT,false,24,data)
        data.position(20);glVertexAttribPointer(2,4,GL_UNSIGNED_BYTE,true,24,data)
        glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE)
        glDepthMask(false)
        glDrawArrays(GL_TRIANGLES,0,vertices)
        glDisableVertexAttribArray(2)
        glDepthMask(true);glDisable(GL_BLEND);glUseProgram(normal)
        return vertices/3
    }
}
