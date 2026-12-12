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
    private val cubeI = shortArrayOf(
        0, 1, 2, 0, 2, 3, 4, 6, 5, 4, 7, 6, 8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15, 16, 17, 18, 16, 18, 19, 20, 22, 21, 20, 23, 22
    )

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
            uniform vec3 center,size;
            varying mediump vec3 face;
            void main(){
                gl_Position=PV*vec4(P*size+center,1.);
                face=vec3(dot(P.xz,size.xz),P.y,size.y>2.?-L.x:L.x);
            }
        """)
        val fs=shader(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            varying vec3 face;
            uniform vec3 color;
            void main(){
                vec3 base=color*abs(face.z);
                // Rows of office lights on the background silhouettes. Leave
                // the plinth dark so its windows cannot be counted as floors.
                if(face.z<-.42 && face.z>-.95 && color.b>.46){
                    vec2 cell=vec2(face.x*2.85,face.y*21.);
                    vec2 uv=fract(cell);
                    if(uv.x>.28 && uv.x<.75 && uv.y>.28 && uv.y<.57){
                        float bank=fract(dot(floor(cell),vec2(.43,.19)));
                        if(bank>.42)base=mix(base,vec3(.63,.80,1.),.34);
                    }
                }
                if(face.z>0. && face.z<.95){
                    float row=fract(face.x*1.7);
                    if(abs(face.y)<.23 && row>.16 && row<.77)
                        base=mix(base,vec3(1.,.88,.59),.83);
                    if(face.y>.34) base*=.52;
                }
                gl_FragColor=vec4(base,1.);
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
