package com.ksu.phonegames.game42

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal class Scene(private val d:Drive):GLSurfaceView.Renderer{
    val perf=Perf()
    private val proj=FloatArray(16)
    private val view=FloatArray(16)
    private val pv=FloatArray(16)
    private var mat=0
    private var tint=0
    private val chunks=ArrayList<Batch>()
    private val moving=Batch(18000)
    private val debug=Batch(12000)
    private var calls=0
    private var faces=0
    private var objects=0
    private fun shader(kind:Int,src:String):Int{
        val id=glCreateShader(kind)
        glShaderSource(id,src);glCompileShader(id)
        val ok=IntArray(1)
        glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
        check(ok[0]!=0){glGetShaderInfoLog(id)}
        return id
    }
    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        val id=glCreateProgram()
        glAttachShader(id,shader(GL_VERTEX_SHADER,"""
            attribute vec3 pos;
            attribute vec4 color;
            uniform mat4 pv;
            uniform vec4 tint;
            varying lowp vec4 v;
            void main(){
                gl_Position=pv*vec4(pos,1.);
                v=vec4(mix(color.rgb,tint.rgb,tint.a),1.);
            }
        """))
        glAttachShader(id,shader(GL_FRAGMENT_SHADER,"""
            varying lowp vec4 v;
            void main(){gl_FragColor=v;}
        """))
        glBindAttribLocation(id,0,"pos");glBindAttribLocation(id,1,"color")
        glLinkProgram(id)
        val ok=IntArray(1);glGetProgramiv(id,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0){glGetProgramInfoLog(id)}
        glUseProgram(id)
        mat=glGetUniformLocation(id,"pv");tint=glGetUniformLocation(id,"tint")
        glEnableVertexAttribArray(0);glEnableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL)
        if(chunks.isEmpty()){
            fun room():Batch{
                if(chunks.isEmpty()||chunks.last().nv>23900)chunks.add(Batch(24000))
                return chunks.last()
            }
            for(r in d.world.roads)room().road(r)
            for(m in d.world.marks)room().stripe(m.x0,m.y0+.022,m.z0,m.x1,m.y1+.022,m.z1,m.width,m.color)
            for(s in d.world.solids)room().solid(s)
        }
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        glViewport(0,0,w,h)
        Matrix.perspectiveM(proj,0,78f,w.toFloat()/h,.18f,530f)
        perf.surface(w,h)
    }
    private fun send(b:Batch,edge:Boolean){
        if(b.nv==0)return
        b.vertices.position(0)
        glVertexAttribPointer(0,3,GL_FLOAT,false,16,b.vertices)
        b.vertices.position(12)
        glVertexAttribPointer(1,4,GL_UNSIGNED_BYTE,true,16,b.vertices)
        if(edge){
            b.lines.position(0)
            glDrawElements(GL_LINES,b.nl,GL_UNSIGNED_SHORT,b.lines)
        }else{
            b.faces.position(0)
            glDrawElements(GL_TRIANGLES,b.nf,GL_UNSIGNED_SHORT,b.faces)
            faces+=b.nf/3;objects+=b.objects
        }
        calls++
    }
    private fun all(edge:Boolean){
        for(i in chunks.indices)send(chunks[i],edge)
        send(moving,edge)
    }
    private fun inspect(){
        val c=d.player
        debug.clear()
        debug.frame(c.x,c.y,c.z,c.yaw,0.0,0.0)
        debug.box(0.0,c.height*.5,0.0,c.width,c.height,c.length,0x64ffed)
        val a=d.cam
        debug.line(c.x,c.y+c.height*.78,c.z,a.probeX,a.probeY,a.probeZ,0xff9b24)
        for(i in 0..3){
            val x=c.wx[i];val z=c.wz[i];val h=c.hits[i]
            val y=if(c.supported[i])h.y else c.wy[i]-c.radius
            debug.line(x,c.wy[i]+.65,z,x,y,z,0xf8e55b)
            if(c.supported[i])debug.line(x,y,z,x+h.nx,y+h.ny,z+h.nz,0x39fe72)
        }
        for(i in 0 until c.contacts){
            val x=c.contactX[i];val z=c.contactZ[i];val y=c.contactY[i]
            debug.line(x,y,z,x+c.normalX[i],y+c.normalY[i],z+c.normalZ[i],0xff2233)
        }
        glDisable(GL_DEPTH_TEST)
        glLineWidth(3f);send(debug,true);glLineWidth(1f)
        glEnable(GL_DEPTH_TEST)
    }
    private fun mix(a:Double,b:Double)=Pose.mix(a,b,d.blend).toFloat()
    override fun onDrawFrame(gl:GL10?){
        val start=System.nanoTime()
        synchronized(d){
            val a=d.cam
            Matrix.setLookAtM(view,0,mix(a.px,a.x),mix(a.py,a.y),mix(a.pz,a.z),
                mix(a.ptx,a.tx),mix(a.pty,a.ty),mix(a.ptz,a.tz),0f,1f,0f)
            Matrix.multiplyMM(pv,0,proj,0,view,0)
            glUniformMatrix4fv(mat,1,false,pv,0)
            calls=0;faces=0;objects=0
            val wire=d.mode==Drive.WIRE||d.mode==Drive.COLLISION
            if(wire)glClearColor(.035f,.09f,.14f,1f) else glClearColor(.58f,.78f,.85f,1f)
            glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
            moving.clear()
            for(i in 0 until d.count)d.last[i].draw(moving,d.cars[i],d.blend,if(i==0)0xff6637 else 0x47b8ac)
            if(wire){
                glUniform4f(tint,.035f,.09f,.14f,1f)
                glEnable(GL_POLYGON_OFFSET_FILL);glPolygonOffset(1f,2f)
                all(false);glDisable(GL_POLYGON_OFFSET_FILL)
                glUniform4f(tint,.34f,.94f,.9f,.48f)
                if(d.through)glDisable(GL_DEPTH_TEST)
                all(true);glEnable(GL_DEPTH_TEST)
            }else{
                glUniform4f(tint,0f,0f,0f,0f)
                all(false)
            }
            if(d.mode==Drive.COLLISION||d.overlay)inspect()
            val c=d.player
            perf.frame(d.ticks,d.simUs,(System.nanoTime()-start)/1000,d.clock.dropped,
                if(d.screen==0)Drive.MODES[d.mode] else "paused",d.count-1,c.x,c.y,c.z,c.speed(),objects,faces,calls,c.deck,d.flags,d.blend)
            d.flags=0;d.simUs=0
        }
    }
}
