package com.ksu.phonegames.flick_curling

import com.ksu.phonegames.core.Session
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 16 Flick Curling: two players alternate three stones each on one ice sheet.
 * Pull back and release to flick; an aim line shows heading and launch speed
 * while holding. Friction slows stones until they settle, circular contacts
 * resolve with impulses, and the next turn starts only when every stone stops.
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

    private val cx = 0f
    private val cy = 0.55f
    private val ringOut = 0.55f
    private val ringMid = 0.35f
    private val ringIn = 0.15f
    private val throwY = -1.45f
    private val stoneR = 0.09f
    private val fric = 0.9f
    private val boardX = 0.95f
    private val boardY = 1.7f

    private class Stone {
        var active = false
        var x = 0f; var y = 0f
        var vx = 0f; var vy = 0f
        var player = 0
        var moving = false
    }

    private val stones = Array(6) { Stone() }
    private var throwsUsed = 0
    private var done = false
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    private var endsPlayed = 0
    private val matchWins = intArrayOf(0, 0)
    private val maxEnds = 3
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var sliding = false
    private var holding = false
    private var holdX = 0f
    private var holdY = 0f
    private var downWX = 0f
    private var downWY = 0f
    private var drillMode = false
    private var blankTest = false
    private var practiceActive = false
    private var practiceEnded = false
    private var drillT = 0f
    private var script: List<() -> Unit> = emptyList()
    private var stepIdx = 0

    fun startPractice() {
        drillMode = true
        endsPlayed = 0
        restart()
        practiceActive = true
        practiceEnded = false
        state = State.PLAY
        pushEnd?.invoke(null)
        script = buildPracticeScript()
        stepIdx = 0
        Log.i(TAG, "practice: solo sequence start (weight / draw around guard / takeout)")
    }

    /** On-phone check: six weak throws leave an empty house; the end must score BLANK. */
    fun startBlankTest() {
        drillMode = true
        endsPlayed = 0
        restart()
        practiceActive = true
        blankTest = true
        practiceEnded = false
        state = State.PLAY
        pushEnd?.invoke(null)
        script = List(6) { { launch(0f, 1.0f, "blank-test") } }
        stepIdx = 0
        Log.i(TAG, "blank test: six weak throws, house stays empty")
    }

    private fun clearStones() {
        for (st in stones) { st.active = false; st.moving = false; st.vx = 0f; st.vy = 0f }
    }

    private fun buildPracticeScript(): List<() -> Unit> = listOf(
        {
            Log.i(TAG, "practice stage 1: weight control (three weights)")
            clearStones(); throwsUsed = 0
        },
        { launch(0f, 1.90f, "weight-button") },
        { clearStones() },
        { launch(0f, 1.55f, "weight-short") },
        { clearStones() },
        { launch(0f, 2.30f, "weight-long") },
        {
            Log.i(TAG, "practice stage 2: draw around a guard stone")
            clearStones(); throwsUsed = 0
            val g = stones[5]
            g.active = true; g.moving = false; g.vx = 0f; g.vy = 0f
            g.x = 0f; g.y = 0.30f; g.player = 1
            Log.i(TAG, "practice: guard placed at (0.00,0.30)")
        },
        { launch(0.35f, 1.82f, "draw-around-guard") },
        {
            Log.i(TAG, "practice stage 3: takeout")
            clearStones(); throwsUsed = 0
            val t = stones[5]
            t.active = true; t.moving = false; t.vx = 0f; t.vy = 0f
            t.x = 0f; t.y = 0.55f; t.player = 1
            Log.i(TAG, "practice: target on the button at (0.00,0.55)")
        },
        { launch(0f, 2.30f, "takeout") },
    )

    private fun playerOf(i: Int) = i % 2

    fun resetClock() { lastNanos = 0L }

    fun holdAt(gx: Float, gy: Float) {
        if (routeInput(gy)) return
        if (done || sliding || practiceActive) return
        if (!holding) { downWX = gx; downWY = gy }
        holding = true
        holdX = gx; holdY = gy
    }

    /** Launch velocity from the pull-back drag delta (release flicks opposite). */
    private fun pullVx() = (downWX - holdX) * 3f
    private fun pullVy() = (downWY - holdY) * 3f

    fun cancelHold() { holding = false }

    fun release() {
        if (!holding) return
        holding = false
        if (done || sliding) return
        // pull back and release: launch opposite the drag
        var vx = pullVx()
        var vy = pullVy()
        val sp = sqrt(vx * vx + vy * vy)
        if (sp > 2.4f) { vx *= 2.4f / sp; vy *= 2.4f / sp }
        if (sp < 0.3f) {
            Log.i(TAG, "flick too weak - no throw (stone stays in hand)")
            return
        }
        launch(vx, vy, "flick")
    }

    private fun launch(vx: Float, vy: Float, how: String) {
        val s = stones[throwsUsed]
        s.active = true
        s.x = 0f; s.y = throwY
        s.vx = vx; s.vy = vy
        s.moving = true
        s.player = playerOf(throwsUsed)
        sliding = true
        Log.i(TAG, "stone ${throwsUsed + 1}/6 P${s.player} launched ($how) v=(%.2f,%.2f)".format(vx, vy))
        pushHud()
    }

    private fun routeInput(gy: Float = -9f): Boolean {
        when (state) {
            State.MENU -> {
                // top half of the menu = solo practice, rest = two-player match
                if (gy > 0f) startPractice() else startMatch()
                return true
            }
            State.END -> {
                if (endsPlayed >= maxEnds) showMenu() else nextEnd()
                return true
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return true
            }
        }
        return false
    }

    private fun startMatch() {
        endsPlayed = 0
        matchWins[0] = 0
        matchWins[1] = 0
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startMatch: 3 ends")
    }

    private fun nextEnd() {
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "nextEnd $endsPlayed/$maxEnds")
    }

    override fun togglePause() {
        if (state != State.PLAY) return
        holding = false
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        state = State.MENU
        paused = false
        restart()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun physics(dt: Float) {
        if (paused || state != State.PLAY) return
        if (done) return
        if (practiceActive && !sliding && stepIdx < script.size) {
            drillT += dt
            if (drillT >= 0.6f) {
                drillT = 0f
                script[stepIdx++]()
            }
        }
        if (!sliding) return
        for (s in stones) {
            if (!s.active || !s.moving) continue
            val sp = sqrt(s.vx * s.vx + s.vy * s.vy)
            if (sp < 0.05f) {
                s.vx = 0f; s.vy = 0f; s.moving = false
                continue
            }
            val ns = sp - fric * dt
            if (ns <= 0.05f) {
                s.vx = 0f; s.vy = 0f; s.moving = false
                continue
            }
            s.vx *= ns / sp; s.vy *= ns / sp
            s.x += s.vx * dt; s.y += s.vy * dt
            if (s.y > boardY) { s.y = boardY; s.vx = 0f; s.vy = 0f; s.moving = false; Log.i(TAG, "stone reached board edge") }
            if (s.y < -boardY) { s.y = -boardY; s.vx = 0f; s.vy = 0f; s.moving = false }
            if (s.x > boardX) { s.x = boardX; s.vx = 0f; s.vy = 0f; s.moving = false; Log.i(TAG, "stone reached board side") }
            if (s.x < -boardX) { s.x = -boardX; s.vx = 0f; s.vy = 0f; s.moving = false }
        }
        // circular contacts
        for (i in 0 until 6) for (j in i + 1 until 6) {
            val a = stones[i]; val b = stones[j]
            if (!a.active || !b.active) continue
            var dx = b.x - a.x
            var dy = b.y - a.y
            var d = sqrt(dx * dx + dy * dy)
            if (d >= 2 * stoneR || d < 1e-6f) continue
            val nx = dx / d; val ny = dy / d
            val overlap = 2 * stoneR - d
            a.x -= nx * overlap / 2f; a.y -= ny * overlap / 2f
            b.x += nx * overlap / 2f; b.y += ny * overlap / 2f
            val vn = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
            if (vn < 0f) {
                val jimp = -(1 + 0.92f) * vn / 2f
                a.vx -= jimp * nx; a.vy -= jimp * ny
                b.vx += jimp * nx; b.vy += jimp * ny
                a.moving = a.vx != 0f || a.vy != 0f
                b.moving = b.vx != 0f || b.vy != 0f
                Log.i(TAG, "stone contact resolved (P${a.player} <-> P${b.player})")
            }
        }
        // next turn only when all stones have stopped
        if (stones.none { it.active && it.moving }) {
            sliding = false
            Log.i(TAG, "all stones stopped")
            if (practiceActive) {
                for (st in stones) if (st.active) {
                    val db = sqrt((st.x - cx) * (st.x - cx) + (st.y - cy) * (st.y - cy))
                    var extra = ""
                    val g = stones[5]
                    if (g.active && g !== st) {
                        val dg = sqrt((st.x - g.x) * (st.x - g.x) + (st.y - g.y) * (st.y - g.y))
                        extra = " dGuard=%.2f".format(dg)
                    }
                    Log.i(TAG, "practice rest: P${st.player} (x=%.2f y=%.2f) dButton=%.2f$extra"
                        .format(st.x, st.y, db))
                }
            }
            throwsUsed++
            if (practiceActive) {
                if (stepIdx >= script.size && !practiceEnded) {
                    practiceEnded = true
                    if (blankTest) {
                        finishEnd()
                    } else {
                        endsPlayed = maxEnds
                        done = true
                        state = State.END
                        Log.i(TAG, "practice complete: weight / draw / takeout all thrown")
                        pushEnd?.invoke("PRACTICE COMPLETE!\n\nweight, draw and takeout\nall thrown\n\nTAP FOR MENU")
                    }
                }
            } else if (throwsUsed >= 6) {
                finishEnd()
            } else {
                pushHud()
            }
        }
    }

    private fun finishEnd() {
        done = true
        var best0 = 99f; var best1 = 99f
        var in0 = 99f; var in1 = 99f
        for (s in stones) {
            if (!s.active) continue
            val d = sqrt((s.x - cx) * (s.x - cx) + (s.y - cy) * (s.y - cy))
            if (s.player == 0) { best0 = Math.min(best0, d); if (d <= ringOut) in0 = Math.min(in0, d) }
            else { best1 = Math.min(best1, d); if (d <= ringOut) in1 = Math.min(in1, d) }
        }
        // empty house or an exact tie scores as a blank end: nobody gets the win
        val blank = in0 > ringOut && in1 > ringOut
        val tie = !blank && in0 == in1
        val winner = if (blank || tie) -1 else if (in0 < in1) 0 else 1
        Log.i(TAG, "end: P0 closest=%.2f (in rings %.2f) P1 closest=%.2f (in rings %.2f) %s"
            .format(best0, in0, best1, in1, if (blank) "BLANK empty house" else if (tie) "TIE exact" else ""))
        endsPlayed++
        if (winner >= 0) matchWins[winner]++
        done = true
        state = State.END
        val matchOver = endsPlayed >= maxEnds
        val head = if (winner < 0) {
            if (blank) "END $endsPlayed/$maxEnds: BLANK - no stone in the rings"
            else "END $endsPlayed/$maxEnds: exact tie"
        } else {
            "END $endsPlayed/$maxEnds: player $winner closest\n" +
                "P0 %.2f vs P1 %.2f from the button".format(in0, in1)
        }
        pushEnd?.invoke(if (matchOver) {
            val mw = if (matchWins[0] == matchWins[1]) "TIE MATCH!"
            else "PLAYER ${if (matchWins[0] > matchWins[1]) 0 else 1} WINS THE MATCH!"
            "$mw\n\nmatch $matchWins[0] - $matchWins[1]\n\nTAP FOR MENU"
        } else "$head\nmatch $matchWins[0] - $matchWins[1]\n\nTAP FOR NEXT END")
        Log.i(TAG, "end $endsPlayed/$maxEnds winner ${if (winner < 0) "BLANK" else "P$winner"} match=${matchWins[0]}-${matchWins[1]}")
        pushHud()
    }

    fun tapUp() {
        if (routeInput(-9f)) return
        if (done) restart()
    }

    fun restart() {
        for (s in stones) { s.active = false; s.moving = false }
        holding = false
        throwsUsed = 0
        done = false
        sliding = false
        practiceActive = false
        blankTest = false
        practiceEnded = false
        drillT = 0f
        script = emptyList()
        stepIdx = 0
        Log.i(TAG, "restart: 6 stones back in hand, P0 to throw")
        pushHud()
    }

    private fun pushHud() {
        if (done) return
        onHud("Stone ${throwsUsed + 1}/6  Player ${playerOf(throwsUsed)} (${if (playerOf(throwsUsed) == 0) "red" else "blue"})")
    }

    private var lastNanos = 0L
    private val STEP = 1f / 120f
    private var acc = 0f
    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(4000)
    private val colV = ArrayList<Float>(6000)

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.82f, 0.87f, 0.92f, 1f)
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
        Matrix.orthoM(projectionM, 0, -1f, 1f, -h, h, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else minOf((now - lastNanos) / 1_000_000_000f, 0.05f)
        lastNanos = now
        acc += dt
        while (acc >= STEP) { physics(STEP); acc -= STEP }
        draw()
    }

    private fun quad(cx0: Float, cy0: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx0 - hw, cx0 + hw, cx0 + hw, cx0 - hw, cx0 + hw, cx0 - hw)
        val ys = floatArrayOf(cy0 - hh, cy0 - hh, cy0 + hh, cy0 - hh, cy0 + hh, cy0 + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun disc(cx0: Float, cy0: Float, rad: Float, r: Float, g: Float, b: Float) {
        val seg = 28
        for (i in 0 until seg) {
            val a0 = 2f * Math.PI.toFloat() * i / seg
            val a1 = 2f * Math.PI.toFloat() * (i + 1) / seg
            posV.add(cx0); posV.add(cy0)
            posV.add(cx0 + rad * cos(a0).toFloat()); posV.add(cy0 + rad * sin(a0).toFloat())
            posV.add(cx0 + rad * cos(a1).toFloat()); posV.add(cy0 + rad * sin(a1).toFloat())
            for (k in 0 until 3) { colV.add(r); colV.add(g); colV.add(b) }
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        // sheet borders
        quad(0f, 0f, 1f, boardY + 0.05f, 0.72f, 0.78f, 0.85f)
        disc(cx, cy, ringOut, 0.25f, 0.45f, 0.8f)
        disc(cx, cy, ringMid, 0.92f, 0.94f, 0.96f)
        disc(cx, cy, ringIn, 0.85f, 0.25f, 0.25f)
        quad(0f, throwY, 1f, 0.01f, 0.4f, 0.45f, 0.5f)  // hack line
        for (s in stones) {
            if (!s.active) continue
            val (r, g, b) = if (s.player == 0)
                Triple(0.8f, 0.2f, 0.2f) else Triple(0.2f, 0.4f, 0.85f)
            disc(s.x, s.y, stoneR, r, g, b)
        }
        // the stone currently in hand
        if (!done && !sliding && throwsUsed < stones.size) {
            if (playerOf(throwsUsed) == 0) disc(0f, throwY, stoneR, 0.8f, 0.2f, 0.2f)
            else disc(0f, throwY, stoneR, 0.2f, 0.4f, 0.85f)
        }
        // aim line while holding
        if (holding && !sliding && !done) {
            var vx = pullVx()
            var vy = pullVy()
            val sp = sqrt(vx * vx + vy * vy)
            if (sp > 2.4f) { vx *= 2.4f / sp; vy *= 2.4f / sp }
            val len = 0.15f + sp * 0.25f
            val n = if (sp < 1e-4f) 0f else 1f / sp
            val ux = vx * n; val uy = vy * n
            quad(ux * len / 2f, throwY + uy * len / 2f, len / 2f * Math.abs(ux) + 0.008f,
                len / 2f * Math.abs(uy) + 0.008f, 0.1f, 0.1f, 0.1f)
        }
        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        if (posBuffer == null || posBuffer!!.capacity() < pos.size) {
            posBuffer = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val pb = posBuffer!!; val cb = colBuffer!!
        pb.clear(); pb.put(pos); pb.position(0)
        cb.clear(); cb.put(col); cb.position(0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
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
        const val TAG = "Curling"
        val MENU_TEXT = "FLICK CURLING\n\n" +
            "pull back and release to\n" +
            "flick the stone\n" +
            "2 players, 3 stones each\n" +
            "closest to the button scores\n" +
            "3 ends decide the match\n" +
            "empty house = blank end\n" +
            "Tap top: watch practice shots\n" +
            "Tap bottom: play with a friend\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
