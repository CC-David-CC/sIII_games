package com.ksu.phonegames.game42

import android.opengl.GLES20.*
import kotlin.math.hypot

/** One static draw for all lane lines and parking bays. Compute the stripe
 * width normal to its projected direction, including on sloping decks. */
internal class RoadPaint {
    private var program=0
    private var buffer=0
    private var projection=0
    private var extent=0
    private var dusk=0
    private var count=0
    var width=0
    var height=0

    fun create(world:World,shader:(Int,String)->Int){
        program=glCreateProgram()
        glAttachShader(program,shader(GL_VERTEX_SHADER,"""
            attribute vec3 point;
            attribute vec3 tangent;
            attribute vec4 stripe;
            uniform mat4 pv;
            uniform vec2 halfSize;
            uniform float dusk;
            varying lowp vec3 ink;
            varying mediump vec3 edge;
            vec2 project(vec4 p,vec4 d){
                return (p.w*d.xy-p.xy*d.w)*halfSize/max(.01,p.w*p.w);
            }
            void main(){
                vec4 p=pv*vec4(point,1.);
                vec4 w=pv*vec4(stripe.x,0.,stripe.y,0.);
                vec2 axis=project(p,pv*vec4(tangent,0.));
                vec2 across=project(p,w);
                float pixels=abs(axis.x*across.y-axis.y*across.x)/max(.0001,length(axis));
                // The two half-pixel shoulders carry coverage. Bound the
                // widening even for a stripe seen nearly edge-on.
                float spread=.5+.5/max(pixels,.5);
                gl_Position=p+stripe.z*w*spread;
                edge=vec3(stripe.z*spread*pixels,.5*pixels,
                          smoothstep(.35,1.25,pixels)*(1.-smoothstep(82.,138.,p.w)));
                vec3 paint=mix(vec3(.973,.941,.808),vec3(1.,.706,.267),stripe.w);
                ink=mix(paint,vec3(.08,.15,.34),dusk);
            }
        """))
        glAttachShader(program,shader(GL_FRAGMENT_SHADER,"""
            varying lowp vec3 ink;
            varying mediump vec3 edge;
            void main(){
                mediump float alpha=edge.z*clamp(edge.y+.5-abs(edge.x),0.,1.);
                gl_FragColor=vec4(ink,alpha);
            }
        """))
        glBindAttribLocation(program,0,"point")
        glBindAttribLocation(program,1,"tangent")
        glBindAttribLocation(program,2,"stripe")
        glLinkProgram(program)
        val id=IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,id,0)
        check(id[0]!=0){glGetProgramInfoLog(program)}
        projection=glGetUniformLocation(program,"pv")
        extent=glGetUniformLocation(program,"halfSize")
        dusk=glGetUniformLocation(program,"dusk")
        count=world.marks.size*6
        val data=Batch.buffer(count*40).asFloatBuffer()
        val order=intArrayOf(0,1,3,0,3,2)
        for(m in world.marks){
            val x=m.x1-m.x0
            val y=m.y1-m.y0
            val z=m.z1-m.z0
            val scale=m.width/hypot(x,z)
            for(i in order){
                val end=i>=2
                data.put((if(end)m.x1 else m.x0).toFloat())
                    .put((.022+if(end)m.y1 else m.y0).toFloat())
                    .put((if(end)m.z1 else m.z0).toFloat())
                data.put(x.toFloat()).put(y.toFloat()).put(z.toFloat())
                data.put((z*scale).toFloat()).put((-x*scale).toFloat())
                    .put(if(i%2==0)-1f else 1f).put(if(m.color==0xffffb444.toInt())1f else 0f)
            }
        }
        data.position(0)
        glGenBuffers(1,id,0)
        buffer=id[0]
        glBindBuffer(GL_ARRAY_BUFFER,buffer)
        glBufferData(GL_ARRAY_BUFFER,count*40,data,GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER,0)
    }

    fun draw(pv:FloatArray,night:Boolean,previous:Int):Int{
        glUseProgram(program)
        glUniformMatrix4fv(projection,1,false,pv,0)
        glUniform2f(extent,width*.5f,height*.5f)
        glUniform1f(dusk,if(night).38f else 0f)
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
        glDepthMask(false)
        glBindBuffer(GL_ARRAY_BUFFER,buffer)
        glVertexAttribPointer(0,3,GL_FLOAT,false,40,0)
        glVertexAttribPointer(1,3,GL_FLOAT,false,40,12)
        glEnableVertexAttribArray(2)
        glVertexAttribPointer(2,4,GL_FLOAT,false,40,24)
        glDrawArrays(GL_TRIANGLES,0,count)
        glDisableVertexAttribArray(2)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        glDepthMask(true)
        glDisable(GL_BLEND)
        glUseProgram(previous)
        return count/3
    }
}
