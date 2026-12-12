package com.ksu.phonegames.brick_breaker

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
 * 06 Brick Breaker: drag the paddle, tap to serve. The ball is stepped in
 * sub-steps so the first surface reached in a move is always found (fast
 * shots cannot tunnel through thin bricks). Surviving brick rectangles are
 * rebuilt into a shared vertex buffer whenever the wall changes, and the same
 * live grid drives collision.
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

    private val cols = 8
    private val rows = 4
    private val brickW = 0.23f
    private val brickH = 0.12f
    private val rowH = 0.16f
    private val topY = 0.95f
    private val paddleHalf = 0.25f
    private val paddleY = -1.3f
    private val ballR = 0.05f
    private var ballSpeed = 1.6f
    private val maxVx = 1.1f

    // authored wall masks: '#' brick, '.' hole. The same live grid seeded from
    // these masks drives both drawing and collision.
    private val MASKS = arrayOf(
        // wall 1: opening wall, solid intro block
        arrayOf(
            "########",
            "########",
            "########",
            "........"),
        // wall 2: staggered wall with zigzag lanes
        arrayOf(
            "########",
            "##.##.##",
            "###..###",
            "##.##.##"),
        // wall 3: pockets with bank-shot entries
        arrayOf(
            "########",
            "##....##",
            "##.##.##",
            "##....##"),
        // wall 4: hanging pillars over an open pocket
        arrayOf(
            "########",
            "#..##..#",
            "#......#",
            "##....##"),
        // wall 5: pyramid finale
        arrayOf(
            "########",
            ".######.",
            "..####..",
            "...##..."),
    )

    // tuned per wall: slower openers, controlled pocket walls, brisk finale
    private val SPEEDS = floatArrayOf(1.5f, 1.7f, 1.85f, 2.0f, 2.1f)

    private enum class State { MENU, SERVE, PLAY, OVER, WIN }

    // live grid: the single source of truth for drawing and collision
    private val alive = Array(rows) { BooleanArray(cols) }
    private var lastBrick: IntArray? = null

    private var paddleX = 0f
    private var ballX = 0f
    private var ballY = 0f
    private var ballVx = 0f
    private var ballVy = 0f
    private var lives = 3
    private var score = 0
    private var state = State.MENU
    private var lastNanos = 0L
    private var paused = false
    var wall = 1
    val maxWall = 5
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = (state == State.SERVE || state == State.PLAY) && !paused
    override val isPaused: Boolean get() = (state == State.SERVE || state == State.PLAY) && paused
    override val inMenu: Boolean get() = state == State.MENU

    // shared vertex buffer for the surviving wall; rebuilt when it changes
    private val brickVerts = ArrayList<Float>()
    private var wallDirty = true

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(3000)
    private val colV = ArrayList<Float>(4500)

    init {
        reset()
    }

    private fun reset() {
        val mask = MASKS[(wall - 1) % MASKS.size]
        ballSpeed = SPEEDS[(wall - 1) % SPEEDS.size]
        var count = 0
        for (r in 0 until rows) for (c in 0 until cols) {
            alive[r][c] = mask[r][c] == '#'
            if (alive[r][c]) count++
        }
        lastBrick?.let { (r, c) ->
            for (rr in 0 until rows) for (cc in 0 until cols) alive[rr][cc] = false
            alive[r][c] = true
            count = 1
        }
        Log.i(TAG, "wall=$wall mask bricks=$count speed=%.2f".format(ballSpeed))
        lives = 3
        state = State.SERVE
        paddleX = 0f
        ballX = paddleX; ballY = paddleY + 0.12f
        ballVx = 0f; ballVy = 0f
        wallDirty = true
        pushHud()
    }

    // drill helper: clear the shell overlay without starting the ball
    fun debugSkipMenu() {
        pushEnd?.invoke(null)
    }

    // set when an intent starts a drill; suppresses the auto start menu so
    // onSurfaceCreated cannot overwrite the drilled state
    var drillMode = false

    // drill helper: park the paddle under brick column c and serve straight up
    fun debugServeUnder(c: Int) {
        paddleX = (-1f + (c + 0.5f) * (2f / cols)).coerceIn(-1f + paddleHalf, 1f - paddleHalf)
        ballX = paddleX
        ballY = paddleY + 0.12f
        serve()
    }

    fun forceWall(w: Int) {
        wall = w.coerceIn(1, maxWall)
        reset()
        Log.i(TAG, "forced wall=$wall")
    }

    fun forceLastBrick(r: Int, c: Int) {
        lastBrick = intArrayOf(r, c)
        reset()
        Log.i(TAG, "forced last brick at row=$r col=$c")
    }

    fun resetClock() { lastNanos = 0L }

    fun drag(gx: Float) {
        if (state == State.MENU || state == State.OVER || state == State.WIN) return
        if (paused) return
        paddleX = gx.coerceIn(-1f + paddleHalf, 1f - paddleHalf)
        if (state == State.SERVE) { ballX = paddleX; ballY = paddleY + 0.12f }
    }

    fun serve() {
        when (state) {
            State.MENU -> { score = 0; startWall(1); return }
            State.OVER -> { startWall(wall); return }
            State.WIN -> {
                if (wall >= maxWall) showMenu() else startWall(wall + 1)
                return
            }
            State.SERVE -> {
                state = State.PLAY
                ballVx = 0f
                ballVy = ballSpeed
                Log.i(TAG, "serve from paddle x=%.2f".format(paddleX))
                pushHud()
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
            }
        }
    }

    private fun startWall(w: Int) {
        wall = w
        reset()
        pushEnd?.invoke(null)
        Log.i(TAG, "startWall $w/$maxWall speed=%.2f".format(ballSpeed))
    }

    private fun endOver() {
        state = State.OVER
        pushEnd?.invoke("GAME OVER\n\nwall $wall/$maxWall\nscore $score\nlives lost\n\nTAP TO RETRY")
        Log.i(TAG, "game over on wall $wall")
    }

    override fun togglePause() {
        if (state != State.SERVE && state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        state = State.MENU
        paused = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun pushHud() {
        val remaining = alive.sumOf { row -> row.count { it } }
        val tail = when (state) {
            State.MENU -> ""
            State.OVER -> "\nGAME OVER - tap to restart"
            State.WIN -> "\nWALL CLEARED - tap to restart"
            State.SERVE -> "\ntap to serve"
            State.PLAY -> ""
        }
        onHud("Wall $wall/$maxWall  Lives: $lives  Score: $score  Bricks: $remaining$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.06f, 0.06f, 0.10f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        if (!drillMode) showMenu()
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
        if (state == State.PLAY && !paused) stepBall(dt)
        draw()
    }

    private fun stepBall(dt: Float) {
        // sub-step so the first surface reached in a move is always found
        val dist = Math.hypot(ballVx.toDouble(), ballVy.toDouble()).toFloat() * dt
        val steps = maxOf(1, (dist / (ballR * 0.5f)).toInt())
        val sdt = dt / steps
        repeat(steps) {
            ballX += ballVx * sdt
            ballY += ballVy * sdt

            if (ballX - ballR < -1f) { ballX = -1f + ballR; ballVx = -ballVx }
            if (ballX + ballR > 1f) { ballX = 1f - ballR; ballVx = -ballVx }
            if (ballY + ballR > 1.6f) { ballY = 1.6f - ballR; ballVy = -ballVy }

            // paddle
            if (ballVy < 0f &&
                ballY - ballR <= paddleY + 0.04f &&
                ballY - ballR >= paddleY - 0.08f &&
                Math.abs(ballX - paddleX) <= paddleHalf + ballR
            ) {
                val offset = ((ballX - paddleX) / paddleHalf).coerceIn(-1f, 1f)
                ballY = paddleY + 0.04f + ballR
                ballVy = -ballVy
                ballVx = offset * maxVx
            }

            // bricks: first surface reached in this sub-step
            if (hitBrick()) return@repeat
        }

        if (ballY < -1.75f) {
            lives--
            Log.i(TAG, "life lost, lives=$lives")
            if (lives <= 0) {
                endOver()
            } else {
                state = State.SERVE
                ballX = paddleX; ballY = paddleY + 0.12f
                ballVx = 0f; ballVy = 0f
            }
            pushHud()
        }
    }

    private fun hitBrick(): Boolean {
        for (r in 0 until rows) for (c in 0 until cols) {
            if (!alive[r][c]) continue
            val cx = -1f + (c + 0.5f) * (2f / cols)
            val cy = topY - r * rowH
            val dx = ballX - cx
            val dy = ballY - cy
            val ox = (brickW / 2f + ballR) - Math.abs(dx)
            val oy = (brickH / 2f + ballR) - Math.abs(dy)
            if (ox > 0f && oy > 0f) {
                alive[r][c] = false
                score += 10
                wallDirty = true
                // reflect on the axis of least penetration
                if (ox < oy) ballVx = -ballVx else ballVy = -ballVy
                val remaining = alive.sumOf { row -> row.count { it } }
                Log.i(TAG, "brick broken row=$r col=$c remaining=$remaining")
                if (remaining == 0) {
                    state = State.WIN
                    pushEnd?.invoke(if (wall >= maxWall)
                        "ALL $maxWall WALLS CLEARED!\n\nscore $score\nbricks gone, ball safe\n\nTAP FOR MENU"
                        else "WALL $wall/$maxWall CLEARED!\n\nlives left $lives  score $score\n\n" +
                        "TAP FOR WALL ${wall + 1}")
                    Log.i(TAG, "wall cleared wall=$wall")
                }
                pushHud()
                return true
            }
        }
        return false
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun rebuildWall() {
        brickVerts.clear()
        for (r in 0 until rows) for (c in 0 until cols) {
            if (!alive[r][c]) continue
            val cx = -1f + (c + 0.5f) * (2f / cols)
            val cy = topY - r * rowH
            val cr = 0.4f + 0.15f * r
            val cg = 0.5f
            val cb = 0.9f - 0.15f * r
            val hw = brickW / 2f
            val hh = brickH / 2f
            // two triangles, interleaved x,y,r,g,b per vertex
            addVert(cx - hw, cy - hh, cr, cg, cb)
            addVert(cx + hw, cy - hh, cr, cg, cb)
            addVert(cx + hw, cy + hh, cr, cg, cb)
            addVert(cx - hw, cy - hh, cr, cg, cb)
            addVert(cx + hw, cy + hh, cr, cg, cb)
            addVert(cx - hw, cy + hh, cr, cg, cb)
        }
        wallDirty = false
    }

    private fun addVert(x: Float, y: Float, r: Float, g: Float, b: Float) {
        brickVerts.add(x); brickVerts.add(y)
        brickVerts.add(r); brickVerts.add(g); brickVerts.add(b)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()

        // shared vertex buffer contents: surviving wall first
        if (wallDirty) rebuildWall()
        for (i in brickVerts.indices step 5) {
            posV.add(brickVerts[i]); posV.add(brickVerts[i + 1])
            colV.add(brickVerts[i + 2]); colV.add(brickVerts[i + 3]); colV.add(brickVerts[i + 4])
        }

        // paddle and ball on top
        quad(paddleX, paddleY, paddleHalf, 0.04f, 0.3f, 0.7f, 1f)
        quad(ballX, ballY, ballR, ballR, 1f, 0.95f, 0.4f)

        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        var pb = posBuffer
        if (pb == null || pb.capacity() < pos.size) {
            pb = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            posBuffer = pb
        }
        var cb = colBuffer
        if (cb == null || cb.capacity() < col.size) {
            cb = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = cb
        }
        pb!!.position(0); pb.put(pos); pb.position(0)
        cb!!.position(0); cb.put(col); cb.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, pos.size / 2)
        val err = GLES20.glGetError()
        if (err != 0) Log.e(TAG, "GL error: 0x" + Integer.toHexString(err))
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
        const val TAG = "BrickBreaker"
        val MENU_TEXT = "BRICK BREAKER\n\n" +
            "drag to move the paddle\n" +
            "tap to serve the ball\n" +
            "5 walls: lanes, pockets,\n" +
            "a pyramid finale\n" +
            "3 lives\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
