package com.ksu.phonegames.lantern_dungeon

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
import kotlin.math.abs

/**
 * 23 Lantern Dungeon: explore a seeded grid dungeon one step at a time. Rooms
 * and corridors come from the seed (replayable via the seed extra); the layout
 * is validated so entrance reaches key and key reaches stairs. Visible and
 * previously explored tiles are tracked separately with their own brightness;
 * creatures advance once per player move in a stable order.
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

    private val n = 10
    private val cw = 2f / n
    private fun colX(c: Int) = -1f + (c + 0.5f) * cw
    private fun rowY(r: Int) = 1.25f - r * 0.25f

    // 0 wall, 1 floor
    private val grid = Array(n) { IntArray(n) }
    private val visible = BooleanArray(n * n)
    private val explored = BooleanArray(n * n)
    private var pc = 0
    private var pr = 0
    private var kc = 0
    private var kr = 0
    private var sc = 0
    private var sr = 0
    private var hasKey = false
    private var hearts = 3
    private var turn = 0
    private var done = false
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    private var floor = 1
    private val maxFloor = 3
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var won = false
    private var seed = 7L
    private class Creature(var c: Int, var r: Int)
    private val creatures = mutableListOf<Creature>()
    var drillActive = false
    private var drillT = 0f
    private var drillIdx = 0
    private val drillDirs = listOf("U", "U", "R", "R", "D", "L")

    private fun idx(c: Int, r: Int) = r * n + c

    private class Room(val x: Int, val y: Int, val w: Int, val h: Int) {
        val cx get() = x + w / 2
        val cy get() = y + h / 2
        fun contains(c: Int, r: Int) = c in x until x + w && r in y until y + h
    }

    // Room graph, not a chain: E connects to A and B (the route choice), both
    // A and B connect to the final room T, and a grotto G hangs off A or B as
    // an optional heart reward. Key and stairs sit in different rooms chosen
    // per seed, so the route through the graph changes with the seed.
    private var hc = 0
    private var hr = 0
    private var heartGiven = false
    private var rewardViaA = true

    private fun gen(seedIn: Long) {
        seed = seedIn
        var s = seedIn
        var attempt = 0
        while (true) {
            val rnd = Random(s)
            attempt++
            for (r in 0 until n) for (c in 0 until n) grid[r][c] = 0
            val base = listOf(
                Room(1, 1, 3, 3), Room(6, 1, 3, 3), Room(1, 6, 3, 3),
                Room(7, 7, 2, 2), Room(4, 4, 3, 3),
            )
            val rooms = base.map { Room(it.x + rnd.nextInt(2), it.y + rnd.nextInt(2), it.w, it.h) }
            var ok = true
            for (i in rooms.indices) for (j in i + 1 until rooms.size) {
                val a = rooms[i]; val b = rooms[j]
                if (a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h) ok = false
            }
            if (!ok) { s += 1; continue }
            val e = rooms[0]; val a = rooms[1]; val b = rooms[2]; val t = rooms[3]; val g = rooms[4]
            for (rm in rooms) for (r in rm.y until rm.y + rm.h) for (c in rm.x until rm.x + rm.w) grid[r][c] = 1
            fun carve(r1: Room, r2: Room) {
                var c = r1.cx; var r = r1.cy
                val tc = r2.cx; val tr = r2.cy
                while (c != tc) { grid[r][c] = 1; c += if (tc > c) 1 else -1 }
                while (r != tr) { grid[r][c] = 1; r += if (tr > r) 1 else -1 }
            }
            carve(e, a); carve(e, b); carve(a, t); carve(b, t)
            rewardViaA = rnd.nextBoolean()
            carve(if (rewardViaA) a else b, g)
            pc = e.cx; pr = e.cy
            val keyRoom = rnd.nextInt(4)
            var stairsRoom = rnd.nextInt(4)
            while (stairsRoom == keyRoom) stairsRoom = rnd.nextInt(4)
            val krm = listOf(a, b, g, t)[keyRoom]
            val srm = listOf(a, b, g, t)[stairsRoom]
            kc = krm.cx; kr = krm.cy
            sc = srm.cx; sr = srm.cy
            hc = g.x + g.w - 1; hr = g.y + g.h - 1
            heartGiven = false
            // validate entrance->key, key->stairs and the optional grotto reward
            if (!reach(pc, pr, kc, kr) || !reach(kc, kr, sc, sr) || !reach(pc, pr, hc, hr)) {
                s += 1; continue
            }
            creatures.clear()
            var guard = 0
            while (creatures.size < 3 && guard < 80) {
                guard++
                val c = rnd.nextInt(n)
                val r = rnd.nextInt(n)
                if (grid[r][c] != 1) continue
                if (rooms.none { it.contains(c, r) }) continue
                if (abs(c - pc) + abs(r - pr) < 4) continue
                if (c == kc && r == kr) continue
                if (c == sc && r == sr) continue
                if (c == hc && r == hr) continue
                if (creatures.any { it.c == c && it.r == r }) continue
                creatures.add(Creature(c, r))
            }
            if (creatures.size < 3) { s += 1; continue }
            Log.i(TAG, "seed=$s graph E-A,E-B,A-T,B-T,${if (rewardViaA) "A" else "B"}-grotto: " +
                "entrance=($pc,$pr) key=${"ABGT"[keyRoom]}($kc,$kr) stairs=${"ABGT"[stairsRoom]}($sc,$sr) " +
                "heart=($hc,$hr) creatures=" + creatures.joinToString { "(${it.c},${it.r})" } +
                " (validated, attempt $attempt)")
            return
        }
    }

    private fun reach(fc: Int, fr: Int, tc: Int, tr: Int): Boolean {
        val seen = BooleanArray(n * n)
        val q = ArrayDeque<Int>()
        seen[idx(fr, fc)] = true
        q.addLast(idx(fc, fr))
        while (q.isNotEmpty()) {
            val cur = q.removeFirst()
            val c = cur % n; val r = cur / n
            if (c == tc && r == tr) return true
            for ((dc, dr) in listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0)) {
                val nc = c + dc; val nr = r + dr
                if (nc !in 0 until n || nr !in 0 until n) continue
                if (grid[nr][nc] != 1) continue
                val k = idx(nc, nr)
                if (seen[k]) continue
                seen[k] = true
                q.addLast(k)
            }
        }
        return false
    }

    private fun updateLantern() {
        for (r in 0 until n) for (c in 0 until n) {
            val d = maxOf(abs(c - pc), abs(r - pr))
            if (d <= 2) {
                visible[idx(c, r)] = true
                explored[idx(c, r)] = true
            } else visible[idx(c, r)] = false
        }
    }

    private fun startGame() {
        floor = 1
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame floor 1/$maxFloor")
    }

    private fun nextFloor() {
        floor++
        hearts = hearts.coerceAtMost(3)
        turn = 0
        done = false
        won = false
        hasKey = false
        gen(seed + floor * 100L)
        for (i in 0 until n * n) { visible[i] = false; explored[i] = false }
        updateLantern()
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "nextFloor $floor/$maxFloor")
    }

    private fun endFloor() {
        done = true
        state = State.END
        pushEnd?.invoke(if (floor < maxFloor)
            "FLOOR $floor CLEARED!\n\nhearts $hearts\n\nTAP FOR FLOOR ${floor + 1}"
            else "DUNGEON ESCAPED!\n\nall $maxFloor floors cleared\nhearts $hearts\n\nTAP FOR MENU")
        Log.i(TAG, "floor $floor escaped won=$won hearts=$hearts")
    }

    private fun endDeath() {
        done = true
        state = State.END
        pushEnd?.invoke("LOST TO THE DUNGEON\n\nhearts 0 on floor $floor/$maxFloor\n\nTAP TO RETRY")
        Log.i(TAG, "died on floor $floor")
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
        floor = 1
        restart()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun tapAny() {
        when (state) {
            State.MENU -> startGame()
            State.END -> {
                if (won && floor < maxFloor) nextFloor()
                else if (won) showMenu()
                else startGame()
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
            }
        }
    }

    fun moveDir(dir: String) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.END -> {
                if (won && floor < maxFloor) nextFloor()
                else if (won) showMenu()
                else startGame()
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
        val dc = if (dir == "R") 1 else if (dir == "L") -1 else 0
        val dr = if (dir == "D") 1 else if (dir == "U") -1 else 0
        val nc = pc + dc
        val nr = pr + dr
        if (nc !in 0 until n || nr !in 0 until n || grid[nr][nc] != 1) {
            Log.i(TAG, "bump wall ($dir) - turn unchanged (turn=$turn)")
            return
        }
        pc = nc; pr = nr
        turn++
        if (!hasKey && pc == kc && pr == kr) {
            hasKey = true
            Log.i(TAG, "key picked up at ($pc,$pr) on turn $turn")
        }
        if (!heartGiven && pc == hc && pr == hr) {
            heartGiven = true
            hearts = minOf(hearts + 1, 4)
            Log.i(TAG, "optional reward: grotto heart +1 at ($pc,$pr) on turn $turn (hearts=$hearts)")
        }
        if (pc == sc && pr == sr) {
            if (hasKey) {
                won = true
                endFloor()
            } else {
                Log.i(TAG, "stairs locked - need the key")
            }
        }
        // creatures advance once per player move, stable order
        for ((ci, cr) in creatures.withIndex()) {
            if (abs(cr.c - pc) + abs(cr.r - pr) == 1) {
                hearts--
                Log.i(TAG, "turn $turn: slime $ci hits player - hearts=$hearts")
                if (hearts <= 0) {
                    endDeath()
                }
                continue
            }
            val ddx = pc - cr.c
            val ddy = pr - cr.r
            val opts = if (abs(ddx) >= abs(ddy))
                listOf(intArrayOf(Integer.signum(ddx), 0), intArrayOf(0, Integer.signum(ddy)))
            else listOf(intArrayOf(0, Integer.signum(ddy)), intArrayOf(Integer.signum(ddx), 0))
            for (o in opts) {
                if (o[0] == 0 && o[1] == 0) continue
                val tc = cr.c + o[0]; val tr = cr.r + o[1]
                if (tc !in 0 until n || tr !in 0 until n || grid[tr][tc] != 1) continue
                if (tc == pc && tr == pr) continue
                if (creatures.any { it !== cr && it.c == tc && it.r == tr }) continue
                cr.c = tc; cr.r = tr
                break
            }
        }
        Log.i(TAG, "turn $turn: player ($pc,$pr) creatures=" +
            creatures.joinToString { "(${it.c},${it.r})" })
        updateLantern()
        pushHud()
    }

    var movesScript: List<String>? = null
    private var moveIdx = 0
    private var moveT = 0f

    private fun update(dt: Float) {
        val script = movesScript
        if (script != null) {
            if (state != State.PLAY || paused || done) return
            moveT += dt
            while (moveIdx < script.size && moveT >= (moveIdx + 1) * 0.35f) {
                val d = script[moveIdx]
                moveIdx++
                Log.i(TAG, "script: move $d")
                moveDir(d)
            }
            return
        }
        if (!drillActive) return
        drillT += dt
        while (drillIdx < drillDirs.size + 1 && drillT >= (drillIdx + 1) * 0.6f) {
            drillIdx++
            if (drillIdx <= drillDirs.size) {
                Log.i(TAG, "drill: opening move ${drillDirs[drillIdx - 1]}")
                moveDir(drillDirs[drillIdx - 1])
            } else {
                // bump test: find any direction that is a wall and verify no turn change
                val before = turn
                for (d in listOf("U", "D", "L", "R")) {
                    val dc = if (d == "R") 1 else if (d == "L") -1 else 0
                    val dr = if (d == "D") 1 else if (d == "U") -1 else 0
                    val nc = pc + dc; val nr = pr + dr
                    if (nc !in 0 until n || nr !in 0 until n || grid[nr][nc] != 1) {
                        Log.i(TAG, "drill: bump test with $d (turn=$before)")
                        moveDir(d)
                        break
                    }
                }
                Log.i(TAG, "drill: bump test done - turn still $turn (was $before)")
            }
        }
    }

    fun restart() {
        hearts = 3
        turn = 0
        done = false
        won = false
        hasKey = false
        drillIdx = 0
        drillT = 0f
        gen(seed)
        for (i in 0 until n * n) { visible[i] = false; explored[i] = false }
        updateLantern()
        Log.i(TAG, "restart with same seed=$seed")
        pushHud()
    }

    fun start(seedIn: Long) {
        gen(seedIn)
        updateLantern()
        pushHud()
    }

    private fun pushHud() {
        onHud(if (done) {
            if (won) "Escaped! hearts=$hearts - tap to restart" else "Lost to the dungeon - tap to restart"
        } else "Floor $floor/$maxFloor  Hearts $hearts  turn $turn  key=${if (hasKey) "yes" else "no"}" +
            "  heart=${if (heartGiven) "yes" else "no"}")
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
        GLES20.glClearColor(0.02f, 0.02f, 0.03f, 1f)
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
        // tiles: visible bright, explored dim, unknown black
        for (r in 0 until n) for (c in 0 until n) {
            val k = idx(c, r)
            if (!visible[k] && !explored[k]) continue
            val lit = if (visible[k]) 1f else 0.3f
            if (grid[r][c] == 1) {
                quad(colX(c), rowY(r), cw / 2f * 0.92f, 0.115f, 0.35f * lit, 0.30f * lit, 0.22f * lit)
            } else {
                quad(colX(c), rowY(r), cw / 2f * 0.92f, 0.115f, 0.16f * lit, 0.16f * lit, 0.20f * lit)
            }
        }
        // items and creatures only where the lantern reveals them
        val kv = idx(kc, kr)
        if (visible[kv] || explored[kv]) {
            quad(colX(kc), rowY(kr), cw * 0.2f, 0.05f, 0.9f * (if (visible[kv]) 1f else 0.3f),
                0.75f * (if (visible[kv]) 1f else 0.3f), 0.2f)
        }
        if (!heartGiven) {
            val hv = idx(hc, hr)
            if (visible[hv] || explored[hv]) {
                val lit = if (visible[hv]) 1f else 0.3f
                quad(colX(hc), rowY(hr), cw * 0.18f, 0.045f, 0.95f * lit, 0.4f * lit, 0.6f * lit)
            }
        }
        val sv = idx(sc, sr)
        if (visible[sv] || explored[sv]) {
            val lit = if (visible[sv]) 1f else 0.3f
            quad(colX(sc), rowY(sr), cw * 0.25f, 0.06f, 0.7f * lit, 0.7f * lit, 0.75f * lit)
        }
        for (cr in creatures) {
            val k = idx(cr.c, cr.r)
            if (!visible[k]) continue
            quad(colX(cr.c), rowY(cr.r), cw * 0.22f, 0.055f, 0.85f, 0.2f, 0.2f)
        }
        quad(colX(pc), rowY(pr), cw * 0.25f, 0.06f, 0.95f, 0.8f, 0.3f)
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

    fun resetClock() { lastNanos = 0L }

    companion object {
        const val TAG = "LanternDun"
        val MENU_TEXT = "LANTERN DUNGEON\n\n" +
            "swipe to step one tile\n" +
            "the dungeon is a room graph:\n" +
            "two routes to the final room,\n" +
            "a grotto branch with an optional\n" +
            "heart reward\n" +
            "key and stairs move per seed\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
