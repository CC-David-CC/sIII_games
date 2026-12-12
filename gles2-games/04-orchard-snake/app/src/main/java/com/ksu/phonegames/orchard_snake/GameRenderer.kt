package com.ksu.phonegames.orchard_snake

import com.ksu.phonegames.core.Campaign
import com.ksu.phonegames.core.Session
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 04 Orchard Snake: swipe to turn, one cell per movement tick, at most one
 * turn per tick. Apples always spawn on open cells. Eight apples win;
 * fence or body ends the round.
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

    private val grid = 9
    private val cell = 2f / grid
    private val tickSeconds = 0.6f
    private val campaign = Campaign(3)
    private fun target() = 6 + 2 * campaign.level

    private enum class State { MENU, PLAY, LEVEL_END, OVER, WIN }

    // snake[0] = head, in grid cells
    private var snake = ArrayList<IntArray>()
    private var dir = intArrayOf(1, 0)
    private var pendingTurn: IntArray? = null
    private var apple = intArrayOf(6, 4)
    private var apples = 0
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    var wins = 0
    var losses = 0
    var onSaveRecord: ((Int, Int) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var tickAccum = 0f
    private var lastNanos = 0L
    private val random = Random()
    private var forcedApple: IntArray? = null
    // fence posts per round (col*grid+row); round 1 stays open
    private val posts = HashSet<Int>()
    // test hook: level forced via intent extra, re-applied on series reset
    private var forcedLevel = 0
    // test hook: head cell + direction forced via intent extra, re-applied every reset
    private var forcedHead: IntArray? = null

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)

    init {
        reset()
    }

    private fun reset() {
        buildPosts()
        snake = arrayListOf(intArrayOf(4, 4), intArrayOf(3, 4), intArrayOf(2, 4))
        dir = intArrayOf(1, 0)
        forcedHead?.let { fh ->
            snake = arrayListOf(
                intArrayOf(fh[0], fh[1]),
                intArrayOf(fh[0] - fh[2], fh[1] - fh[3]),
                intArrayOf(fh[0] - 2 * fh[2], fh[1] - 2 * fh[3]))
            dir = intArrayOf(fh[2], fh[3])
        }
        pendingTurn = null
        apples = 0
        state = State.PLAY
        tickAccum = 0f
        spawnApple()
        pushHud()
    }

    fun resetClock() { lastNanos = 0L }

    fun tap() {
        when (state) {
            State.MENU -> startSeries()
            State.OVER, State.LEVEL_END -> startRound()
            State.WIN -> showMenu()
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
            }
        }
    }

    private fun startRound() {
        reset()
        pushEnd?.invoke(null)
        Log.i(TAG, "startRound")
    }

    private fun endRound(won: Boolean) {
        if (won) {
            wins++
            val doneLevel = campaign.level
            val doneTarget = target()
            if (campaign.advance()) {
                state = State.LEVEL_END
                pushEnd?.invoke(campaign.levelOverlay("LEVEL $doneLevel/3 COMPLETE!",
                    "all $doneTarget apples", "TAP FOR LEVEL ${campaign.level}"))
            } else {
                state = State.WIN
                pushEnd?.invoke(campaign.doneOverlay("ORCHARD CHAMPION!",
                    "3 rounds cleared, record $wins W - $losses L"))
            }
        } else {
            losses++
            state = State.OVER
            pushEnd?.invoke("GAME OVER\n\napples $apples/${target()}\n" +
                "record $wins W - $losses L\n\nTAP TO RETRY LEVEL ${campaign.level}")
        }
        onSaveRecord?.invoke(wins, losses)
        pushHud()
        Log.i(TAG, "round over won=$won apples=$apples level=${campaign.level}")
    }

    private fun startSeries() {
        campaign.reset()
        if (forcedLevel > 1) {
            while (campaign.level < forcedLevel) campaign.advance()
            Log.i(TAG, "debug re-applied level=$forcedLevel after reset")
        }
        startRound()
    }

    override fun togglePause() {
        if (state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        campaign.reset()
        state = State.MENU
        paused = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown record=$wins-$losses")
    }

    fun swipe(dc: Int, dr: Int) {
        if (state != State.PLAY) return
        // reject instant reversals; otherwise queue (one turn per tick)
        if (dc == -dir[0] && dr == -dir[1]) {
            Log.i(TAG, "reverse swipe ignored, heading kept")
            return
        }
        pendingTurn = intArrayOf(dc, dr)
        Log.i(TAG, "swipe queued dc=$dc dr=$dr")
    }

    private fun pushHud() {
        val tail = when (state) {
            State.MENU, State.LEVEL_END -> ""
            State.OVER -> "\nGAME OVER - tap to restart"
            State.WIN -> "\nYOU WIN - tap to restart"
            State.PLAY -> ""
        }
        onHud("Level ${campaign.level}/3  Apples: $apples/${target()}  Segments: ${snake.size}$tail")
    }

    private fun buildPosts() {
        posts.clear()
        fun p(c: Int, r: Int) { posts.add(c * grid + r) }
        when (campaign.level) {
            2 -> {   // central island: route around it
                p(3, 6); p(4, 6); p(5, 6); p(4, 7)
            }
            3 -> {   // column wall with one gap + row wall with one gap
                p(6, 1); p(6, 2); p(6, 3); p(6, 4); p(6, 6); p(6, 7)
                p(1, 6); p(3, 6); p(4, 6)
            }
        }
        Log.i(TAG, "posts=${posts.size} for level ${campaign.level}")
    }

    private fun openCells(): List<IntArray> {
        val out = ArrayList<IntArray>(grid * grid)
        for (r in 0 until grid) for (c in 0 until grid) {
            if (posts.contains(c * grid + r)) continue
            var taken = false
            for (s in snake) if (s[0] == c && s[1] == r) { taken = true; break }
            if (!taken) out.add(intArrayOf(c, r))
        }
        return out
    }

    fun debugLevel(n: Int) {
        forcedLevel = n.coerceIn(1, 3)
        while (campaign.level < forcedLevel) campaign.advance()
        Log.i(TAG, "debug level=${campaign.level}")
    }

    fun debugHead(c: Int, r: Int, dc: Int, dr: Int) {
        forcedHead = intArrayOf(c, r, dc, dr)
        Log.i(TAG, "debug head forced at $c,$r dir=$dc,$dr")
    }

    fun debugApple(c: Int, r: Int) {
        forcedApple = intArrayOf(c, r)
        reset()
        Log.i(TAG, "debug apple forced at $c,$r")
    }

    private fun spawnApple() {
        val forced = forcedApple
        if (forced != null) {
            apple = forced
            forcedApple = null
            Log.i(TAG, "apple spawned at ${apple[0]},${apple[1]} (forced)")
            return
        }
        val open = openCells()
        if (open.isEmpty()) { endRound(true); return }
        apple = open[random.nextInt(open.size)]
        Log.i(TAG, "apple spawned at ${apple[0]},${apple[1]} (open cells=${open.size})")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.12f, 0.05f, 1f)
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

        if (state == State.PLAY && !paused) {
            tickAccum += dt
            // fixed movement ticks; display may refresh many times between them
            while (tickAccum >= tickSeconds) {
                tickAccum -= tickSeconds
                step()
            }
        }
        draw()
    }

    private fun step() {
        pendingTurn?.let { dir = it; pendingTurn = null }

        val head = snake[0]
        val nx = head[0] + dir[0]
        val ny = head[1] + dir[1]

        // fence
        if (nx < 0 || nx >= grid || ny < 0 || ny >= grid) {
            endRound(false)
            Log.i(TAG, "game over: fence at $nx,$ny")
            return
        }
        // fence posts
        if (posts.contains(nx * grid + ny)) {
            endRound(false)
            Log.i(TAG, "game over: post at $nx,$ny")
            return
        }
        // body (tail cell vacates this tick, so ignore it)
        for (i in 0 until snake.size - 1) {
            if (snake[i][0] == nx && snake[i][1] == ny) {
                endRound(false)
                Log.i(TAG, "game over: body at $nx,$ny")
                return
            }
        }

        Log.i(TAG, "step head=$nx,$ny dir=${dir[0]},${dir[1]}")
        snake.add(0, intArrayOf(nx, ny))
        if (nx == apple[0] && ny == apple[1]) {
            apples++
            Log.i(TAG, "ate apple #$apples, segments=${snake.size}")
            pushHud()
            if (apples >= target()) {
                endRound(true)
                return
            }
            spawnApple()
            pushHud()
        } else {
            snake.removeAt(snake.size - 1)
        }
    }

    private fun cellCenter(c: Int, r: Int): Pair<Float, Float> {
        return Pair(-1f + (c + 0.5f) * cell, -1f + (r + 0.5f) * cell)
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

        // fence around the orchard
        quad(0f, 1.02f, 1.06f, 0.03f, 0.9f, 0.9f, 0.9f)
        quad(0f, -1.02f, 1.06f, 0.03f, 0.9f, 0.9f, 0.9f)
        quad(-1.02f, 0f, 0.03f, 1.06f, 0.9f, 0.9f, 0.9f)
        quad(1.02f, 0f, 0.03f, 1.06f, 0.9f, 0.9f, 0.9f)

        // fence posts
        for (k in posts) {
            val (x, y) = cellCenter(k / grid, k % grid)
            quad(x, y, cell * 0.36f, cell * 0.36f, 0.45f, 0.3f, 0.12f)
        }

        // apple
        val (ax, ay) = cellCenter(apple[0], apple[1])
        quad(ax, ay, cell * 0.32f, cell * 0.32f, 1f, 0.15f, 0.15f)

        quad(ax + cell * 0.13f, ay + cell * 0.38f, cell * 0.12f, cell * 0.06f, 0.55f, 0.9f, 0.2f)

        // snake from the same grid used for movement
        for (i in snake.indices.reversed()) {
            val (x, y) = cellCenter(snake[i][0], snake[i][1])
            if (i == 0) {
                quad(x, y, cell * 0.42f, cell * 0.42f, 0.6f, 1f, 0.6f)
                // Eyes face the current heading so the next step is clear.
                for (side in -1..1 step 2) {
                    val eyeX = x + cell * 0.18f * (dir[0] - side * dir[1])
                    val eyeY = y + cell * 0.18f * (dir[1] + side * dir[0])
                    quad(eyeX, eyeY, cell * 0.085f, cell * 0.085f, 0.04f, 0.14f, 0.08f)
                }
            } else {
                quad(x, y, cell * 0.38f, cell * 0.38f, 0.2f, 0.8f, 0.3f)
            }
        }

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
        const val TAG = "OrchardSnake"
        val MENU_TEXT = "ORCHARD SNAKE\n\n" +
            "swipe to turn the snake\n" +
            "eat the target number of apples\n" +
            "fences and your own tail end it\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
