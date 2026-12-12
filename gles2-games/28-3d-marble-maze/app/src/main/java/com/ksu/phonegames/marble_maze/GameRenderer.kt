package com.ksu.phonegames.marble_maze

import android.opengl.*
import android.opengl.GLES20.*
import com.ksu.phonegames.core.mesh.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal class GameRenderer:GLSurfaceView.Renderer{
    private var x=0f
    private var z=0f
    private var level=0
    private var active=false
    private var last=0L
    private var count=0
    private var matrix=0
    private var offset=0
    private val pv=FloatArray(16)
    private val view=FloatArray(16)
    private val proj=FloatArray(16)
    private val wood=intArrayOf(0xd69858,0x77b6b0,0x8da2cc,0xdd966d,0x97b991,0xad8ebe)
    private val boards=Array(6){build(it)}
    private fun build(i:Int):Mesh{
        val m=Model()
        m.box(0.0,-.4,0.0,5.0,.37,5.0,0x422838)
        for(k in 0..9)m.box(0.0,-.03,k-4.5,4.6,.03,.498,wood[i]-if(k%2==0)0x0c0c0c else 0)
        fun rail(x:Double,z:Double,w:Double,h:Double){
            m.box(x,0.0,z,w,.36,h,0x44304a)
            m.box(x,.36,z,w,.04,h,0xffda88)
            m.box(x,.4,z,w-.05,.02,h-.05,0x844a46)
        }
        for(j in listOf(-4.75,4.75)){
            rail(j,0.0,.25,4.5)
            rail(0.0,j,5.0,.25)
            for(k in listOf(-4.75,4.75)){
                m.taper(j,k,.43,.02,.13,.13,.92,0xffda88)
                m.box(j,.455,k,.078,.01,.019,0x824648)
            }
            for(k in -4..4){
                val size=if(k%2==0).075 else .042
                m.box(j,.425,k.toDouble(),size,.01,.021,0xffd585)
                m.box(k.toDouble(),.425,j,.021,.01,size,0xffd585)
            }
        }
        for(a in Roll.WALLS[i])rail(a[0],a[1],a[2],a[3])
        fun disc(x:Double,z:Double,r:Double,y:Double,c:Int){
            m.taper(x,z,y,.008,r,r,1.0,c,32)
        }
        for(a in Roll.PITS[i]){
            disc(a[0],a[1],.59,.012,0xdf4051)
            disc(a[0],a[1],.49,.025,0x1c142c)
            // Brass hazard stripes distinguish the pits from the goal by shape.
            for(k in 0..7){
                val yaw=k*PI/4
                fun rim(angle:Double,r:Double)=V(a[0]+cos(angle)*r,.026,a[1]+sin(angle)*r)
                m.quad(rim(yaw,.49),rim(yaw+.24,.49),
                    rim(yaw+.39,.584),rim(yaw+.14,.584),0xffcb70)
            }
        }
        val goal=Roll.POINTS[i]
        disc(goal[2],goal[3],.67,.01,0x156552)
        disc(goal[2],goal[3],.52,.022,0x73ffcd)
        disc(goal[2],goal[3],.31,.036,0x157768)
        return m.mesh()
    }
    private val ball=Model().apply{
        taper(0.0,0.0,.044,.005,.31,.31,1.0,0x624239,20)
        fun point(k:Int,j:Int):V{
            val a=k*PI/12
            val b=j*PI/10
            return V(Roll.R*sin(a)*cos(b),Roll.R*(1+cos(a))+.045,Roll.R*sin(a)*sin(b))
        }
        for(k in 0..11)for(j in 0..19){
            val a=point(k,j)
            val light=max(0.0,(-a.x*.5+(a.y-.345)*.8-a.z*.3)/Roll.R)
            quad(a,point(k+1,j),point(k+1,j+1),point(k,j+1),
                if(light>.93)0xfffbe1 else if(k==6)0xffcf76 else 0x245fff,.38+.62*light)
        }
    }.mesh()
    @Synchronized fun submit(r:Roll,playing:Boolean){
        level=r.level;x=r.x.toFloat();z=r.z.toFloat();active=playing
    }
    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        val p=glCreateProgram()
        fun shader(type:Int,code:String){
            val s=glCreateShader(type)
            glShaderSource(s,code);glCompileShader(s)
            glAttachShader(p,s);glDeleteShader(s)
        }
        shader(GL_VERTEX_SHADER,"attribute vec3 v,c; uniform vec3 delta; uniform mat4 pv; varying mediump vec3 hue; void main(){hue=c;gl_Position=pv*vec4(v+delta,1.);}")
        shader(GL_FRAGMENT_SHADER,"precision mediump float; varying vec3 hue; void main(){gl_FragColor=vec4(hue,1.);}")
        glBindAttribLocation(p,0,"v");glBindAttribLocation(p,1,"c")
        glLinkProgram(p)
        val ok=IntArray(1)
        glGetProgramiv(p,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0){glGetProgramInfoLog(p)}
        glUseProgram(p)
        matrix=glGetUniformLocation(p,"pv");offset=glGetUniformLocation(p,"delta")
        glEnableVertexAttribArray(0);glEnableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST)
        glClearColor(.08f,.105f,.18f,1f)
        for(b in boards)b.upload()
        ball.upload()
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        glViewport(0,0,w,h)
        Matrix.perspectiveM(proj,0,55f,w.toFloat()/h,1f,60f)
        // Positive Z is toward the bottom edge. Camera right is positive X.
        Matrix.setLookAtM(view,0,0f,18f,7f,0f,0f,.25f,0f,1f,0f)
        Matrix.multiplyMM(pv,0,proj,0,view,0)
    }
    @Synchronized override fun onDrawFrame(gl:GL10?){
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUniformMatrix4fv(matrix,1,false,pv,0)
        glUniform3f(offset,0f,0f,0f)
        boards[level].draw()
        glUniform3f(offset,x,0f,z)
        ball.draw()
        if(active){
            val now=System.nanoTime()
            if(last==0L){last=now;count=0}
            else if(++count>0 && now-last>=5000000000L){
                android.util.Log.i("Roll","fps="+count*1000000000L/(now-last)+" frames="+count)
                last=0
            }
        }else last=0
    }
}
