package com.ksu.phonegames.one_button_platformer

import com.ksu.phonegames.core.Session
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 13 One-Button Platformer: the runner advances on its own; a tap while grounded
 * jumps. World coordinates with a follow camera, only the visible course drawn.
 * Gravity and forward speed advance on a fixed 1/120 s step; landing happens when
 * the feet cross a platform top while descending. A fall restarts the course.
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec3 vColor;
        varying vec3 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vColorVar;
        void main() {
            gl_FragColor = vec4(vColorVar, 1.0);
        }
    """.trimIndent()

    private class Plat(val x0: Float, val x1: Float, val top: Float)

    // Course 1 opens with a single readable gap; course 2 climbs through
    // raised platforms; course 3 alternates low and high landings.
    private val courses = listOf(
        listOf(Plat(0f, 10f, 0f), Plat(12.5f, 22f, 0f)),
        listOf(Plat(0f, 6f, 0f), Plat(8f, 12f, 0.8f),
            Plat(14f, 18f, 1.6f), Plat(20f, 26f, 1.6f)),
        listOf(Plat(0f, 5f, 0f), Plat(7f, 10f, 1.5f), Plat(12f, 15f, 0f),
            Plat(17f, 20f, 1.5f), Plat(22f, 28f, 0f)),
    )
    private var course = 0
    private val plats: List<Plat> get() = courses[course]
    private var flagX = 22f
    private val flags = floatArrayOf(20f, 24f, 26f)
    private val g = 16f
    private val jumpV = 8f
    private val runV = 4f
    private val STEP = 1f / 120f

    private var x = 0f
    private var y = 0f
    private var vy = 0f
    private var grounded = true
    private var frozen = false
    // jump input buffer and edge forgiveness window
    private var bufferT = 0f
    private var coyoteT = 0f
    private var done = false
    private enum class State { MENU, PLAY, FINISH }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var acc = 0f
    private var lastNanos = 0L

    /** On-phone check hook: freeze the runner before the gap so taps are deterministic. */
    fun startDrill() = debugFreeze(9.5f)

    /** Freeze the runner on the platform under xv so jump timing is testable. */
    fun debugFreeze(xv: Float) {
        drillMode = true
        if (state == State.MENU) {
            state = State.PLAY
            pushEnd?.invoke(null)
        }
        frozen = true
        x = xv
        vy = 0f
        var top = 0f
        for (p in plats) if (xv >= p.x0 && xv <= p.x1) top = p.top
        y = top
        grounded = true
        done = false
        Log.i(TAG, "drill: runner frozen at x=%.2f top=%.2f".format(x, top))
        pushHud()
    }

    var drillMode = false

    /** Deterministic coyote probe: place the runner just past the gap edge,
     *  airborne with the edge window still open, then tap in the same call.
     *  No adb tap latency can race the 0.10s window. */
    fun debugCoyoteTap() {
        drillMode = true
        if (state == State.MENU) {
            state = State.PLAY
            pushEnd?.invoke(null)
        }
        x = 10.05f; y = 0f; vy = 0f
        grounded = false; frozen = false; done = false
        bufferT = 0f; coyoteT = 0.10f
        Log.i(TAG, "drill: coyote probe at x=%.2f window=%.2fs".format(x, coyoteT))
        tap()
    }

    /** Deterministic buffer probe: place the runner airborne just above a
     *  platform and tap in the same call; the buffered jump must fire on landing. */
    fun debugBufferTap() {
        drillMode = true
        if (state == State.MENU) {
            state = State.PLAY
            pushEnd?.invoke(null)
        }
        x = 12.9f; y = 0.3f; vy = -3f
        grounded = false; frozen = false; done = false
        bufferT = 0f; coyoteT = 0f
        Log.i(TAG, "drill: buffer probe airborne at x=%.2f y=%.2f".format(x, y))
        tap()
    }

    fun debugCourse(c: Int) {
        drillMode = true
        loadCourse((c - 1).coerceIn(0, courses.size - 1))
        state = State.PLAY
        pushEnd?.invoke(null)
    }

    private fun loadCourse(c: Int) {
        course = c
        flagX = flags[c]
        resetCourse("course ${c + 1}")
    }

    private fun startGame() {
        loadCourse(0)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
    }

    private fun nextCourse() {
        loadCourse(course + 1)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "nextCourse ${course + 1}/${courses.size}")
    }

    override fun togglePause() {
        if (state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        state = State.MENU
        paused = false
        loadCourse(0)
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun tap() {
        when (state) {
            State.MENU -> { startGame(); return }
            State.FINISH -> {
                if (course < courses.size - 1) nextCourse() else showMenu()
                return
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (grounded) {
            doJump(if (frozen) "drill grounded" else "grounded")
        } else if (coyoteT > 0f) {
            coyoteT = 0f
            doJump("coyote edge window")
        } else {
            bufferT = 0.12f
            Log.i(TAG, "tap buffered for %.2fs (airborne at vy=%.2f)".format(bufferT, vy))
        }
    }

    private fun doJump(kind: String) {
        vy = jumpV
        grounded = false
        if (frozen) {
            frozen = false
            Log.i(TAG, "drill: jump at x=%.2f (%s)".format(x, kind))
        } else {
            Log.i(TAG, "jump at x=%.2f (%s)".format(x, kind))
        }
    }

    private fun resetCourse(why: String) {
        x = 0f; y = 0f; vy = 0f; grounded = true; frozen = false; done = false
        Log.i(TAG, "course restarted ($why)")
        pushHud()
    }

    private fun physics(dt: Float) {
        if (done) return
        if (!frozen) x += runV * dt
        vy -= g * dt
        val prevY = y
        y += vy * dt
        if (vy <= 0f) {
            for (p in plats) {
                if (x >= p.x0 && x <= p.x1 && prevY >= p.top && y <= p.top) {
                    y = p.top; vy = 0f
                    if (!grounded) {
                        Log.i(TAG, "landed on top=%.2f at x=%.2f".format(p.top, x))
                    }
                    grounded = true
                    if (bufferT > 0f) {
                        bufferT = 0f
                        doJump("buffered on land")
                    }
                }
            }
        }
        if (bufferT > 0f) bufferT -= dt
        if (coyoteT > 0f) coyoteT -= dt
        if (grounded) {
            var supported = false
            for (p in plats) {
                if (x >= p.x0 && x <= p.x1 && Math.abs(y - p.top) < 0.001f) { supported = true; break }
            }
            if (!supported) {
                grounded = false
                coyoteT = 0.10f
                Log.i(TAG, "walked off edge at x=%.2f (coyote window open)".format(x))
            }
        }
        if (y < -4f) { resetCourse("fell below course"); return }
        if (x >= flagX) {
            done = true
            state = State.FINISH
            pushEnd?.invoke(if (course >= courses.size - 1)
                "ALL ${courses.size} COURSES CLEAR!\n\nthe runner made it\n\nTAP FOR MENU"
                else "COURSE ${course + 1} CLEAR!\n\nTAP FOR COURSE ${course + 2}")
            Log.i(TAG, "FINISH: reached flag at x=%.2f course=$course".format(x))
            pushHud()
        }
    }

    fun resetClock() { lastNanos = 0L }

    private fun pushHud() {
        onHud("Course ${course + 1}/${courses.size}: " +
            if (done) "FINISH - tap to continue" else "Tap to jump. Reach the flag!")
    }

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private val viewM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.12f, 0.18f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        pushHud()
    }

    override fun onSurfaceChanged(gl: GL10, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = height.toFloat() / width.toFloat()
        // 5 world-units wide (was 2) so the lookahead camera shows the course ahead
        val span = 2.5f
        Matrix.orthoM(projectionM, 0, -span, span, -h * span, h * span, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else minOf((now - lastNanos) / 1_000_000_000f, 0.05f)
        lastNanos = now
        acc += dt
        while (acc >= STEP) { physics(STEP); acc -= STEP }
        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        // lookahead camera: the runner sits left of center so the next
        // hazard is visible well before it is reached
        val camX = x + 1.6f
        val left = camX - 3f
        val right = camX + 3f
        // only the visible slice of the course is drawn
        for (p in plats) {
            if (p.x1 < left || p.x0 > right) continue
            val w = (p.x1 - p.x0) / 2f
            val cx = (p.x0 + p.x1) / 2f
            quad(cx, p.top - 1.31f, w, 1.19f, 0.35f, 0.26f, 0.18f)      // body
            quad(cx, p.top - 0.06f, w, 0.06f, 0.45f, 0.75f, 0.30f)    // grass top
        }
        if (flagX >= left && flagX <= right) {
            val finishY = plats.last().top
            quad(flagX, finishY + 0.6f, 0.03f, 0.6f, 0.8f, 0.8f, 0.85f)         // pole
            quad(flagX + 0.22f, finishY + 1.0f, 0.2f, 0.16f, 0.9f, 0.2f, 0.2f)  // flag
        }
        quad(x, y + 0.30f, 0.20f, 0.30f, 0.95f, 0.75f, 0.25f)         // runner
        quad(x + 0.10f, y + 0.44f, 0.06f, 0.06f, 0.12f, 0.15f, 0.22f)
        quad(x - 0.25f, y + 0.31f, 0.15f, 0.045f, 0.95f, 0.25f, 0.19f)
        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val camX = x + 1.6f
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        if (posBuffer == null || posBuffer!!.capacity() < pos.size) {
            posBuffer = ByteBuffer.allocateDirect(pos.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = ByteBuffer.allocateDirect(col.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val pb = posBuffer!!; val cb = colBuffer!!
        pb.clear(); pb.put(pos); pb.position(0)
        cb.clear(); cb.put(col); cb.position(0)
        GLES20.glUseProgram(program)
        Matrix.setLookAtM(viewM, 0, camX, 0.7f, 5f, camX, 0.7f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpM, 0, projectionM, 0, viewM, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, posV.size / 2)
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = loadShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v); GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
        return p
    }

    private fun loadShader(type: Int, code: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, code)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        const val TAG = "Platformer"
        val MENU_TEXT = "ONE-BUTTON PLATFORMER\n\n" +
            "tap to jump while grounded\n" +
            "clear gaps and ledges\n" +
            "reach the flag\n" +
            "3 courses\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
