package com.ksu.phonegames.stack_skyline

import android.opengl.*
import android.opengl.GLES20.*
import java.nio.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

internal class GameRenderer:GLSurfaceView.Renderer {
    private val cubeV = floatArrayOf(
        -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f,
        -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
        0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
        0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, -0.5f,
        -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f
    )
    private val cubeT = floatArrayOf(
        1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f,
        0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f,
        0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f,
        0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f,
        0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f,
        0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f
    )
    // Fixed orthographic camera always sees top, +Z and +X.
    private val cubeI = shortArrayOf(
        0, 1, 2, 0, 2, 3, 8, 9, 10, 8, 10, 11, 12, 13, 14, 12, 14, 15
    )

    // Generate a small repeating facade once per GL context. RGB adds light,
    // alpha scales the underlying wall. All three styles use the same draw.
    private fun windows(){
        val pixels=ByteBuffer.allocateDirect(128*256*4)
        for(y in 0..255)for(x in 0..127){
            val row=y-8
            val cell=x/16
            val u=x%16
            val rgb=when{
                // 21 storeys of cool office windows, eight columns per repeat.
                row in 0..167 && row%8 in 2..4 && u in 4..11 &&
                    (cell*3+row/8*5)%8>=3 -> 0x374557a8
                // Warm windows and the seam below the next playable floor.
                y in 201..230 && u in 3..12 -> 0xd4ba7d2b.toInt()
                y in 238..248 -> 0x00000085
                else -> 0x000000ff
            }
            pixels.put((rgb ushr 24).toByte()).put((rgb ushr 16).toByte())
                  .put((rgb ushr 8).toByte()).put(rgb.toByte())
        }
        pixels.position(0)
        val handle=IntArray(1)
        glGenTextures(1,handle,0)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D,handle[0])
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_REPEAT)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,128,256,0,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
    }

    private fun FloatArray.buffer()=ByteBuffer.allocateDirect(size*4).order(ByteOrder.nativeOrder())
        .asFloatBuffer().apply{put(this@buffer);position(0)}
    private val positions=cubeV.buffer()
    private val light=cubeT.buffer()
    private val indices=ByteBuffer.allocateDirect(cubeI.size*2).order(ByteOrder.nativeOrder())
        .asShortBuffer().apply{put(cubeI);position(0)}
    private val view=FloatArray(16)
    private val projection=FloatArray(16)
    private val pv=FloatArray(16)
    private var matrix=0
    private var center=0
    private var size=0
    private var color=0
    private val palette=intArrayOf(0x408da6,0x7a7ac7,0xc05f78,0x308e91,0x9166ba)
    private var tower=Tower(0,false)
    private var playing=false
    private var count=0
    private var epoch=0L
    @Synchronized fun submit(t:Tower,active:Boolean){
        // Copy to the GL thread's reusable snapshot. No touch mutates a drawn array.
        if(tower.level!=t.level)tower=Tower(t.level,false)
        playing=active
        tower.n=t.n
        tower.offset=t.offset
        tower.flash=t.flash
        tower.lost=t.lost
        for(i in 0..t.n){
            tower.x[i]=t.x[i];tower.z[i]=t.z[i]
            tower.w[i]=t.w[i];tower.d[i]=t.d[i]
        }
    }
    private fun shader(type:Int,code:String):Int{
        val id=glCreateShader(type)
        glShaderSource(id,code)
        glCompileShader(id)
        val ok=IntArray(1)
        glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
        check(ok[0]!=0){glGetShaderInfoLog(id)}
        return id
    }
    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        glEnable(GL_DEPTH_TEST)
        val program=glCreateProgram()
        val vs=shader(GL_VERTEX_SHADER,"""
            attribute vec3 P,L;
            uniform mat4 PV;
            uniform vec3 center,size,color;
            varying mediump vec2 uv;
            varying lowp vec3 wall;
            void main(){
                gl_Position=PV*vec4(P*size+center,1.);
                wall=color*L.x;
                float x=dot(P.xz,size.xz);
                uv=vec2(0.,.01);
                if(L.x<.95){
                    if(size.y<=2.) uv=vec2(x*1.7/8.,(216.+P.y*64.)/256.);
                    else if(color.b>.46) uv=vec2(x*2.85/8.,(92.+P.y*168.)/256.);
                }
            }
        """)
        val fs=shader(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            varying mediump vec2 uv;
            varying lowp vec3 wall;
            uniform sampler2D facade;
            void main(){
                lowp vec4 lamp=texture2D(facade,uv);
                gl_FragColor=vec4(wall*lamp.a+lamp.rgb,1.);
            }
        """)
        glAttachShader(program,vs);glAttachShader(program,fs)
        glBindAttribLocation(program,0,"P")
        glBindAttribLocation(program,1,"L")
        glLinkProgram(program)
        val ok=IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0){glGetProgramInfoLog(program)}
        glDeleteShader(vs);glDeleteShader(fs)
        glUseProgram(program)
        windows()
        glUniform1i(glGetUniformLocation(program,"facade"),0)
        matrix=glGetUniformLocation(program,"PV")
        center=glGetUniformLocation(program,"center")
        size=glGetUniformLocation(program,"size")
        color=glGetUniformLocation(program,"color")
        glEnableVertexAttribArray(0);glEnableVertexAttribArray(1)
        glVertexAttribPointer(0,3,GL_FLOAT,false,0,positions)
        glVertexAttribPointer(1,3,GL_FLOAT,false,0,light)
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        glViewport(0,0,w,h)
        // Opaque HUD panels hide the top and bottom in every scene.
        glEnable(GL_SCISSOR_TEST)
        glScissor(0,h*184/640,w,h*366/640)
        val half=6.45f*h/w
        Matrix.orthoM(projection,0,-6.45f,6.45f,-half,half,1f,80f)
    }
    private fun box(x:Double,y:Double,z:Double,w:Double,h:Double,d:Double,rgb:Int){
        glUniform3f(center,x.toFloat(),y.toFloat(),z.toFloat())
        glUniform3f(size,w.toFloat(),h.toFloat(),d.toFloat())
        glUniform3f(color,(rgb shr 16)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f)
        glDrawElements(GL_TRIANGLES,cubeI.size,GL_UNSIGNED_SHORT,indices)
    }
    @Synchronized override fun onDrawFrame(gl:GL10?){
        val t=tower
        val n=t.n
        val x=t.x[n].toFloat()
        val z=t.z[n].toFloat()
        val y=n*.72f-1.55f
        Matrix.setLookAtM(view,0,x+15,y+14,z+15,x,y,z,0f,1f,0f)
        Matrix.multiplyMM(pv,0,projection,0,view,0)
        glUniformMatrix4fv(matrix,1,false,pv,0)
        glClearColor(.13f,.17f+.018f*t.level,.33f,1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        for(j in -5..5){
            val roof=y-2.5+((j+7)*17%7)*.58
            box(-6.0+j*.83,roof-7,-6.0-j*.83,1.1,14.0,1.1,0x494e80)
            if(j%2==0)box(-6.0+j*.83,roof+.15,-6.0-j*.83,.12,.3,.12,0xff8e80)
        }
        box(0.0,-5.3,0.0,4.1,10.0,4.1,0x31445d)
        for(i in 0..n){
            val rgb=if(i==n && t.flash>.38)0xffcb72 else palette[(i+t.level)%5]
            box(t.x[i],i*.72,t.z[i],t.w[i],.72,t.d[i],rgb)
        }
        if(t.won()){
            val roof=n*.72+.36
            box(t.x[n],roof+.47,t.z[n],.075,.94,.075,0xffcb72)
            box(t.x[n]+.34,roof+.74,t.z[n],.68,.38,.09,0xff675a)
            box(t.x[n],roof+1.01,t.z[n],.16,.16,.16,0xffefb6)
        }else if(!t.lost){
            val dx=if(t.alongX())t.offset else 0.0
            box(t.x[n]+dx,(n+1)*.72,t.z[n]+t.offset-dx,t.w[n],.72,t.d[n],0x8bffe5)
        }
        if(playing){
            val now=System.nanoTime()
            if(epoch==0L){count=0;epoch=now}
            else if(++count>0 && now-epoch>=5000000000L){
                android.util.Log.i("Sky","fps="+count*1000000000L/(now-epoch)+" frames="+count)
                epoch=0
            }
        }else epoch=0
    }
}
