package com.ksu.phonegames.gem_swap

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
 * 12 Gem Swap: swap neighboring gems to line up 3+. The board resolves in
 * stages (swap, remove, fall, refill) with animation between grid positions;
 * gestures are accepted only once it settles. Intersecting lines count each
 * cell once; unproductive swaps reverse without spending a move; a board with
 * no legal swap is re-dealt.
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

    private val n = 6
    private val types = 3
    private var goal = 20
    private val swapBudget = 10

    private val grid = Array(n) { IntArray(n) }
    private val fallFrom = Array(n) { IntArray(n) }   // previous row for fall animation, -k for new
    private var stage = Stage.IDLE
    private var stageT = 0f
    private var pendingSwap = intArrayOf(-1, -1, -1, -1)  // r1,c1,r2,c2
    private var selected = intArrayOf(-1, -1)
    private var matches = HashSet<Int>()               // packed r*6+c, counted once
    private var gems = 0
    private var swapsLeft = swapBudget
    private var done = false
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    private var endWin = false
    var round = 1
    val maxRound = 3
    // set when an intent starts a drill; suppresses the auto start menu
    var drillMode = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var lastNanos = 0L
    private var random = Random()

    private enum class Stage { IDLE, SWAP, REMOVE, FALL, REFILL, SWAPBACK }

    private val cell = 2f / n
    private val gridTop = 0.95f
    private val gemColors = arrayOf(
        floatArrayOf(0.9f, 0.25f, 0.25f),
        floatArrayOf(0.3f, 0.8f, 0.35f),
        floatArrayOf(0.3f, 0.5f, 0.95f),
    )

    // Curated campaign boards: no starting matches and a verified legal first
    // move. Round 1 teaches a cascade, rounds 2-3 chase marked cells.
    private val OPENING = arrayOf(
        intArrayOf(0, 2, 1, 2, 1, 0),
        intArrayOf(2, 1, 2, 0, 2, 2),
        intArrayOf(1, 2, 0, 1, 0, 1),
        intArrayOf(0, 0, 1, 1, 2, 0),
        intArrayOf(1, 0, 1, 0, 0, 2),
        intArrayOf(2, 2, 0, 1, 2, 0),
    )
    private val BOARD_R2 = arrayOf(
        intArrayOf(2, 0, 1, 0, 2, 1),
        intArrayOf(1, 2, 0, 2, 1, 0),
        intArrayOf(0, 1, 2, 1, 0, 2),
        intArrayOf(1, 0, 1, 2, 1, 0),
        intArrayOf(2, 1, 0, 1, 0, 1),
        intArrayOf(0, 2, 1, 0, 2, 0),
    )
    private val BOARD_R3 = arrayOf(
        intArrayOf(0, 1, 2, 1, 0, 2),
        intArrayOf(2, 0, 1, 0, 2, 1),
        intArrayOf(1, 2, 0, 2, 1, 0),
        intArrayOf(2, 0, 1, 0, 2, 1),
        intArrayOf(0, 1, 2, 1, 0, 2),
        intArrayOf(1, 2, 0, 2, 1, 0),
    )
    // diagonal-stripe dead board: no match and no legal swap anywhere
    private val NO_SWAP_BOARD = arrayOf(
        intArrayOf(0, 2, 1, 0, 2, 1),
        intArrayOf(1, 0, 2, 1, 0, 2),
        intArrayOf(2, 1, 0, 2, 1, 0),
        intArrayOf(0, 2, 1, 0, 2, 1),
        intArrayOf(1, 0, 2, 1, 0, 2),
        intArrayOf(2, 1, 0, 2, 1, 0),
    )
    private val MARKS_R2 = listOf(0, 5, 14, 15, 20, 21, 30, 35)
    private val MARKS_R3 = listOf(0, 5, 7, 10, 14, 15, 20, 21, 25, 28, 30, 35)

    private val marked = BooleanArray(n * n)
    private val clearedMarks = HashSet<Int>()
    private var markedCount = 0

    init {
        randomBoard()
    }

    private fun loadBoard(src: Array<IntArray>) {
        for (r in 0 until n) for (c in 0 until n) grid[r][c] = src[r][c]
    }

    private fun loadMarks(keys: List<Int>) {
        marked.fill(false)
        clearedMarks.clear()
        for (k in keys) marked[k] = true
        markedCount = keys.size
    }

    /** Stable-order fill: each cell avoids the type that would complete a
     *  run with the two placed neighbours above/left, so a pass can never
     *  leave a starting match. */
    private fun stableFill() {
        for (r in 0 until n) for (c in 0 until n) {
            val banned = HashSet<Int>()
            if (c >= 2 && grid[r][c - 1] == grid[r][c - 2]) banned.add(grid[r][c - 1])
            if (r >= 2 && grid[r - 1][c] == grid[r - 2][c]) banned.add(grid[r - 1][c])
            val opts = (0 until types).filter { it !in banned }
            grid[r][c] = opts[random.nextInt(opts.size)]
        }
    }

    private fun randomBoard() {
        var tries = 0
        while (tries < 500) {
            stableFill()
            if (hasLegalSwap()) {
                pushHud()
                return
            }
            tries++
        }
        // verified fallback: the curated opening board is match-free and legal
        loadBoard(OPENING)
        Log.i(TAG, "retry cap reached - verified fallback board used")
        pushHud()
    }

    /** Practice board: swapping (2,1)<->(2,2) matches col1 rows2-4, and the
     *  fall drops a gem into place for a second (cascade) match. */
    fun practiceBoard() {
        loadBoard(OPENING)
        random = Random(PRACTICE_SEED)
        gems = 0
        swapsLeft = swapBudget
        done = false
        stage = Stage.IDLE
        selected = intArrayOf(-1, -1)
        matches.clear()
        Log.i(TAG, "practice board loaded: swap (2,1)<->(2,2) cascades")
        pushHud()
    }

    /** Single-pass fix: try every type once in random order. Unlike a reroll
     *  while-loop this always terminates, even in the pathological case where
     *  every type matches here (an unbounded reroll once hung startup -> ANR). */
    private fun fixNoMatch(r: Int, c: Int) {
        for (t in (0 until types).shuffled(random)) {
            grid[r][c] = t
            if (!createsMatchAt(r, c)) return
        }
        // every type matches: leave it; the cascade clears any stray match
    }

    private fun createsMatchAt(r: Int, c: Int): Boolean {
        val t = grid[r][c]
        var h = 1
        var i = c - 1
        while (i >= 0 && grid[r][i] == t) { h++; i-- }
        i = c + 1
        while (i < n && grid[r][i] == t) { h++; i++ }
        var v = 1
        i = r - 1
        while (i >= 0 && grid[i][c] == t) { v++; i-- }
        i = r + 1
        while (i < n && grid[i][c] == t) { v++; i++ }
        return h >= 3 || v >= 3
    }

    private fun findMatches(): HashSet<Int> {
        val out = HashSet<Int>()
        for (r in 0 until n) {
            var run = 1
            for (c in 1 until n) {
                if (grid[r][c] == grid[r][c - 1]) run++ else {
                    if (run >= 3) for (k in c - run until c) out.add(r * n + k)
                    run = 1
                }
            }
            if (run >= 3) for (k in n - run until n) out.add(r * n + k)
        }
        for (c in 0 until n) {
            var run = 1
            for (r in 1 until n) {
                if (grid[r][c] == grid[r - 1][c]) run++ else {
                    if (run >= 3) for (k in r - run until r) out.add(k * n + c)
                    run = 1
                }
            }
            if (run >= 3) for (k in n - run until n) out.add(k * n + c)
        }
        return out
    }

    fun resetClock() { lastNanos = 0L }

    private fun cellCenter(r: Int, c: Int): Pair<Float, Float> {
        return Pair(-1f + (c + 0.5f) * cell, gridTop - (r + 0.5f) * cell)
    }

    private fun cellAt(gx: Float, gy: Float): IntArray? {
        val c = ((gx + 1f) / cell).toInt()
        val r = ((gridTop - gy) / cell).toInt()
        if (r !in 0 until n || c !in 0 until n) return null
        return intArrayOf(r, c)
    }

    private fun startRound() {
        when (round) {
            1 -> { goal = 20; markedCount = 0; loadBoard(OPENING) }
            2 -> { goal = 0; loadMarks(MARKS_R2); loadBoard(BOARD_R2) }
            else -> { goal = 0; loadMarks(MARKS_R3); loadBoard(BOARD_R3) }
        }
        swapsLeft = swapBudget - (round - 1)
        done = false
        endWin = false
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "startRound round=$round/$maxRound goal=$goal swaps=$swapsLeft")
    }

    private fun startGame() {
        round = 1
        startRound()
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
        round = 1
        goal = 20
        randomBoard()
        pushEnd?.invoke(MENU_TEXT)
        pushHud()
        Log.i(TAG, "menu shown")
    }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.END -> {
                if (!endWin) startRound()
                else if (round >= maxRound) showMenu()
                else { round++; startRound() }
                return
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (done) { randomBoard(); Log.i(TAG, "restart"); return }
        if (stage != Stage.IDLE) {
            Log.i(TAG, "tap ignored: board settling")
            return
        }
        val cellPos = cellAt(gx, gy) ?: return
        if (selected[0] < 0) {
            selected = cellPos
            Log.i(TAG, "selected (${cellPos[0]},${cellPos[1]})")
            return
        }
        val dr = cellPos[0] - selected[0]
        val dc = cellPos[1] - selected[1]
        if (Math.abs(dr) + Math.abs(dc) != 1) {
            selected = intArrayOf(-1, -1)
            Log.i(TAG, "selection cleared (not adjacent)")
            return
        }
        pendingSwap = intArrayOf(selected[0], selected[1], cellPos[0], cellPos[1])
        selected = intArrayOf(-1, -1)
        // tentatively swap to test productivity
        swapCells(pendingSwap)
        val m = findMatches()
        if (m.isEmpty()) {
            swapCells(pendingSwap)   // put back immediately for the SWAPBACK animation
            stage = Stage.SWAPBACK
            stageT = 0f
            Log.i(TAG, "unproductive swap detected - reversing without spending a move")
        } else {
            matches = m
            swapsLeft--
            Log.i(TAG, "valid swap; move spent, swapsLeft=$swapsLeft")
            stage = Stage.REMOVE
            stageT = 0f
        }
        pushHud()
    }

    private fun swapCells(p: IntArray) {
        val t = grid[p[0]][p[1]]
        grid[p[0]][p[1]] = grid[p[2]][p[3]]
        grid[p[2]][p[3]] = t
    }

    private fun hasLegalSwap(): Boolean {
        for (r in 0 until n) for (c in 0 until n) {
            if (c + 1 < n) {
                swapCells(intArrayOf(r, c, r, c + 1))
                val ok = findMatches().isNotEmpty()
                swapCells(intArrayOf(r, c, r, c + 1))
                if (ok) return true
            }
            if (r + 1 < n) {
                swapCells(intArrayOf(r, c, r + 1, c))
                val ok = findMatches().isNotEmpty()
                swapCells(intArrayOf(r, c, r + 1, c))
                if (ok) return true
            }
        }
        return false
    }

    private fun ensureLegalSwapExists() {
        if (hasLegalSwap()) return
        var tries = 0
        while (!hasLegalSwap() && tries < 500) {
            stableFill()
            tries++
        }
        if (!hasLegalSwap()) loadBoard(OPENING)
        Log.i(TAG, "re-dealt board for a legal swap ($tries tries)")
    }

    private fun applyGravityAndRefill() {
        for (r in 0 until n) for (c in 0 until n) fallFrom[r][c] = r
        for (c in 0 until n) {
            var write = n - 1
            for (r in n - 1 downTo 0) {
                if (!matches.contains(r * n + c)) {
                    if (write != r) {
                        grid[write][c] = grid[r][c]
                        fallFrom[write][c] = r
                    }
                    write--
                }
            }
            var above = 1
            while (write >= 0) {
                grid[write][c] = random.nextInt(types)
                fallFrom[write][c] = -above
                above++
                write--
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.08f, 0.07f, 0.10f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        pushHud()
    }

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)

    override fun onSurfaceChanged(gl: GL10, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = height.toFloat() / width.toFloat()
        Matrix.orthoM(projectionM, 0, -1f, 1f, -h, h, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else minOf((now - lastNanos) / 1_000_000_000f, 0.05f)
        lastNanos = now
        stepStages(dt)
        draw()
    }

    /** Round 1 counts gems; rounds 2-3 need every marked cell cleared. */
    private fun roundWinMet(): Boolean {
        if (round == 1) return gems >= goal
        return markedCount > 0 && clearedMarks.size >= markedCount
    }

    fun debugClearMarks(k: Int) {
        for (key in marked.indices) {
            if (clearedMarks.size >= k) break
            if (marked[key] && !clearedMarks.contains(key)) clearedMarks.add(key)
        }
        Log.i(TAG, "debug: $k marks cleared directly")
        pushHud()
        if (roundWinMet()) finishRoundWin()
    }

    fun debugNoSwap() {
        loadBoard(NO_SWAP_BOARD)
        Log.i(TAG, "debug: no-swap board loaded, legal=${hasLegalSwap()}")
        ensureLegalSwapExists()
        Log.i(TAG, "debug: after redeal legal=${hasLegalSwap()}")
        pushHud()
    }

    fun debugRound(n: Int) {
        round = n.coerceIn(1, maxRound)
        startRound()
    }

    private fun finishRoundWin() {
        done = true
        endWin = true
        state = State.END
        val how = if (round == 1) "$gems gems cleared"
        else "all $markedCount marked cells cleared"
        pushEnd?.invoke(if (round >= maxRound)
            "ALL $maxRound ROUNDS COMPLETE!\n\n$how\n\nTAP FOR MENU"
            else "ROUND $round/$maxRound COMPLETE!\n\n$how\n" +
            "swaps left $swapsLeft\n\nTAP FOR ROUND ${round + 1}")
        Log.i(TAG, "GOAL REACHED round=$round $how")
        pushHud()
    }

    private fun stepStages(dt: Float) {
        if (stage == Stage.IDLE || done) return
        stageT += dt / 0.25f
        if (stageT < 1f) return
        stageT = 0f
        when (stage) {
            Stage.SWAP -> {
                // swap was applied in tap; go check matches again (should be non-empty)
                startRemove(findMatches())
            }
            Stage.SWAPBACK -> {
                // pendingSwap was applied then reverted in tap; nothing more to do
                stage = Stage.IDLE
                Log.i(TAG, "reversed; board settled")
            }
            Stage.REMOVE -> {
                gems += matches.size
                for (k in matches) if (marked[k]) clearedMarks.add(k)
                Log.i(TAG, "removed ${matches.size} gems (counted once each), total=$gems marks=${clearedMarks.size}/$markedCount")
                if (roundWinMet()) {
                    finishRoundWin()
                    stage = Stage.IDLE
                    return
                }
                applyGravityAndRefill()
                stage = Stage.FALL
            }
            Stage.FALL -> {
                val m = findMatches()
                if (m.isNotEmpty()) {
                    Log.i(TAG, "cascade match after fall: ${m.size} cells")
                    matches = m
                    stage = Stage.REMOVE
                } else {
                    stage = Stage.IDLE
                    if (!hasLegalSwap()) ensureLegalSwapExists()
                    if (swapsLeft <= 0 && gems < goal) {
                        done = true
                        endWin = false
                        state = State.END
                        pushEnd?.invoke("OUT OF SWAPS\n\ngems $gems/$goal\n\nTAP TO RETRY")
                        Log.i(TAG, "out of swaps with $gems/$goal gems")
                    }
                    pushHud()
                }
            }
            else -> stage = Stage.IDLE
        }
    }

    private fun startRemove(m: HashSet<Int>) {
        matches = m
        stage = Stage.REMOVE
        stageT = 0f
    }

    private fun pushHud() {
        if (round >= 2 && markedCount > 0) {
            onHud("Swaps: $swapsLeft  Marks: ${clearedMarks.size}/$markedCount" +
                if (done) "\nALL MARKS CLEARED" else "")
            return
        }
        val tail = when {
            done && gems >= goal -> "\nGOAL REACHED - tap to restart"
            done -> "\nOUT OF SWAPS - tap to restart"
            else -> ""
        }
        onHud("Round $round/$maxRound  Gems: $gems/$goal  Swaps left: $swapsLeft$tail")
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

        // The selected gem stays visible inside its border.
        if (selected[0] >= 0 && stage == Stage.IDLE) {
            val (x, y) = cellCenter(selected[0], selected[1])
            quad(x, y, cell * 0.46f, cell * 0.46f, 1f, 1f, 1f)
        }

        for (r in 0 until n) for (c in 0 until n) {
            var drawR = r.toFloat()
            var scale = 1f
            when (stage) {
                Stage.REMOVE -> if (matches.contains(r * n + c)) scale = (1.0 - stageT).coerceAtLeast(0.0).toFloat()
                Stage.FALL, Stage.REFILL -> {
                    val from = fallFrom[r][c]
                    drawR = from + (r - from) * stageT
                }
                Stage.SWAP, Stage.SWAPBACK -> {
                    val p = pendingSwap
                    val t = if (stage == Stage.SWAP) stageT else 1f - stageT
                    if (r == p[0] && c == p[1]) {
                        drawR = p[0] + (p[2] - p[0]) * t
                        val cc = c + (p[3] - p[1]) * t
                        drawCell(r, c, drawR, cc, scale)
                        continue
                    }
                    if (r == p[2] && c == p[3]) {
                        drawR = p[2] + (p[0] - p[2]) * t
                        val cc = c + (p[1] - p[3]) * t
                        drawCell(r, c, drawR, cc, scale)
                        continue
                    }
                }
                Stage.IDLE -> {}
            }
            drawCell(r, c, drawR, c.toFloat(), scale)
        }

        // marked-cell corners: which cells the round objective is about
        for (r in 0 until n) for (c in 0 until n) {
            val key = r * n + c
            if (!marked[key] || clearedMarks.contains(key)) continue
            val (x, y) = cellCenter(r, c)
            val d = cell * 0.5f - 0.035f
            quad(x - d, y - d, 0.03f, 0.03f, 1f, 0.9f, 0.3f)
            quad(x + d, y - d, 0.03f, 0.03f, 1f, 0.9f, 0.3f)
            quad(x - d, y + d, 0.03f, 0.03f, 1f, 0.9f, 0.3f)
            quad(x + d, y + d, 0.03f, 0.03f, 1f, 0.9f, 0.3f)
        }
        uploadAndDraw()
    }

    private fun drawCell(row: Int, col: Int, drawR: Float, drawC: Float, scale: Float) {
        val x = -1f + (drawC + 0.5f) * cell
        val y = gridTop - (drawR + 0.5f) * cell
        val t = grid[row][col]
        val colr = gemColors[t]
        val radius = cell * 0.40f * scale
        quad(x, y, radius, radius, colr[0], colr[1], colr[2])
        // One, two or three facets distinguish colors even in grayscale.
        for (i in 0..t) {
            val offset = (i - t * 0.5f) * radius * 0.48f
            quad(x + offset, y, radius * 0.12f, radius * 0.38f, 1f, 1f, 1f)
        }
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
        const val TAG = "GemSwap"
        private const val PRACTICE_SEED = 1L
        val MENU_TEXT = "GEM SWAP\n\n" +
            "Tap two neighboring gems\n" +
            "to line up three or more\n" +
            "3 rounds, bigger goals\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
