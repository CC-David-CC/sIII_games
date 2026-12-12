package com.ksu.phonegames.crate_keeper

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
 * 08 Crate Keeper: hand-built room. Floor/walls/targets live in one base
 * layer with keeper and crates drawn above it, so a crate moving off a target
 * uncovers the marking. A keeper step and the crate push are one move; undo
 * restores both together. Blocked moves never enter the history.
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

    // hand-built room: # wall, . floor, T target, C crate, K keeper
    // optimal move counts verified with a BFS sokoban solver: 5, 9, 17.
    // room 1 introduces pushing, room 2 teaches approaching a crate from
    // the side, room 3 forces clearing a shared pillar-gap corridor in order.
    private val rooms = arrayOf(
        arrayOf(
            "#######",
            "#..T..#",
            "#.....#",
            "#..C..#",
            "#.K...#",
            "#..C..#",
            "#..T..#",
            "#######",
        ),
        arrayOf(
            "#######",
            "#..T..#",
            "#.....#",
            "#.KCC.#",
            "#..T..#",
            "#######",
        ),
        arrayOf(
            "########",
            "#T....T#",
            "#..C...#",
            "#.#K#..#",
            "#..C...#",
            "#......#",
            "########",
        ),
    )
    private var room = 0
    private val map: Array<String> get() = rooms[room]
    private var rows = rooms[0].size
    private var cols = rooms[0][0].length
    private var cell = 2f / cols
    private var courtH = rows * cell / 2f
    private enum class State { MENU, PLAY, SOLVED, ALLDONE }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    var bestMoves = 0
    var onSaveBest: ((Int) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private var keeperR = 0
    private var keeperC = 0
    private val crates = ArrayList<IntArray>()   // [row, col]
    private val targets = ArrayList<IntArray>()
    // history entries: [keeperRow, keeperCol, crateFromRow or -1, crateFromCol or -1]
    private val history = ArrayList<IntArray>()
    private var solved = false

    private var lastNanos = 0L

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(600)
    private val colV = ArrayList<Float>(900)

    init {
        loadRoom(0)
    }

    private fun loadRoom(r: Int) {
        room = r
        rows = rooms[r].size
        cols = rooms[r][0].length
        cell = 2f / cols
        courtH = rows * cell / 2f
        reset()
    }

    private fun startGame() {
        loadRoom(0)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
    }

    private fun nextRoom() {
        loadRoom(room + 1)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "nextRoom ${room + 1}/${rooms.size}")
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
        loadRoom(0)
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun routeInput(): Boolean {
        when (state) {
            State.MENU -> { startGame(); return true }
            State.SOLVED -> { nextRoom(); return true }
            State.ALLDONE -> { showMenu(); return true }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return true
            }
        }
        return false
    }

    private fun reset() {
        keeperR = 0; keeperC = 0
        crates.clear(); targets.clear(); history.clear(); solved = false
        for (r in 0 until rows) for (c in 0 until cols) {
            when (map[r][c]) {
                'K' -> { keeperR = r; keeperC = c }
                'C' -> crates.add(intArrayOf(r, c))
                'T' -> targets.add(intArrayOf(r, c))
            }
        }
        Log.i(TAG, "reset: keeper=$keeperR,$keeperC crates=${crates.size} targets=${targets.size}")
        pushHud()
    }

    fun resetClock() { lastNanos = 0L }

    private fun isWall(r: Int, c: Int) = r !in 0 until rows || c !in 0 until cols || map[r][c] == '#'

    private fun crateAt(r: Int, c: Int): Int =
        crates.indexOfFirst { it[0] == r && it[1] == c }

    private fun isTarget(r: Int, c: Int) = targets.any { it[0] == r && it[1] == c }

    fun swipe(dr: Int, dc: Int) {
        if (routeInput()) return
        if (solved) return
        val nr = keeperR + dr
        val nc = keeperC + dc
        if (isWall(nr, nc)) {
            Log.i(TAG, "blocked: wall at $nr,$nc (not recorded)")
            return
        }
        val ci = crateAt(nr, nc)
        if (ci >= 0) {
            val br = nr + dr
            val bc = nc + dc
            if (isWall(br, bc) || crateAt(br, bc) >= 0) {
                Log.i(TAG, "blocked: crate cannot move to $br,$bc (not recorded)")
                return
            }
            // one move: keeper step + crate push, recorded together
            history.add(intArrayOf(keeperR, keeperC, crates[ci][0], crates[ci][1]))
            crates[ci][0] = br
            crates[ci][1] = bc
            keeperR = nr
            keeperC = nc
            Log.i(TAG, "move push: keeper->$keeperR,$keeperC crate-> $br,$bc history=${history.size}")
        } else {
            history.add(intArrayOf(keeperR, keeperC, -1, -1))
            keeperR = nr
            keeperC = nc
            Log.i(TAG, "move step: keeper->$keeperR,$keeperC history=${history.size}")
        }
        recomputeSolved()
        pushHud()
    }

    private val undoRect = floatArrayOf(-0.5f, -1.05f, 0.5f, -1.35f)

    fun tapAt(gx: Float, gy: Float) {
        if (routeInput()) return
        val r = undoRect
        if (gx >= r[0] && gx <= r[2] && gy >= r[3] && gy <= r[1]) undo()
    }

    fun undo() {
        if (history.isEmpty()) {
            Log.i(TAG, "undo: history empty")
            return
        }
        val h = history.removeAt(history.size - 1)
        if (h[2] >= 0) {
            // the pushed crate now sits at origin + the delta the keeper moved
            val dr = keeperR - h[0]
            val dc = keeperC - h[1]
            val ci = crateAt(h[2] + dr, h[3] + dc)
            if (ci >= 0) {
                crates[ci][0] = h[2]
                crates[ci][1] = h[3]
                Log.i(TAG, "undo push: crate back to ${h[2]},${h[3]}")
            }
        }
        keeperR = h[0]
        keeperC = h[1]
        recomputeSolved()
        pushHud()
        Log.i(TAG, "undo done: keeper=$keeperR,$keeperC history=${history.size} solved=$solved")
    }

    private fun recomputeSolved() {
        solved = targets.all { (r, c) -> crateAt(r, c) >= 0 }
        if (solved && state == State.PLAY) {
            state = if (room >= rooms.size - 1) State.ALLDONE else State.SOLVED
            if (bestMoves == 0 || history.size < bestMoves) {
                bestMoves = history.size
                onSaveBest?.invoke(bestMoves)
            }
            pushEnd?.invoke(if (state == State.ALLDONE)
                "ALL ${rooms.size} ROOMS SOLVED!\n\nbest room $bestMoves moves\n\nTAP FOR MENU"
                else "ROOM ${room + 1}/${rooms.size} SOLVED!\n\n${history.size} moves\n" +
                "best $bestMoves\n\nTAP FOR ROOM ${room + 2}")
            Log.i(TAG, "room solved! room=$room moves=${history.size} best=$bestMoves state=$state")
        }
    }

    private fun pushHud() {
        val on = targets.count { (r, c) -> crateAt(r, c) >= 0 }
        val tail = if (solved) "\nROOM SOLVED" else ""
        onHud("Room ${room + 1}/${rooms.size}  Targets: $on/${targets.size}  Moves: ${history.size}$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.09f, 0.08f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        showMenu()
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
        draw()
    }

    private fun cellCenter(r: Int, c: Int): Pair<Float, Float> {
        val x = -1f + (c + 0.5f) * cell
        val y = courtH - (r + 0.5f) * cell
        return Pair(x, y)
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

        // base layer: floor, walls, targets
        for (r in 0 until rows) for (c in 0 until cols) {
            val (x, y) = cellCenter(r, c)
            val ch = map[r][c]
            when {
                ch == '#' -> quad(x, y, cell / 2f, cell / 2f, 0.25f, 0.25f, 0.28f)
                else -> quad(x, y, cell / 2f - 0.01f, cell / 2f - 0.01f, 0.35f, 0.30f, 0.25f)
            }
            if (ch == 'T') {
                // target marking stays in the base layer, above floor
                quad(x, y, cell * 0.30f, cell * 0.30f, 0.9f, 0.8f, 0.2f)
                quad(x, y, cell * 0.16f, cell * 0.16f, 0.35f, 0.30f, 0.25f)
            }
        }

        // upper layer: crates, then keeper
        for (cr in crates) {
            val (x, y) = cellCenter(cr[0], cr[1])
            quad(x, y, cell * 0.38f, cell * 0.38f, 0.65f, 0.45f, 0.2f)
            quad(x, y, cell * 0.30f, cell * 0.30f, 0.55f, 0.36f, 0.15f)
        }
        val (kx, ky) = cellCenter(keeperR, keeperC)
        quad(kx, ky, cell * 0.30f, cell * 0.30f, 0.3f, 0.7f, 1f)

        // undo bar
        quad(0f, -1.2f, 0.5f, 0.14f, 0.5f, 0.2f, 0.2f)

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
        const val TAG = "CrateKeeper"
        val MENU_TEXT = "CRATE KEEPER\n\n" +
            "swipe to walk and push crates\n" +
            "crates only move to empty floor\n" +
            "cover every marked target\n" +
            "3 rooms, tap UNDO to rewind\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
