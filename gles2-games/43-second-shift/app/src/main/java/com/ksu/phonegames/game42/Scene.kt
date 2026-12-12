package com.ksu.phonegames.game42

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal class Scene(private val d:Shift):GLSurfaceView.Renderer{
    val perf=Perf()
    @Volatile var vsync=0L
    // Guarded by the same Shift lock as the camera and the world.
    var drawPending=false
    private lateinit var display:android.opengl.EGLDisplay
    private lateinit var surface:android.opengl.EGLSurface
    private val proj=FloatArray(16)
    private val view=FloatArray(16)
    val pv=FloatArray(16)
    private var mat=0
    private var tint=0
    private val chunks=ArrayList<Batch>()
    private var vbo=IntArray(0)
    private fun publish(){
        vbo=IntArray(chunks.size*3)
        glGenBuffers(vbo.size,vbo,0)
        for(i in chunks.indices){
            val b=chunks[i]
            glBindBuffer(GL_ARRAY_BUFFER,vbo[3*i])
            b.vertices.position(0)
            glBufferData(GL_ARRAY_BUFFER,b.nv*16,b.vertices,GL_STATIC_DRAW)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,vbo[3*i+1])
            b.faces.position(0)
            glBufferData(GL_ELEMENT_ARRAY_BUFFER,b.nf*2,b.faces,GL_STATIC_DRAW)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,vbo[3*i+2])
            b.lines.position(0)
            glBufferData(GL_ELEMENT_ARRAY_BUFFER,b.nl*2,b.lines,GL_STATIC_DRAW)
        }
        glBindBuffer(GL_ARRAY_BUFFER,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,0)
    }
    private val crowd=Crowd()
    private val moving=Batch(60000,true)
    private val colors=intArrayOf(0xff6234,0x31b2a2,0xd14937,0xf7bc53,0x779ed5,0xe8dbbe,0x7babc2,0x29b4ae,0x9a655c)
    private val halo=Halo()
    private val sky=Batch(320,true)
    private var program=0
    private var fog=0
    private var opacity=0
    private val debug=Batch(10000,true)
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
    /** One repeating 8 m pavement tile. Mipmaps suppress shimmer at speed. */
    private fun asphalt(){
        val id=IntArray(1)
        glGenTextures(1,id,0)
        glBindTexture(GL_TEXTURE_2D,id[0])
        val tile=Batch.buffer(128*128)
        val seed=java.util.Random(42)
        for(y in 0..127)for(x in 0..127){
            val joint=if(x==0||y==0)23 else if(x==1||y==1)-10 else 0
            val tracks=if(x in 12..19||x in 44..51||x in 76..83||x in 108..115)9 else 0
            val fleck=seed.nextInt(43)
            tile.put((111+fleck-joint-tracks).toByte())
        }
        tile.position(0)
        glTexImage2D(GL_TEXTURE_2D,0,GL_LUMINANCE,128,128,0,GL_LUMINANCE,GL_UNSIGNED_BYTE,tile)
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
    }
    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY)
        asphalt()
        halo.create(::shader)
        val id=glCreateProgram()
        program=id
        glAttachShader(id,shader(GL_VERTEX_SHADER,"""
            attribute vec3 pos;
            attribute vec4 color;
            uniform mat4 pv;
            uniform vec4 tint;
            uniform float opacity;
            uniform float fog;
            varying lowp vec4 v;
            varying mediump vec3 stone;
            void main(){
                gl_Position=pv*vec4(pos,1.);
                stone=vec3(pos.xz*.125,(1.-color.a)*fog);
                vec3 lit=mix(color.rgb,tint.rgb,tint.a);
                v=vec4(mix(lit,mix(vec3(.99,.84,.67),vec3(.43,.40,.56),tint.a),fog*smoothstep(50.,335.,gl_Position.w)),opacity);
            }
        """))
        glAttachShader(id,shader(GL_FRAGMENT_SHADER,"""
            varying lowp vec4 v;
            varying mediump vec3 stone;
            uniform sampler2D road;
            void main(){
                lowp float grain=texture2D(road,stone.xy).r;
                gl_FragColor=vec4(v.rgb*(1.+stone.z*(grain-.5)),v.a);
            }
        """))
        glBindAttribLocation(id,0,"pos");glBindAttribLocation(id,1,"color")
        glLinkProgram(id)
        val ok=IntArray(1);glGetProgramiv(id,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0){glGetProgramInfoLog(id)}
        glUseProgram(id)
        mat=glGetUniformLocation(id,"pv");tint=glGetUniformLocation(id,"tint")
        fog=glGetUniformLocation(id,"fog")
        opacity=glGetUniformLocation(id,"opacity")
        glUniform1f(opacity,1f)
        glEnableVertexAttribArray(0);glEnableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL)
        if(chunks.isEmpty()){
            val grid=HashMap<Int,Batch>()
            fun chunk(x:Double,z:Double,detail:Boolean=false):Batch{
                val key=floor((x+250)/90).toInt()+floor((z+360)/90).toInt()*12+if(detail)256 else 0
                var b=grid[key]
                if(b==null||b.nv>3400){
                    b=Batch(5400);b.detail=detail
                    grid[key]=b;chunks.add(b)
                }
                return b
            }
            for(r in d.world.roads)chunk(r.x[0],r.z[0]).road(r)
            for(m in d.world.marks)chunk(m.x0,m.z0).stripe(m.x0,m.y0+.022,m.z0,m.x1,m.y1+.022,m.z1,m.width,m.color)
            for(s in d.world.solids){
                val b=chunk(s.x,s.z)
                b.frame(s.x,s.bottom,s.z,s.yaw,0.0,0.0)
                b.box(0.0,.5*(s.top-s.bottom),0.0,s.width,s.top-s.bottom,s.length,Harbor.paint(s))
                if(s.kind==World.BUILDING||s.name.startsWith("Sail"))Harbor.detail(chunk(s.x,s.z,true),s)
            }
            for(sign in d.world.signs)Harbor.sign(chunk(sign.x,sign.z,true),sign)
            val sea=chunk(0.0,120.0,true)
            Harbor.harbor(sea)
            sea.frame(0.0,-1.6,0.0,0.0,0.0,0.0)
            sea.box(0.0,0.0,0.0,1200.0,.1,1400.0,0x26839c)
        }
        publish()
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        display=android.opengl.EGL14.eglGetCurrentDisplay()
        surface=android.opengl.EGL14.eglGetCurrentSurface(android.opengl.EGL14.EGL_DRAW)
        glViewport(0,0,w,h)
        Matrix.perspectiveM(proj,0,78f,w.toFloat()/h,.18f,530f)
        perf.surface(w,h)
    }
    private fun send(b:Batch,edge:Boolean){
        if(b.nv==0)return
        b.publish(edge)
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
        for(i in chunks.indices){
            val b=chunks[i]
            if((b.detail&&(d.mode==0||d.quality==0))||!b.visible(pv)||b.nv==0)continue
            glBindBuffer(GL_ARRAY_BUFFER,vbo[i*3])
            glVertexAttribPointer(0,3,GL_FLOAT,false,16,0)
            glVertexAttribPointer(1,4,GL_UNSIGNED_BYTE,true,16,12)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,vbo[i*3+if(edge)2 else 1])
            glDrawElements(if(edge)GL_LINES else GL_TRIANGLES,if(edge)b.nl else b.nf,GL_UNSIGNED_SHORT,0)
            if(!edge){faces+=b.nf/3;objects+=b.objects}
            calls++
        }
        glBindBuffer(GL_ARRAY_BUFFER,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,0)
        send(moving,edge)
    }
    private fun inspect(){
        val c=d.player
        debug.clear()
        debug.frame(c.x,c.y,c.z,c.yaw,0.0,0.0)
        debug.box(0.0,c.height*.5,0.0,c.width,c.height,c.length,0x64ffed)
        for(i in 0 until c.candidates)debug.solid(c.nearby[i])
        for(i in 1 until d.count){
            val o=d.cars[i]
            debug.frame(o.x,o.y,o.z,o.yaw,0.0,0.0)
            debug.box(0.0,o.height*.5,0.0,o.width,o.height,o.length,0xf9ae50)
        }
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
            drawPending=false
            val a=d.cam
            Matrix.setLookAtM(view,0,mix(a.px,a.x),mix(a.py,a.y),mix(a.pz,a.z),
                mix(a.ptx,a.tx),mix(a.pty,a.ty),mix(a.ptz,a.tz),0f,1f,0f)
            Matrix.multiplyMM(pv,0,proj,0,view,0)
            glUniformMatrix4fv(mat,1,false,pv,0)
            calls=0;faces=0;objects=0
            val wire=d.mode==1||d.mode==2
            if(wire)glClearColor(.035f,.09f,.14f,1f) else glClearColor(.58f,.78f,.85f,1f)
            glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
            moving.clear()
            glUniform1f(fog,if(d.mode==3).74f else 0f)
            for(i in 0 until d.count){
                val c=d.cars[i]
                val dist=(c.x-a.x)*(c.x-a.x)+(c.z-a.z)*(c.z-a.z)
                val w=pv[3]*c.x+pv[7]*c.y+pv[11]*c.z+pv[15]
                if(i!=d.follow&&abs(pv[0]*c.x+pv[4]*c.y+pv[8]*c.z+pv[12])>w+11)continue
                if(dist>33000)continue
                if(i==1||i==2){
                    val responding=if(d.reviewing)d.city.history.responding(d.frame,i) else d.city.responding(i)
                    Patrol.draw(moving,d.last[i],c,d.blend,dist<1350,!d.quiet&&responding,d.ticks)
                }else d.last[i].draw(moving,c,d.blend,colors[i%colors.size],dist<1350)
            }
            crowd.draw(moving,d,pv)
            if(wire){
                glUniform4f(tint,.035f,.09f,.14f,1f)
                glEnable(GL_POLYGON_OFFSET_FILL);glPolygonOffset(1f,2f)
                all(false);glDisable(GL_POLYGON_OFFSET_FILL)
                glUniform4f(tint,.34f,.94f,.9f,.48f)
                all(true);glEnable(GL_DEPTH_TEST)
            }else{
                if(d.city.shift in 8..10)glUniform4f(tint,.08f,.15f,.34f,.38f) else glUniform4f(tint,0f,0f,0f,0f)
                all(false)
            }
            glUniform1f(fog,0f)
            if(d.mode==3){
                sky.clear()
                Harbor.sky(sky,a,d.city.shift in 8..10)
                send(sky,false)
                val triangles=if(d.quality<2||d.reviewing)0 else halo.draw(d,pv,program)
                if(triangles>0){calls++;faces+=triangles;objects+=triangles/2}
            }
            if(d.mode==2)inspect()
            val c=d.player
            if(vsync>0)android.opengl.EGLExt.eglPresentationTimeANDROID(display,surface,vsync+53_000_000L)
            perf.frame(d.clock.ticks,d.simUs,(System.nanoTime()-start)/1000,d.clock.dropped,
                if(d.screen==0)d.modes[d.mode] else "paused",d.city.driver.count{it>=0},c.x,c.y,c.z,c.speed(),objects,faces,calls,c.deck,(if(d.follow<0)1 else 2)+(if(d.city.pursuit)4 else 0)+(if(d.city.stage in 1..4)8 else 0),d.blend)
            d.simUs=0
        }
    }
}
