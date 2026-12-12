package com.ksu.phonegames.thermal_glider

import android.opengl.GLES20.*
import com.ksu.phonegames.core.mesh.Mesh
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal enum class Screen { HANGAR, READY, FLIGHT, PAUSE, RESULT }

internal class GameRenderer(
    private val onWin: (Int,Int) -> Unit,
    private val sound: (Cue) -> Unit
) : GLSurfaceView.Renderer {
    var screen = Screen.HANGAR
        private set
    var flight = Flight(0)
        private set
    val level get() = flight.level
    var stick = 0.0
    var nose = 0.0
    var count = 0.0
    private var pending = 0.0
    private var last = 0L
    private var camera = 0.0
    private val plane = sailplane()
    private class Chunk(val mesh: Mesh,val x: Double,val z: Double,val radius: Double)
    private val terrain = ArrayList<Chunk>()
    private val active = ArrayList<Mesh>()
    private val future = ArrayList<Mesh>()
    private var worldIndex = -1
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val pv = FloatArray(16)
    private val mvp = FloatArray(16)
    private var transform = 0
    private var program = 0
    private var frames = 0
    private var sampleStart = 0L
    private var slowFrames = 0
    private var worst = 0L


    fun select(index: Int) {
        clearInput()
        screen = Screen.HANGAR
        camera = 0.0
        flight = Flight(index)
    }

    fun restore(saved: Flight) {
        flight = saved
        camera = saved.yaw
        screen = if (saved.done()) Screen.RESULT else Screen.PAUSE
    }

    fun start() {
        select(level)
        pending = 0.0
        resume()
    }

    fun clearInput() {
        stick = 0.0
        nose = 0.0
    }

    fun pause() {
        if (screen == Screen.FLIGHT || screen == Screen.READY) screen = Screen.PAUSE
        clearInput()
    }

    fun resume() {
        count = 3.0
        screen = Screen.READY
        last = 0L
        sampleStart = 0L
        clearInput()
    }

    private fun step(dt: Double) {
        if (screen == Screen.READY) {
            count -= dt
            if (count<=0) {
                screen = Screen.FLIGHT
                sound(Cue.LAUNCH)
            }
            return
        }
        val f = flight
        if (screen != Screen.FLIGHT) return
        pending += dt
        while (pending >= Flight.STEP && !f.done()) {
            pending -= Flight.STEP
            val gate = f.passed
            val lift = f.lift
            f.step(stick,nose)
            if (f.done()) {
                screen = Screen.RESULT
                clearInput()
                if (f.won) onWin(level,f.score)
                sound(if(f.won) Cue.FINISH else Cue.DOWN)
                Log.i("Soaring","flight=$level rings=${f.passed} won=${f.won} score=${f.score} seconds=${f.elapsed}")
            } else if (gate!=f.passed) sound(Cue.GATE)
            else if (!lift && f.lift) sound(Cue.LIFT)
        }
    }

    private fun landscape(index: Int) {
        terrain.forEach { it.mesh.dispose() }
        active.forEach { it.dispose() }
        future.forEach { it.dispose() }
        active.clear()
        future.clear()
        terrain.clear()
        val r = Route.ALL[index]
        fun chunk(mesh: Mesh,x: Double=.0,z: Double=.0,radius: Double=400.0) {
            mesh.upload()
            terrain.add(Chunk(mesh,x,z,radius))
        }
        chunk(ocean(r))
        if (r.landing) {
            chunk(island(r.stripX,r.stripZ-18,21.0,28.0,index),r.stripX,r.stripZ-18,33.0)
            chunk(field(r),r.stripX,r.stripZ-18,21.0)
        }
        for (i in 0..12) {
            val x = (if (i%2==0) -1 else 1)*(32+14*sin(i*37.4+index))
            val z = 6-i*15.0
            if (r.landing && z<r.stripZ+30) continue
            chunk(island(x,z,11+4*cos(i*7.2),14.0,index),x,z,19.0)
        }
        chunk(updraft(r),r.liftX,r.liftZ,18.0)
        for(g in r.gates) {
            active.add(hoop(g,0xff9b12).apply { upload() })
            future.add(hoop(g,0x7198af).apply { upload() })
        }
        worldIndex = index
    }

    private fun shader(type: Int, source: String): Int {
        val id = glCreateShader(type)
        glShaderSource(id, source)
        glCompileShader(id)
        val ok = IntArray(1)
        glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
        check(ok[0] == GL_TRUE) { glGetShaderInfoLog(id) }
        return id
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val vertex = shader(GL_VERTEX_SHADER, """
            attribute vec3 position;
            attribute vec3 color;
            uniform mat4 transform;
            varying vec3 tint;
            void main() {
                gl_Position = transform * vec4(position, 1.);
                float haze = smoothstep(32., 142., gl_Position.w);
                tint = mix(color, vec3(.78,.87,.92), .8 * haze);
            }
        """)
        val fragment = shader(GL_FRAGMENT_SHADER, """
            precision mediump float;
            varying vec3 tint;
            void main() { gl_FragColor = vec4(tint, 1.); }
        """)
        program = glCreateProgram()
        glAttachShader(program, vertex)
        glAttachShader(program, fragment)
        glBindAttribLocation(program, 0, "position")
        glBindAttribLocation(program, 1, "color")
        glLinkProgram(program)
        glDeleteShader(vertex)
        glDeleteShader(fragment)
        val ok = IntArray(1)
        glGetProgramiv(program, GL_LINK_STATUS, ok, 0)
        check(ok[0] == GL_TRUE) { glGetProgramInfoLog(program) }
        transform = glGetUniformLocation(program, "transform")
        glUseProgram(program)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST)
        plane.upload()
        active.clear()
        future.clear()
        terrain.clear()
        worldIndex = -1
        last = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0, 0, w, h)
        Matrix.perspectiveM(projection, 0, 67f, w.toFloat()/h, 1.0f, 190f)
    }

    private fun measure(now: Long) {
        if (sampleStart == 0L) {
            sampleStart = now
            frames = 0
            slowFrames = 0
            worst = 0
            return
        }
        frames++
        worst = max(worst, now - last)
        if (now - last > 34_000_000) slowFrames++
        if (now - sampleStart >= 5_000_000_000L) {
            val fps = frames * 1e9 / (now - sampleStart)
            Log.i("Soaring", "flight=$level fps=%.1f frames=$frames over34ms=$slowFrames maxMs=${worst/1000000}".format(fps))
            sampleStart = 0L
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val index: Int
        val passed: Int
        val x: Double
        val z: Double
        val dx: Double
        val dz: Double
        synchronized(this) {
            val dt = if (last==0L) 0.0 else min(.10,(now-last)/1e9)
            if (screen==Screen.FLIGHT) measure(now)
            last=now
            step(dt)
            val f=flight
            index=level
            passed=f.passed
            x=f.x
            z=f.z
            val y=f.y.toFloat()
            camera += Flight.wrap(f.yaw-camera)*(1-exp(-dt*9))
            dx=sin(camera)
            dz=-cos(camera)
            val px=x.toFloat()
            val pz=z.toFloat()
            if (screen==Screen.HANGAR) {
                Matrix.setLookAtM(view,0,px+2.4f,y+1.55f,pz-3.85f,px,y-.04f,pz,0f,1f,0f)
            } else {
                val vertical = (f.vertical*.35).toFloat()
                Matrix.setLookAtM(view,0,(x-dx*6).toFloat(),y+1.95f-vertical,(z-dz*6).toFloat(),
                    (x+dx*7).toFloat(),y-.55f+vertical,(z+dz*7).toFloat(),0f,1f,0f)
            }
            Matrix.setIdentityM(model,0)
            Matrix.translateM(model,0,px,y,pz)
            Matrix.rotateM(model,0,-Math.toDegrees(f.yaw).toFloat(),0f,1f,0f)
            Matrix.rotateM(model,0,Math.toDegrees(atan2(f.vertical,f.speed)).toFloat(),1f,0f,0f)
            Matrix.rotateM(model,0,(-f.bank*44.69).toFloat(),0f,0f,1f)
        }
        if (worldIndex!=index) landscape(index)
        if (index==4) glClearColor(1f,.69f,.49f,1f)
        else glClearColor(.40f,.76f,.96f,1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        Matrix.multiplyMM(pv,0,projection,0,view,0)
        glUniformMatrix4fv(transform,1,false,pv,0)
        // Draw flat map layers in painter order. The S III has only 16 bits
        // of depth here, too little for centimetre offsets at the horizon.
        glDepthMask(false)
        for (i in terrain.indices) {
            if (i==terrain.lastIndex) glDepthMask(true)
            val c=terrain[i]
            val forward=(c.x-x)*dx+(c.z-z)*dz+6
            val across=abs((c.x-x)*dz-(c.z-z)*dx)
            if (forward+c.radius>0 && forward-c.radius<190 && across<forward*.48+1.25*c.radius) c.mesh.draw()
        }
        glDepthMask(true)
        for (i in passed until active.size) {
            if (i==passed) active[i].draw() else future[i].draw()
        }
        Matrix.multiplyMM(mvp,0,pv,0,model,0)
        glUniformMatrix4fv(transform,1,false,mvp,0)
        plane.draw()
    }
}
