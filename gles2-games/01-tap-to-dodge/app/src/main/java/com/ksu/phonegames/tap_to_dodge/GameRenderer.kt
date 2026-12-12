package com.ksu.phonegames.tap_to_dodge

import android.opengl.GLES20
import android.util.Log
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Random
import com.ksu.phonegames.core.Campaign
import com.ksu.phonegames.core.Session
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 01 Tap-to-Dodge: triangle in one of two lanes, falling block, +1 per dodge,
 * hit ends the run, tap restarts. All logic in game coordinates; the ortho
 * projection maps those coordinates straight to the screen.
 */
class GameRenderer(private val onHud: (Int, Boolean, Int) -> Unit) :
    GLSurfaceView.Renderer, Session {

    private enum class State { MENU, PLAYING, LEVEL_END, GAME_OVER, WIN }

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec4 vColor;
        varying vec4 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec4 vColorVar;
        void main() {
            gl_FragColor = vColorVar;
        }
    """.trimIndent()

    // Game coordinates (ortho: x in [-1,1], y in [-h, h] with h = height/width)
    private val laneX = floatArrayOf(-0.5f, 0.5f)
    private val playerY = -1.25f
    private val topY = 1.9f
    private val killY = -1.9f
    private val SPEED_BASE = 1.4f     // game units per second, grows with score
    private val HIT_RANGE = 0.6f

    private var state = State.MENU
    private var paused = false
    var best = 0
    override var pushEnd: ((String?) -> Unit)? = null
    var onSaveBest: ((Int) -> Unit)? = null
    private val campaign = Campaign(3)
    private fun target() = 8 + 4 * (campaign.level - 1)
    override val isPlaying: Boolean get() = state == State.PLAYING && !paused
    override val isPaused: Boolean get() = state == State.PLAYING && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var score = 0
    private var lane = 0

    // Authored per-level lane patterns. Level 1 alternates lanes to teach
    // switching; levels 2-3 repeat a lane back-to-back for same-lane pairs.
    private class Blk(val lane: Int, var y: Float, var scored: Boolean = false)
    private val active = ArrayList<Blk>()
    private var patternIdx = 0
    private var warnLane = -1
    private var warnT = 0f
    private var gapT = 0f
    private var pendingLane = 0
    private var lastLane = -1
    private val patterns = arrayOf(
        intArrayOf(0, 1, 0, 1, 0, 1, 0, 1),
        intArrayOf(0, 0, 1, 0, 1, 1, 0, 1, 0, 0),
        intArrayOf(0, 1, 1, 0, 0, 1, 0, 1, 1, 0),
    )
    private fun interval() = when (campaign.level) { 1 -> 1.2f; 2 -> 0.85f; else -> 0.7f }

    private val touches = ArrayDeque<Int>()
    private val random = Random()

    private var lastNanos = 0L

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null

    fun touchDown() {
        Log.i(TAG, "touchDown received")
        synchronized(touches) { touches.addLast(1) }
    }

    fun resetClock() {
        lastNanos = 0L
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.07f, 0.12f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        showMenu()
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

        update(dt)
        draw()
    }

    private fun update(dt: Float) {
        var taps = 0
        synchronized(touches) {
            taps = touches.size
            touches.clear()
        }
        repeat(taps) {
            when (state) {
                State.MENU -> startRun()
                State.LEVEL_END -> startRun()
                State.WIN -> showMenu()
                State.GAME_OVER -> startRun()
                State.PLAYING -> if (paused) resumeGame() else {
                    lane = 1 - lane
                    Log.i(TAG, "lane switch -> lane $lane")
                }
            }
        }

        if (state != State.PLAYING || paused) return

        tickSpawner(dt)

        val fall = (SPEED_BASE + 0.2f * (campaign.level - 1) + score * 0.04f)
            .coerceAtMost(3.0f) * dt
        val it = active.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.y -= fall
            if (b.lane == lane && Math.abs(b.y - playerY) < HIT_RANGE) {
                state = State.GAME_OVER
                if (score > best) { best = score; onSaveBest?.invoke(best) }
                Log.i(TAG, "game over, score=$score best=$best")
                onHud(score, true, campaign.level)
                pushEnd?.invoke("GAME OVER\n\nscore $score   best $best\n\nTAP TO RETRY")
                return
            }
            if (!b.scored && b.y < playerY - HIT_RANGE) {
                b.scored = true
                score++
                Log.i(TAG, "dodged, score=$score level=${campaign.level} target=${target()}")
                onHud(score, false, campaign.level)
                if (score >= target()) levelDone()
            }
            if (b.y < killY) it.remove()
        }
    }

    /** Warn the lane 0.3-0.5s before a block appears, release it, and turn
     *  back-to-back pattern lanes into tight same-lane pairs. Different-lane
     *  spawns are >= interval() apart, so at max fall speed they stay more
     *  than 2*HIT_RANGE apart: a safe route always exists by construction. */
    private fun tickSpawner(dt: Float) {
        if (warnLane >= 0) {
            warnT -= dt
            if (warnT > 0f) return
            active.add(Blk(warnLane, topY))
            lastLane = warnLane
            warnLane = -1
            val pat = patterns[(campaign.level - 1).coerceIn(0, patterns.size - 1)]
            val nextLane = pat[patternIdx % pat.size]
            patternIdx++
            if (campaign.level >= 2 && nextLane == lastLane) {
                warnLane = nextLane
                warnT = 0.3f
            } else {
                gapT = (interval() - 0.3f).coerceAtLeast(0.05f)
                pendingLane = nextLane
            }
            return
        }
        gapT -= dt
        if (gapT <= 0f) {
            warnLane = pendingLane
            warnT = 0.5f
        }
    }

    private fun resetSpawner() {
        active.clear()
        patternIdx = 0
        warnLane = -1
        gapT = 0.4f
        lastLane = -1
        val pat = patterns[(campaign.level - 1).coerceIn(0, patterns.size - 1)]
        pendingLane = pat[0]
        patternIdx = 1
    }

    private fun startRun() {
        Log.i(TAG, "startRun")
        score = 0
        lane = 0
        paused = false
        state = State.PLAYING
        resetSpawner()
        pushEnd?.invoke(null)
        onHud(score, false, campaign.level)
    }

    override fun togglePause() {
        if (state != State.PLAYING) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    private fun resumeGame() {
        paused = false
        pushEnd?.invoke(null)
    }

    override fun showMenu() {
        state = State.MENU
        paused = false
        campaign.reset()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun levelDone() {
        val doneLevel = campaign.level
        if (!campaign.advance()) {
            state = State.WIN
            if (score > best) { best = score; onSaveBest?.invoke(best) }
            pushEnd?.invoke(campaign.doneOverlay("COURSE COMPLETE!",
                "all 3 levels cleared, best $best"))
            Log.i(TAG, "campaign win score=$score best=$best")
        } else {
            state = State.LEVEL_END
            pushEnd?.invoke(campaign.levelOverlay("LEVEL $doneLevel/3 COMPLETE!",
                "score $score", "TAP FOR LEVEL ${campaign.level}"))
            Log.i(TAG, "level $doneLevel done, next=${campaign.level}")
        }
        onHud(score, false, campaign.level)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val cx = laneX[lane]
        val verts = ArrayList<Float>(3 + (active.size + 1) * 6)
        fun tri(x1: Float, y1: Float, x2: Float, y2: Float,
                x3: Float, y3: Float, r: Float, g: Float, b: Float) {
            verts.add(x1); verts.add(y1); verts.add(r); verts.add(g); verts.add(b)
            verts.add(x2); verts.add(y2); verts.add(r); verts.add(g); verts.add(b)
            verts.add(x3); verts.add(y3); verts.add(r); verts.add(g); verts.add(b)
        }
        fun quad(x: Float, y: Float, h: Float, r: Float, g: Float, b: Float) {
            tri(x - h, y - h, x + h, y - h, x + h, y + h, r, g, b)
            tri(x - h, y - h, x + h, y + h, x - h, y + h, r, g, b)
        }
        tri(cx, playerY + 0.35f, cx - 0.30f, playerY - 0.25f,
            cx + 0.30f, playerY - 0.25f, 0.9f, 0.9f, 0.9f)
        for (b in active) quad(laneX[b.lane], b.y, 0.32f, 1f, 0.45f, 0.1f)
        if (warnLane >= 0) quad(laneX[warnLane], topY, 0.32f, 0.55f, 0.45f, 0.05f)

        val n = verts.size / 5
        val pos = FloatArray(n * 2)
        val col = FloatArray(n * 3)
        for (i in 0 until n) {
            pos[2 * i] = verts[5 * i]
            pos[2 * i + 1] = verts[5 * i + 1]
            col[3 * i] = verts[5 * i + 2]
            col[3 * i + 1] = verts[5 * i + 3]
            col[3 * i + 2] = verts[5 * i + 4]
        }

        var pb = posBuffer
        if (pb == null || pb.capacity() < pos.size) {
            pb = ByteBuffer.allocateDirect(pos.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            posBuffer = pb
        }
        var cb = colBuffer
        if (cb == null || cb.capacity() < col.size) {
            cb = ByteBuffer.allocateDirect(col.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = cb
        }
        pb!!.position(0); pb.put(pos); pb.position(0)
        cb!!.position(0); cb.put(col); cb.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)   // player
        for (i in active.indices) {
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 3 + i * 6, 6)
        }
        if (warnLane >= 0) {
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 3 + active.size * 6, 6)
        }
    }

    private fun buildProgram(vsCode: String, fsCode: String): Int {
        val vs = loadShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("Program link failed: $log")
        }
        return prog
    }

    private fun loadShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }

    companion object {
        const val TAG = "TapToDodge"
        val MENU_TEXT = "TAP TO DODGE\n\n" +
            "tap to switch lanes\nand dodge the falling blocks\n\n" +
            "3 levels, more dodges each\n" +
            "it speeds up as you score\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
