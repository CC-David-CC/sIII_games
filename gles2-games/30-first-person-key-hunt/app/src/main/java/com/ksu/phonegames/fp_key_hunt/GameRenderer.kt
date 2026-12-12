package com.ksu.phonegames.fp_key_hunt

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.ksu.phonegames.core.mesh.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Static courtyard faces are uploaded once. Inventory and camera are copied
 * from the main thread without sharing mutable game state with GLES. */
internal class GameRenderer:GLSurfaceView.Renderer{
    private class Frame{
        var level=0
        var x=0f
        var z=0f
        var eye=0f
        var yaw=0f
        var key=false
        var gem=false
        var opening=0f
        var clock=0f
        var live=false
        fun read(other:Frame){
            level=other.level;x=other.x;z=other.z;eye=other.eye;yaw=other.yaw
            key=other.key;gem=other.gem;opening=other.opening;clock=other.clock;live=other.live
        }
    }
    private val pending=Frame()
    private val camera=Frame()
    fun update(g:Vault,open:Float,time:Float,active:Boolean)=synchronized(pending){
        pending.level=g.stage
        pending.x=g.x.toFloat()
        pending.z=g.z.toFloat()
        pending.eye=.75f+g.bob.toFloat()
        pending.yaw=g.angle.toFloat()
        pending.key=g.key
        pending.gem=g.gem
        pending.opening=open
        pending.clock=time
        pending.live=active
    }
    private val projection=FloatArray(16)
    private val view=FloatArray(16)
    private val vp=FloatArray(16)
    private val mvp=FloatArray(16)
    private var program=0
    private var matrix=0
    private var loaded=-1
    private lateinit var walls:Mesh
    private lateinit var door:Mesh
    private lateinit var key:Mesh
    private lateinit var gem:Mesh
    private var frames=0
    private var epoch=0L
    private var last=0L
    private var worst=0L
    private fun shader(type:Int,source:String):Int{
        val id=glCreateShader(type)
        glShaderSource(id,source)
        glCompileShader(id)
        val status=IntArray(1)
        glGetShaderiv(id,GL_COMPILE_STATUS,status,0)
        check(status[0]!=0){glGetShaderInfoLog(id)}
        return id
    }
    override fun onSurfaceCreated(gl:GL10?,cfg:EGLConfig?){
        val v=shader(GL_VERTEX_SHADER,"""
            attribute vec3 P;
            attribute vec3 C;
            uniform mat4 transform;
            varying lowp vec3 tint;
            void main(){
                gl_Position=transform*vec4(P,1.0);
                float haze=clamp((gl_Position.w-2.0)*.052,0.0,.58);
                tint=mix(C,vec3(.61,.75,.83),haze);
            }
        """)
        val f=shader(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            varying lowp vec3 tint;
            void main(){gl_FragColor=vec4(tint,1.0);}
        """)
        program=glCreateProgram()
        glAttachShader(program,v)
        glAttachShader(program,f)
        glBindAttribLocation(program,0,"P")
        glBindAttribLocation(program,1,"C")
        glLinkProgram(program)
        val status=IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,status,0)
        check(status[0]!=0){glGetProgramInfoLog(program)}
        glDeleteShader(v)
        glDeleteShader(f)
        matrix=glGetUniformLocation(program,"transform")
        glUseProgram(program)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST)
        // The inlay follows its stone backing in the same batch. A 16-bit
        // depth buffer can quantize both to the same value down a corridor.
        glDepthFunc(GL_LEQUAL)
        glClearColor(.49f,.77f,.91f,1f)
        key=brass().apply{upload()}
        gem=crystal().apply{upload()}
        loaded=-1
        epoch=0
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        glViewport(0,h*135/640,w,h*405/640)
        // The 0.245 m player radius keeps even the viewport corners off
        // the nearest wall. Save depth precision for small distant details.
        Matrix.perspectiveM(projection,0,78f,w*640f/(h*405f),.13f,28f)
    }
    private fun brass():Mesh{
        val m=Model()
        // Brass bow, shaft, fluted collar and two wards.
        for(i in 0..15){
            fun p(k:Int,r:Double):V=V(cos(k*PI/8)*r,.16+sin(k*PI/8)*r,0.0)
            m.quad(p(i,.175),p(i+1,.175),p(i+1,.098),p(i,.098),if(i%4==0)0xffef9e else 0xffc338)
        }
        m.box(0.0,-.31,0.0,.038,.34,.038,0xffcc42)
        m.box(0.0,-.066,0.0,.078,.055,.052,0xffea8d)
        m.box(.07,-.30,0.0,.08,.069,.03,0xffcc42)
        m.box(.05,-.18,0.0,.06,.05,.03,0xffcf50)
        return m.mesh()
    }
    private fun crystal():Mesh{
        val m=Model()
        for(i in 0..5){
            val a=V(.19*cos(i*PI/3),.055,.19*sin(i*PI/3))
            val b=V(.19*cos((i+1)*PI/3),.055,.19*sin((i+1)*PI/3))
            m.tri(a,b,V(0.0,.24,0.0),if(i%2==0)0x8fffff else 0x55c5ff)
            m.tri(a,b,V(0.0,-.24,0.0),if(i%2==0)0x3988ff else 0x3ccafa)
        }
        return m.mesh()
    }
    private fun build(room:Vault.Room){
        val stone=Model()
        val gate=Model()
        for(t in 0..143){
            val cx=t%12+.5
            val z=t/12+.5
            val ch=room.cells[t]
            if(!room.solid(t)){
                fun ground(r:Double,y:Double,c:Int){
                    stone.quad(V(cx-r,y,z-r),V(cx+r,y,z-r),V(cx+r,y,z+r),V(cx-r,y,z+r),c)
                }
                ground(.5,0.0,0x665865)
                ground(.485,.003,if((t+t/12)%2==0)0xeec791 else 0xdfaf83)
                // Low contact shadows follow the actual walls. Raised tiles catch the light.
                for(d in Vault.DIR)if(room.solid(t+d)){
                    val dx=d%12
                    val dz=d/12
                    fun edge(r:Double,u:Double)=V(cx+dx*r-dz*u,.006,z+dz*r+dx*u)
                    stone.quad(edge(.494,-.494),edge(.494,.494),edge(.397,.397),edge(.397,-.397),0xb57c64)
                }
                if(t==room.key||t==room.gem){
                    ground(.34,.008,0x695674)
                    ground(.3,.012,if(t==room.key)0xffce58 else 0x54d6f8)
                    ground(.25,.016,0x515374)
                }
                continue
            }
            val landmark=ch=='L'
            for(d in Vault.DIR){
                val near=t+d
                if(room.solid(near)||abs(t%12-near%12)>1)continue
                val nx=d%12
                val nz=d/12
                val light=when(d){1->.88;-1->.72;12->1.0;else->.81}
                fun p(u:Double,y:Double,offset:Double)=V(cx+nx*(.5+offset)-nz*u,y,z+nz*(.5+offset)+nx*u)
                fun strip(a:Double,b:Double,y:Double,h:Double,c:Int,offset:Double=.0,m:Model=stone){
                    m.quad(p(a,y,offset),p(b,y,offset),p(b,y+h,offset),p(a,y+h,offset),c,light)
                }
                if(ch=='D'){
                    strip(-.5,.5,0.0,1.74,0x16465a)
                    strip(-.4,.4,0.0,1.48,0x54d7a0,.003)
                    strip(-.39,.39,0.0,1.48,0x9c3544,.011,gate)
                    for(k in -3..3)strip(k*.11-.048,k*.11+.048,.025,1.425,0xd94c42,.014,gate)
                    for(k in intArrayOf(-1,1))strip(k*.45-.055,k*.45+.055,0.0,1.65,0xffc469,.016)
                    strip(-.5,.5,1.48,.13,0xffd78a,.02)
                    strip(-.38,.38,.64,.16,0x75283f,.018,gate)
                    strip(-.13,.13,.60,.25,0xffd264,.024,gate)
                    strip(-.038,.038,.66,.12,0x50244a,.03,gate)
                    continue
                }
                val h=if(landmark)2.4 else 1.65
                strip(-.5,.5,0.0,h,if(landmark)0x16445d else 0x907181)
                val tint=if(landmark)room.color else when(t%3){0->0xdd947a;1->0xe8a581;else->0xf2b991}
                for(k in 0..3){
                    val y=.18+k*.31
                    val cut=if(k%2==0).19 else -.19
                    strip(-.495,cut-.007,y,.298,tint,.004)
                    strip(cut+.007,.495,y,.298,tint,.004)
                    strip(-.488,cut-.014,y+.275,.022,if(landmark)0xbbf7ea else 0xffd4a6,.007)
                    strip(cut+.014,.488,y+.275,.022,if(landmark)0xbbf7ea else 0xffd4a6,.007)
                }
                strip(-.5,.5,.0,.16,0x4a4864,.009)
                strip(-.5,.5,.11,.033,room.color,.012)
                strip(-.5,.5,1.43,.17,room.color,.008)
                strip(-.5,.5,1.56,.044,0xffd277,.013)
                // Compass rose on each courtyard landmark. Other walls carry a
                // band of painted lozenges to read the turn rate at close range.
                if(!landmark)for(j in -1..1){
                    val x=j*.30
                    stone.quad(p(x-.066,1.495,.014),p(x,1.447,.014),
                        p(x+.066,1.495,.014),p(x,1.544,.014),0xffcf78,light)
                }
                if(landmark||t%4==1){
                    strip(-.235,.235,.43,.86,0x433555,.014)
                    strip(-.205,.205,.46,.80,room.color,.018)
                    val a=p(.0,1.08,.024)
                    val b=p(.135,.85,.024)
                    val c=p(.0,.64,.024)
                    val e=p(-.135,.85,.024)
                    stone.quad(a,b,c,e,0xffdf7c)
                    if(landmark){
                        for(i in 0..7){
                            fun ray(a:Double,r:Double)=p(sin(a)*r,.85+cos(a)*r,.027)
                            val angle=i*PI/4
                            stone.tri(ray(angle-.38,.08),ray(angle,.19),ray(angle+.38,.08),0xfff8b7)
                        }
                    }
                    strip(-.045,.045,.81,.09,0x955567,.029)
                }
            }
            if(landmark){
                stone.box(cx,2.28,z,.52,.14,.52,0xffcf83)
                stone.taper(cx,z,2.42,.81,.65,.65,.0,room.color,6)
                stone.taper(cx,z,3.17,.20,.07,.07,.45,0xffba44)
            }
        }
        walls=stone.mesh().apply{upload()}
        door=gate.mesh().apply{upload()}
    }
    private fun draw(mesh:Mesh){
        glUniformMatrix4fv(matrix,1,false,mvp,0)
        mesh.draw()
    }
    private fun floating(mesh:Mesh,t:Int,keyObject:Boolean){
        System.arraycopy(vp,0,mvp,0,16)
        Matrix.translateM(mvp,0,t%12+.5f,.73f+.045f*sin(camera.clock*3),t/12+.5f)
        val facing=if(keyObject)atan2(camera.x-(t%12+.5f),camera.z-(t/12+.5f))*57.2958f+sin(camera.clock*2)*24f else camera.clock*75
        Matrix.rotateM(mvp,0,facing,0f,1f,0f)
        draw(mesh)
    }
    override fun onDrawFrame(gl:GL10?){
        synchronized(pending){camera.read(pending)}
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        if(!camera.live){epoch=0;return}
        val room=Vault.ROOMS[camera.level]
        if(loaded!=camera.level){
            if(loaded>=0){walls.dispose();door.dispose()}
            build(room)
            loaded=camera.level
        }
        Matrix.setLookAtM(view,0,camera.x,camera.eye,camera.z,
            camera.x+sin(camera.yaw),camera.eye-.075f,camera.z-cos(camera.yaw),0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        System.arraycopy(vp,0,mvp,0,16)
        draw(walls)
        Matrix.translateM(mvp,0,0f,1.55f*camera.opening,0f)
        draw(door)
        if(!camera.key)floating(key,room.key,true)
        if(!camera.gem)floating(gem,room.gem,false)
        val now=System.nanoTime()
        if(epoch==0L){epoch=now;frames=0;worst=0}
        else{
            frames++
            worst=max(worst,now-last)
            if(now-epoch>=5000000000L){
                Log.i("Courtyard","fps=%.1f frames=$frames maxMs=${worst/1000000} GLES".format(frames*1e9/(now-epoch)))
                epoch=0
            }
        }
        last=now
    }
}
