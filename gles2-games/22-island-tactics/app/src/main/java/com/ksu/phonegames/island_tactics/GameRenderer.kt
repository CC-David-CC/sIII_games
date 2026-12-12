package com.ksu.phonegames.island_tactics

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
 * 22 Island Tactics: hot-seat tactics on a 6x6 island. Grass costs 1, hills 2;
 * occupied squares block. Reachability is a cost search outward from the
 * selected scout (Dijkstra over terrain costs, budget 2); the highlighted set
 * doubles as the validation set for the final tap. Selection and the used-move
 * flag stay with the active side; drawing order is terrain, highlights, units,
 * then the active player marker.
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
    private val cw = 2f / n
    private fun colX(c: Int) = -1f + (c + 0.5f) * cw
    private fun rowY(r: Int) = 1.2f - r * 0.45f

    // three balanced maps (min travel cost to each lighthouse verified equal
    // offline in /tmp/gs/tactics22.py: 8/8, 9/9, 8/8; none allows a 2-move rush)
    private class MapSpec(val name: String, val hills: Set<Int>, val lh0: IntArray, val lh1: IntArray,
                          val p0: List<IntArray>, val p1: List<IntArray>)
    private fun hills(vararg cells: Pair<Int, Int>) = cells.map { it.first * n + it.second }.toSet()
    private val MAPS = listOf(
        MapSpec("winding pair", hills(3 to 1, 3 to 2, 2 to 4),
            intArrayOf(0, 0), intArrayOf(5, 5),
            listOf(intArrayOf(1, 1), intArrayOf(0, 2)), listOf(intArrayOf(4, 4), intArrayOf(5, 3))),
        MapSpec("twin gates", hills(0 to 2, 1 to 2, 3 to 2, 4 to 2, 0 to 3, 1 to 3, 3 to 3, 4 to 3),
            intArrayOf(0, 0), intArrayOf(5, 5),
            listOf(intArrayOf(0, 1), intArrayOf(1, 0)), listOf(intArrayOf(5, 4), intArrayOf(4, 5))),
        MapSpec("crossroads", hills(2 to 1, 3 to 1, 2 to 2, 3 to 2, 0 to 3, 5 to 3),
            intArrayOf(0, 5), intArrayOf(5, 0),
            listOf(intArrayOf(0, 4), intArrayOf(1, 4)), listOf(intArrayOf(5, 1), intArrayOf(4, 1))),
    )
    private var mapIdx = 0
    private var gameNo = 1
    private var opener = 0
    var forceMap = 0
    private var practice = false
    private var lastMove = "none"
    private val curMap get() = MAPS[mapIdx]

    private class Scout(val player: Int, var c: Int, var r: Int)

    private val units = mutableListOf(
        Scout(0, 1, 1), Scout(0, 0, 2), Scout(1, 4, 4), Scout(1, 5, 3),
    )
    private var active = 0
    private var selected: Scout? = null
    private val reach = HashMap<Int, Int>()  // c*6+r -> cost
    private var done = false
    private var winner = -1
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    private var matchOver = false
    val matchWins = intArrayOf(0, 0)
    var onSaveMatch: ((Int, Int) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private fun unitAt(c: Int, r: Int): Scout? =
        units.firstOrNull { it.c == c && it.r == r }

    private fun costOf(c: Int, r: Int) = if (curMap.hills.contains(c * n + r)) 2 else 1

    /** Cost search outward from the selected scout; occupied squares block. */
    private fun computeReach(u: Scout) {
        reach.clear()
        val best = HashMap<Int, Int>()
        best[u.c * n + u.r] = 0
        val frontier = ArrayDeque<Int>()
        frontier.addLast(u.c * n + u.r)
        while (frontier.isNotEmpty()) {
            val cur = frontier.removeFirst()
            val cc = cur / n
            val cr = cur % n
            val d = best[cur]!!
            for ((dc, dr) in listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0)) {
                val nc = cc + dc
                val nr = cr + dr
                if (nc !in 0 until n || nr !in 0 until n) continue
                if (unitAt(nc, nr) != null) continue
                val nd = d + costOf(nc, nr)
                if (nd > 2) continue
                val key = nc * n + nr
                val old = best[key]
                if (old == null || nd < old) {
                    best[key] = nd
                    frontier.addLast(key)
                }
            }
        }
        reach.putAll(best.filterKeys { it != u.c * n + u.r })
    }

    fun startMatch(practice: Boolean) {
        this.practice = practice
        matchWins[0] = 0
        matchWins[1] = 0
        matchOver = false
        gameNo = 1
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startMatch: ${if (practice) "practice vs bot" else "two-player match"}")
    }

    private fun nextGame() {
        matchOver = false
        gameNo++
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "nextGame: game $gameNo on map ${mapIdx + 1}/3")
    }

    private fun endGame(w: Int) {
        done = true
        winner = w
        matchWins[w]++
        onSaveMatch?.invoke(matchWins[0], matchWins[1])
        matchOver = matchWins[w] >= 2
        state = State.END
        pushEnd?.invoke(if (matchOver)
            "P$w WINS THE MATCH!\n\nmatch ${matchWins[0]}-${matchWins[1]}\n\nTAP FOR MENU"
            else "P$w WINS THE GAME!\n\nmatch ${matchWins[0]}-${matchWins[1]}\n\nTAP FOR NEXT GAME")
        Log.i(TAG, "P$w wins; match ${matchWins[0]}-${matchWins[1]} matchOver=$matchOver")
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
        matchOver = false
        restart()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun tapCell(c: Int, r: Int) {
        when (state) {
            State.MENU -> { startMatch(false); return }
            State.END -> {
                if (matchOver) showMenu() else nextGame()
                return
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (done) { restart(); return }
        if (c !in 0 until n || r !in 0 until n) return
        val u = unitAt(c, r)
        if (u != null) {
            if (u.player != active) {
                Log.i(TAG, "tap rejected: scout belongs to P${u.player}; active side is P$active")
                return
            }
            selected = u
            computeReach(u)
            val list = reach.entries.sortedBy { it.value }.joinToString { "(%d,%d)c%d".format(it.key / n, it.key % n, it.value) }
            Log.i(TAG, "P$active selected scout at ($c,$r); reachable: $list")
            pushHud()
            return
        }
        val sel = selected ?: run {
            Log.i(TAG, "tap ignored: select one of your scouts first")
            return
        }
        val key = c * n + r
        val cost = reach[key]
        if (cost == null) {
            Log.i(TAG, "tap rejected: ($c,$r) not in reachable set (needs more than 2 points or blocked)")
            return
        }
        doMove(sel, c, r, cost)
    }

    private fun doMove(sel: Scout, c: Int, r: Int, cost: Int) {
        val from = "(${sel.c},${sel.r})"
        sel.c = c
        sel.r = r
        lastMove = "P${sel.player} $from->($c,$r)"
        Log.i(TAG, "P${sel.player} scout moves $from to ($c,$r) cost $cost")
        val rivalLh = if (sel.player == 0) curMap.lh1 else curMap.lh0
        if (c == rivalLh[0] && r == rivalLh[1]) {
            endGame(sel.player)
        }
        selected = null
        reach.clear()
        active = 1 - active
        Log.i(TAG, "turn passed to P$active")
        pushHud()
    }

    /** Simple practice bot: step toward the human's lighthouse. */
    private fun botStep() {
        var bestU: Scout? = null
        var bestKey = -1
        var bestD = 99
        var bestCost = -1
        for (u in units) {
            if (u.player != 1) continue
            computeReach(u)
            for ((key, cost) in reach) {
                val dc = key / n
                val dr = key % n
                val d = Math.abs(dc - curMap.lh0[0]) + Math.abs(dr - curMap.lh0[1])
                if (d < bestD || (d == bestD && cost > bestCost)) {
                    bestD = d; bestCost = cost; bestU = u; bestKey = key
                }
            }
        }
        val u = bestU ?: return
        val dc = bestKey / n
        val dr = bestKey % n
        Log.i(TAG, "bot: scout (${u.c},${u.r}) -> ($dc,$dr) toward your lighthouse (dist $bestD)")
        doMove(u, dc, dr, reach[bestKey] ?: 1)
    }

    var movesScript: List<Pair<Int, Int>>? = null
    private var moveIdx = 0
    private var moveT = 0f
    private var aiT = 0f

    private fun update(dt: Float) {
        if (state != State.PLAY || paused || done) return
        val script = movesScript
        if (script != null) {
            moveT += dt
            while (moveIdx < script.size && moveT >= (moveIdx + 1) * 0.7f) {
                val (c, r) = script[moveIdx]
                moveIdx++
                Log.i(TAG, "script: tapCell($c,$r)")
                tapCell(c, r)
            }
            return
        }
        if (practice && active == 1) {
            aiT += dt
            if (aiT >= 0.8f) {
                aiT = 0f
                botStep()
            }
        }
    }

    fun restart() {
        done = false
        winner = -1
        mapIdx = if (forceMap in 1..MAPS.size) forceMap - 1 else (gameNo - 1) % MAPS.size
        opener = if (gameNo % 2 == 1) 0 else 1
        active = opener
        selected = null
        reach.clear()
        lastMove = "none"
        aiT = 0f
        units.clear()
        for (p in curMap.p0) units.add(Scout(0, p[0], p[1]))
        for (p in curMap.p1) units.add(Scout(1, p[0], p[1]))
        Log.i(TAG, "restart: map ${mapIdx + 1}/3 '${curMap.name}' - P$opener opens, scouts reset")
        pushHud()
    }

    private fun pushHud() {
        onHud(when {
            done -> "P$winner wins the game - tap to ${if (matchOver) "menu" else "next map"}"
            else -> "Map ${mapIdx + 1}/3   ${if (practice) "vs bot" else "2 players"}" +
                "\n${if (active == 0) "Red" else "Blue"} to move" +
                if (lastMove == "none") "" else "   $lastMove"
        })
    }

    private var lastNanos = 0L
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
        GLES20.glClearColor(0.10f, 0.20f, 0.35f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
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
        update(dt)
        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float, a: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b); colV.add(a)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        // 1. terrain of the current map
        for (r in 0 until n) for (c in 0 until n) {
            val hill = curMap.hills.contains(c * n + r)
            val (g1, g2, g3) = if (hill) Triple(0.55f, 0.45f, 0.25f) else Triple(0.20f, 0.45f, 0.22f)
            quad(colX(c), rowY(r), cw / 2f * 0.94f, 0.45f / 2f * 0.94f, g1, g2, g3, 1f)
        }
        quad(colX(curMap.lh0[0]), rowY(curMap.lh0[1]), cw * 0.3f, 0.14f, 0.9f, 0.3f, 0.3f, 1f)
        quad(colX(curMap.lh1[0]), rowY(curMap.lh1[1]), cw * 0.3f, 0.14f, 0.3f, 0.5f, 0.95f, 1f)
        // 2. destination highlights from the same set used to validate taps
        for ((key, cost) in reach) {
            val a = if (cost == 2) 0.22f else 0.30f
            quad(colX(key / n), rowY(key % n), cw * 0.4f, 0.16f, 1f, 1f, 1f, a)
        }
        // selected scout gets a white halo so control/selection is obvious
        selected?.let { s ->
            quad(colX(s.c), rowY(s.r), cw * 0.4f, 0.19f, 1f, 1f, 1f, 0.35f)
        }
        // 3. unit symbols
        for (u in units) {
            val (r, g, b) = if (u.player == 0) Triple(0.95f, 0.35f, 0.35f) else Triple(0.35f, 0.55f, 0.95f)
            quad(colX(u.c), rowY(u.r), cw * 0.28f, 0.13f, r, g, b, 1f)
        }
        // 4. active player marker
        val (mr, mg, mb) = if (active == 0) Triple(0.95f, 0.35f, 0.35f) else Triple(0.35f, 0.55f, 0.95f)
        quad(-0.85f, 1.62f, 0.1f, 0.06f, mr, mg, mb, 1f)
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
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 0, cb)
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

    fun resetClock() { lastNanos = 0L }

    companion object {
        const val TAG = "IslandTactics"
        val MENU_TEXT = "ISLAND TACTICS\n\n" +
            "tap TOP half: two-player match\n" +
            "tap BOTTOM half: practice vs bot\n" +
            "move a scout up to 2 points\n" +
            "grass costs 1, hills cost 2\n" +
            "reach the rival lighthouse\n" +
            "first to 2 match wins\n" +
            "3 maps rotate, opener alternates\n\n" +
            "TAP A HALF TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
