package com.ksu.phonegames.kart_time

import android.opengl.GLES20.*
import com.ksu.phonegames.core.mesh.Mesh
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal enum class Screen { GARAGE, COUNTDOWN, DRIVE, PAUSE, RESULTS }

internal class GameRenderer(
    private val onLap: (Int, Double, Int) -> Unit,
    private val onCue: (Cue) -> Unit
) : GLSurfaceView.Renderer {
    val circuits = Array(3) { Circuit.create(it) }
    var level = 0
        private set
    var race = KartRace(circuits.first(), false, 3, 0.0)
        private set
    var screen = Screen.GARAGE
        private set
    var countdown = 0.0
    var steer = 0.0
    var brake = false
    var message = ""
    private var messageTime = 0.0
    @Volatile private var last = 0L
    private var pending = 0.0
    private var camera = 0.0
    private var world: Mesh? = null
    private var worldIndex = -1
    private val kart = kartMesh()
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

    fun garage(index: Int) {
        screen = Screen.GARAGE
        level = index
        race = KartRace(circuits[index], false, 3, 0.0)
        clearInput()
    }

    fun restore(saved: KartRace) {
        saved.track = circuits[level]
        race = saved
        camera = saved.yaw
        screen = if (saved.finished()) Screen.RESULTS else Screen.PAUSE
    }

    fun start(school: Boolean, best: Double) {
        race = KartRace(circuits[level], school, if (school) 1 else 3, best)
        message = ""
        camera = 0.0
        pending = 0.0
        resume()
    }

    fun clearInput() {
        steer = 0.0
        brake = false
    }

    fun pause() {
        if (screen == Screen.DRIVE || screen == Screen.COUNTDOWN) {
            screen = Screen.PAUSE
            clearInput()
        }
    }

    fun resume() {
        clearInput()
        countdown = 3.0
        screen = Screen.COUNTDOWN
        last = 0L
        sampleStart = 0L
        onCue(Cue.TICK)
    }

    fun recover() {
        race.recover()
        camera = race.yaw
        flash("Back at gate   +2s")
        resume()
    }

    private fun flash(value: String) {
        message = value
        messageTime = 1.65
    }

    private fun step(dt: Double) {
        if (screen == Screen.COUNTDOWN) {
            val before = ceil(countdown)
            countdown -= dt
            if (countdown <= 0) {
                screen = Screen.DRIVE
                onCue(Cue.GO)
            } else if (ceil(countdown) != before) onCue(Cue.TICK)
            return
        }
        if (screen != Screen.DRIVE) return
        messageTime -= dt
        if (messageTime <= 0) message = ""
        pending += dt
        while (pending >= KartRace.STEP && !race.finished()) {
            pending -= KartRace.STEP
            val gate = race.nextGate
            val hits = race.hits
            val laps = race.laps
            race.step(steer, brake)
            if (race.hits != hits) onCue(Cue.CONTACT)
            if (race.laps != laps) {
                val seconds = race.times[laps]
                Log.i("KartTime", "course=$level school=${race.assisted} lap=${race.laps} seconds=$seconds hits=${race.hits}")
                if (!race.assisted) onLap(level, race.best, race.laps)
                if (race.finished()) {
                    screen = Screen.RESULTS
                    clearInput()
                    onCue(Cue.FINISH)
                } else {
                    flash("Lap ${race.laps}    %.2fs".format(seconds))
                    onCue(Cue.LAP)
                }
            } else if (gate != race.nextGate) {
                flash("Gate $gate/3    %.2fs".format(race.split))
                onCue(Cue.GATE)
            }
        }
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
                float haze = smoothstep(16., 82., gl_Position.w);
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
        kart.upload()
        world = null
        worldIndex = -1
        last = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0, 0, w, h)
        Matrix.perspectiveM(projection, 0, 72f, w.toFloat()/h, 0.12f, 120f)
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
            Log.i("KartTime", "course=$level fps=%.1f frames=$frames over34ms=$slowFrames maxMs=${worst/1000000}".format(fps))
            sampleStart = 0L
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0.0 else min(0.10, (now - last) / 1e9)
        val index: Int
        synchronized(this) {
            if (screen == Screen.DRIVE) measure(now)
            last = now
            step(dt)
            index = level
            val x = race.x.toFloat()
            val z = race.z.toFloat()
            val scene = screen == Screen.GARAGE || screen == Screen.RESULTS
            val yaw = Math.toDegrees(race.yaw).toFloat()
            if (scene) {
                Matrix.setLookAtM(view, 0, x + 1.49f, 1.02f, z + 2.08f, x, 0.04f, z, 0f, 1f, 0f)
            } else {
                val lead = if (race.wrongWay) 0.0 else race.upcomingTurn().coerceIn(-1.0, 1.0) * 0.18
                camera += KartRace.wrap(race.yaw + lead - camera) * (1 - exp(-dt * 13))
                val dx = sin(camera).toFloat()
                val dz = -cos(camera).toFloat()
                Matrix.setLookAtM(view, 0, x-dx*3.3f, 2.44f, z-dz*3.3f, x+dx*3.8f, 0.08f, z+dz*3.8f, 0f, 1f, 0f)
            }
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, 0f, z)
            Matrix.rotateM(model, 0, -yaw, 0f, 1f, 0f)
        }
        if (index != worldIndex) {
            world?.dispose()
            world = landscape(circuits[index], index).also { it.upload() }
            worldIndex = index
            last = 0L
        }
        when (index) {
            1 -> glClearColor(1f, 0.74f, 0.54f, 1f)
            2 -> glClearColor(0.59f, 0.82f, 0.82f, 1f)
            else -> glClearColor(0.40f, 0.77f, 0.99f, 1f)
        }
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        Matrix.multiplyMM(pv, 0, projection, 0, view, 0)
        glUniformMatrix4fv(transform, 1, false, pv, 0)
        world?.draw()
        Matrix.multiplyMM(mvp, 0, pv, 0, model, 0)
        glUniformMatrix4fv(transform, 1, false, mvp, 0)
        kart.draw()
    }
}
