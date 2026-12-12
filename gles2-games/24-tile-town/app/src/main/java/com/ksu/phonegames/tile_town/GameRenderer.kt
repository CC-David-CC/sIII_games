package com.ksu.phonegames.tile_town

import com.ksu.phonegames.core.Session
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "TileTown"
        val MENU_TEXT = "TILE TOWN\n\n" +
            "five sites, each with its own\n" +
            "rivers, rocks and goal\n" +
            "connected homes pay tax\n" +
            "but the day limit keeps you honest\n" +
            "UNDO refunds a misplacement\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
        const val COLS = 9
        const val ROWS = 10
        const val TS = 80
        const val OY = 160
        val HH = 1280f / 720f
    }

    var pushHud: ((String) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    var forceLevel = 0
    private var endKind = 0
    var seed = 1
    var drill = false

    // 0 empty 1 hall 2 road 3 home 4 park 6 river 7 rock
    private val grid = IntArray(COLS * ROWS)
    private class Site(val name: String, val hall: Int, val river: List<Int>, val rock: List<Int>, val coins: Int)
    private fun ci(c: Int, r: Int) = r * COLS + c
    private val SITES = listOf(
        Site("open meadow", ci(4, 4), emptyList(), emptyList(), 60),
        Site("river split", ci(2, 4),
            (0..9).filter { it != 4 && it != 5 }.map { ci(6, it) }, emptyList(), 60),
        Site("rocky knoll", ci(4, 7), emptyList(),
            listOf(ci(4, 4), ci(3, 3), ci(5, 3), ci(2, 5), ci(6, 5)), 60),
        Site("twin rivers", ci(4, 5),
            (0 until COLS).filter { c -> c != 2 && c != 6 }.map { ci(it, 4) } +
                (0 until COLS).filter { c -> c != 2 && c != 6 }.map { ci(it, 6) },
            emptyList(), 70),
        Site("high valley", ci(4, 4),
            listOf(ci(7, 0), ci(7, 1), ci(7, 2), ci(7, 6), ci(7, 7), ci(7, 8), ci(7, 9)),
            listOf(ci(2, 2), ci(6, 6)), 70),
    )
    private fun site() = SITES[(level - 1).coerceIn(0, SITES.size - 1)]
    private fun needHomes() = if (level == 3 || level == 5) 4 else 3
    private fun dayCap() = when (level) { 1 -> 8; 2 -> 9; 3 -> 9; 4 -> 10; else -> 12 }
    private fun goalText() = when (level) {
        1 -> "homes + park, day 8"
        2 -> "one home east of the river, day 9"
        3 -> "4 homes, two touching, day 9"
        4 -> "roads touch both banks, day 10"
        else -> "4 homes and keep 10 coins, day 12"
    }
    private var coins = 60
    private var day = 0
    private var tool = 0
    private var cursor = -1
    private var complete = false
    private var menu = true
    private var paused = false
    private var campaignDone = false
    val maxLevel = 5
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    private val netRoads = HashSet<Int>()
    private val netHomes = HashSet<Int>()
    private val ev = ArrayDeque<Int>()
    private var drillT = 0L
    private var drillStep = 0
    private val placeStack = ArrayList<Int>()
    var tapScript: List<IntArray>? = null
    private var scriptT = 0L
    private var scriptStep = 0

    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(6000 * 2)
    private val colArr = FloatArray(6000 * 4)
    private var nV = 0

    private fun px2x(px: Float) = px / 720f * 2f - 1f
    private fun px2y(py: Float) = HH * (1f - py / 640f)
    private fun vx(x: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        posArr[nV * 2] = x; posArr[nV * 2 + 1] = y
        colArr[nV * 4] = r; colArr[nV * 4 + 1] = g; colArr[nV * 4 + 2] = b; colArr[nV * 4 + 3] = a
        nV++
    }
    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float, a: Float) {
        vx(cx - hw, cy - hh, r, g, b, a); vx(cx + hw, cy - hh, r, g, b, a); vx(cx + hw, cy + hh, r, g, b, a)
        vx(cx - hw, cy - hh, r, g, b, a); vx(cx + hw, cy + hh, r, g, b, a); vx(cx - hw, cy + hh, r, g, b, a)
    }
    private fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, r: Float, g: Float, b: Float, a: Float) {
        vx(x1, y1, r, g, b, a); vx(x2, y2, r, g, b, a); vx(x3, y3, r, g, b, a)
    }
    private fun disc(cx: Float, cy: Float, rad: Float, r: Float, g: Float, b: Float, a: Float) {
        var px = cx + rad; var py = cy
        for (i in 0 until 10) {
            val an = (i + 1) * 0.62831853f
            val nx = cx + rad * kotlin.math.cos(an).toFloat()
            val ny = cy + rad * kotlin.math.sin(an).toFloat()
            tri(cx, cy, px, py, nx, ny, r, g, b, a)
            px = nx; py = ny
        }
    }
    private fun cellQuad(c: Int, r: Int, hw: Float, rCol: Float, gCol: Float, bCol: Float, a: Float) {
        val cx = px2x(c * TS + 40f); val cy = px2y(OY + r * TS + 40f)
        val h = hw / 720f * 2f
        quad(cx, cy, h, h, rCol, gCol, bCol, a)
    }

    fun touch(px: Float, py: Float) { synchronized(ev) { ev.addLast(px.toInt()); ev.addLast(py.toInt()) } }

    private fun nameOf(t: Int) = when (t) { 0 -> "road"; 1 -> "home"; else -> "park" }
    private fun costOf(t: Int) = when (t) { 0 -> 4; 1 -> 10; else -> 6 }
    private fun nbs(i: Int): IntArray {
        val c = i % COLS; val r = i / COLS
        val out = ArrayList<Int>()
        if (c > 0) out.add(i - 1)
        if (c < COLS - 1) out.add(i + 1)
        if (r > 0) out.add(i - COLS)
        if (r < ROWS - 1) out.add(i + COLS)
        return out.toIntArray()
    }

    private fun availText(c: Int, r: Int): String {
        val i = r * COLS + c
        return when {
            grid[i] != 0 -> "no(occupied)"
            coins < costOf(tool) -> "no(coins)"
            else -> "yes"
        }
    }

    private fun recompute() {
        netRoads.clear(); netHomes.clear()
        val st = ArrayDeque<Int>()
        for (i in nbs(site().hall)) {
            if (grid[i] == 2 && !netRoads.contains(i)) { netRoads.add(i); st.addLast(i) }
        }
        while (st.isNotEmpty()) {
            val i = st.removeLast()
            for (j in nbs(i)) {
                if (grid[j] == 2 && !netRoads.contains(j)) { netRoads.add(j); st.addLast(j) }
            }
        }
        for (i in 0 until grid.size) {
            if (grid[i] != 3) continue
            var cnt = 0
            for (j in nbs(i)) if (netRoads.contains(j)) cnt++
            if (cnt > 0) netHomes.add(i)
            if (cnt >= 2) Log.i(TAG, "home (${i % COLS},${i / COLS}) touches $cnt network roads, counted once")
        }
    }

    private fun place(i: Int) {
        val cost = costOf(tool)
        if (grid[i] == 6 || grid[i] == 7) {
            Log.i(TAG, "cell (${i % COLS},${i / COLS}) is ${if (grid[i] == 6) "river" else "rock"} - cannot build")
            cursor = -1; return
        }
        if (grid[i] != 0) { Log.i(TAG, "cell (${i % COLS},${i / COLS}) occupied - nothing placed"); cursor = -1; return }
        if (coins < cost) { Log.i(TAG, "not enough coins for ${nameOf(tool)} at (${i % COLS},${i / COLS})"); return }
        coins -= cost
        grid[i] = when (tool) { 0 -> 2; 1 -> 3; else -> 4 }
        placeStack.add(i)
        Log.i(TAG, "place ${nameOf(tool)} (${i % COLS},${i / COLS}) cost=$cost coins=$coins")
        recompute()
        cursor = -1
    }

    private fun undo() {
        val i = placeStack.removeLastOrNull() ?: run {
            Log.i(TAG, "undo: nothing to undo")
            return
        }
        val t = when (grid[i]) { 2 -> 0; 3 -> 1; else -> 2 }
        val refund = costOf(t)
        coins += refund
        grid[i] = 0
        Log.i(TAG, "undo ${nameOf(t)} (${i % COLS},${i / COLS}) refund=$refund coins=$coins")
        recompute()
        cursor = -1
    }

    private fun resetTown() {
        val s = site()
        grid.fill(0)
        for (c in s.river) grid[c] = 6
        for (c in s.rock) grid[c] = 7
        grid[s.hall] = 1
        coins = s.coins
        day = 0
        complete = false
        cursor = -1
        placeStack.clear()
        recompute()
        Log.i(TAG, "resetTown level=$level site='${s.name}' hall=(${s.hall % COLS},${s.hall / COLS}) " +
            "river=${s.river.size} rock=${s.rock.size} coins=$coins goal: ${goalText()}")
    }

    private fun startGame() {
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel in 1..maxLevel) forceLevel else 1
        resetTown()
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
    }

    override fun togglePause() {
        if (menu || endKind != 0) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        menu = true
        paused = false
        campaignDone = false
        level = 1
        resetTown()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun advanceDay() {
        recompute()
        val n = netHomes.size
        val tax = n * 6
        coins += tax
        day++
        Log.i(TAG, "day $day tax=$tax ($n connected homes) coins=$coins")
        if (!complete && n >= needHomes() && extraOk()) {
            var parkOk = false
            for (i in 0 until grid.size) {
                if (grid[i] != 4) continue
                for (j in nbs(i)) if (netHomes.contains(j)) parkOk = true
            }
            if (parkOk) {
                complete = true
                endKind = 1
                campaignDone = level >= maxLevel
                Log.i(TAG, "TOWN COMPLETE day=$day homes=$n park=yes coins=$coins level=$level")
                pushEnd?.invoke(if (campaignDone)
                    "CAMPAIGN COMPLETE!\n\n$level towns built\n\nTAP FOR MENU"
                    else "TOWN COMPLETE!\nday=$day coins=$coins\n\nTAP FOR NEXT TOWN")
            }
        }
        if (!complete && day > dayCap()) {
            endKind = 2
            pushEnd?.invoke("TOWN FAILED\n\nday limit (${dayCap()}) reached\nwaiting for tax cost too much\n\nTAP TO RETRY")
            Log.i(TAG, "town failed: day $day over cap ${dayCap()}")
        }
    }

    private fun extraOk(): Boolean = when (level) {
        2 -> netHomes.any { it % COLS > 6 }
        3 -> netHomes.any { h -> netHomes.any { o ->
            o != h && kotlin.math.abs(o % COLS - h % COLS) + kotlin.math.abs(o / COLS - h / COLS) == 1
        } }
        4 -> netRoads.any { it / COLS < 4 } && netRoads.any { it / COLS > 6 }
        5 -> coins >= 10
        else -> true
    }

    private fun handleTouch(px: Int, py: Int) {
        if (menu) { startGame(); return }
        if (paused) {
            paused = false
            pushEnd?.invoke(null)
            Log.i(TAG, "resume")
            return
        }
        if (endKind != 0) {
            if (campaignDone) { showMenu(); return }
            if (endKind == 1) level++
            endKind = 0
            resetTown()
            pushEnd?.invoke(null)
            return
        }
        if (py in 980..1060) {
            when {
                px in 20..220 -> tool = 0
                px in 260..460 -> tool = 1
                px in 500..700 -> tool = 2
                px in 740..940 -> { undo(); return }
            }
            cursor = -1
            Log.i(TAG, "tool=${nameOf(tool)}")
            return
        }
        if (py in 1120..1210 && px in 240..480) { advanceDay(); return }
        if (py >= OY && py < OY + ROWS * TS && px >= 0 && px < COLS * TS) {
            val c = px / TS; val r = (py - OY) / TS
            val i = r * COLS + c
            if (cursor == i) place(i) else {
                cursor = i
                Log.i(TAG, "preview ($c,$r) avail=${availText(c, r)} cost=${costOf(tool)}")
            }
        }
    }

    private val steps: List<IntArray> by lazy {
        val s = ArrayList<IntArray>()
        fun t(x: Int, y: Int) { s.add(intArrayOf(x, y)) }
        fun cell(c: Int, r: Int) { t(c * 80 + 40, OY + r * 80 + 40); t(c * 80 + 40, OY + r * 80 + 40) }
        t(120, 1020); cell(4, 5)
        t(360, 1020); cell(4, 7)
        t(360, 1165)
        t(120, 1020); cell(4, 6)
        t(360, 1165)
        t(120, 1020); cell(5, 5); cell(5, 6); cell(5, 7)
        t(360, 1165)
        t(360, 1020); cell(3, 5); cell(3, 6)
        t(360, 1165)
        cell(6, 6)
        t(600, 1020); cell(3, 4)
        t(360, 1165)
        s
    }

    private fun scriptTick(now: Long) {
        val sc = tapScript ?: return
        if (scriptT == 0L) { scriptT = now; return }
        while (scriptT + 450 <= now && scriptStep < sc.size) {
            scriptT += 450
            val p = sc[scriptStep++]
            handleTouch(p[0], p[1])
        }
    }

    private fun drillTick(now: Long) {
        if (drillT == 0L) { drillT = now; return }
        while (drillT + 450 <= now && drillStep < steps.size) {
            drillT += 450
            val p = steps[drillStep++]
            handleTouch(p[0], p[1])
        }
    }

    private fun compile(t: Int, src: String): Int {
        val s = GLES20.glCreateShader(t)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.02f, 0.02f, 0.04f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec2 P;attribute vec4 C;varying vec4 vc;void main(){vc=C;gl_Position=vec4(P.x,P.y*0.5625,0.0,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        resetTown()
        Log.i(TAG, "started seed=$seed drill=$drill coins=$coins")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
    }

    private fun hudText(): String {
        val sb = StringBuilder()
        sb.append("coins=").append(coins).append(" day=").append(day).append("/").append(dayCap())
            .append(" homes=").append(netHomes.size).append("/").append(needHomes())
            .append(" tool=").append(nameOf(tool))
            .append("\nsite: ").append(site().name).append(" goal: ").append(goalText())
        if (cursor >= 0) sb.append("\ncursor (").append(cursor % COLS).append(',').append(cursor / COLS)
            .append(") cost=").append(costOf(tool)).append(" avail=").append(availText(cursor % COLS, cursor / COLS))
        if (complete) sb.append("\nTOWN COMPLETE!")
        return sb.toString()
    }

    private fun drawButtons() {
        val sel = floatArrayOf(0.25f, 0.35f, 0.55f)
        val dim = floatArrayOf(0.12f, 0.14f, 0.2f)
        val bx = intArrayOf(20, 260, 500)
        for (i in 0..2) {
            val col = if (tool == i) sel else dim
            quad(px2x(bx[i] + 100f), px2y(1020f), 100f / 360f, 40f / 640f * HH, col[0], col[1], col[2], 1f)
        }
        quad(px2x(360f), px2y(1165f), 120f / 360f, 45f / 640f * HH, 0.2f, 0.3f, 0.2f, 1f)
        quad(px2x(840f), px2y(1020f), 100f / 360f, 40f / 640f * HH, 0.3f, 0.2f, 0.2f, 1f)
    }

    private fun drawWorld() {
        for (i in 0 until grid.size) {
            val c = i % COLS; val r = i / COLS
            cellQuad(c, r, 38f, 0.07f, 0.07f, 0.1f, 1f)
            when (grid[i]) {
                6 -> cellQuad(c, r, 38f, 0.15f, 0.3f, 0.55f, 1f)
                7 -> cellQuad(c, r, 30f, 0.45f, 0.45f, 0.48f, 1f)
                1 -> { cellQuad(c, r, 34f, 0.85f, 0.65f, 0.2f, 1f) }
                2 -> {
                    val on = netRoads.contains(i)
                    cellQuad(c, r, 40f, if (on) 0.45f else 0.3f, if (on) 0.45f else 0.3f, if (on) 0.52f else 0.33f, 1f)
                    cellQuad(c, r, 10f, 0.6f, 0.6f, 0.65f, 1f)
                }
                3 -> {
                    cellQuad(c, r, 30f, 0.72f, 0.45f, 0.28f, 1f)
                    val cx = px2x(c * TS + 40f); val cy = px2y(OY + r * TS + 40f)
                    val h = 40f / 640f * HH
                    tri(cx - 34f / 360f, cy, cx + 34f / 360f, cy, cx, cy + h, 0.5f, 0.25f, 0.15f, 1f)
                }
                4 -> {
                    cellQuad(c, r, 36f, 0.13f, 0.38f, 0.15f, 1f)
                    val cx = px2x(c * TS + 40f); val cy = px2y(OY + r * TS + 40f)
                    disc(cx, cy, 16f / 360f * 2f / 2f, 0.1f, 0.6f, 0.2f, 1f)
                }
            }
        }
    }

    private fun drawCursor() {
        if (cursor < 0 || grid[cursor] != 0) return
        val ok = availText(cursor % COLS, cursor / COLS) == "yes"
        val cr = if (ok) 0.4f else 0.8f
        val cg = if (ok) 0.8f else 0.2f
        val cb = if (ok) 0.4f else 0.2f
        when (tool) {
            0 -> cellQuad(cursor % COLS, cursor / COLS, 40f, cr, cg, cb, 0.45f)
            1 -> {
                cellQuad(cursor % COLS, cursor / COLS, 30f, cr, cg, cb, 0.45f)
                val cx = px2x((cursor % COLS) * TS + 40f)
                val cy = px2y(OY + (cursor / COLS) * TS + 40f)
                val h = 40f / 640f * HH
                tri(cx - 34f / 360f, cy + 10f / 640f * HH, cx, cy + h, cx + 34f / 360f, cy + 10f / 640f * HH, cr, cg, cb, 0.45f)
            }
            else -> {
                cellQuad(cursor % COLS, cursor / COLS, 36f, cr, cg, cb, 0.45f)
                val cx = px2x((cursor % COLS) * TS + 40f)
                val cy = px2y(OY + (cursor / COLS) * TS + 40f)
                disc(cx, cy, 16f / 360f, cr, cg, cb, 0.45f)
            }
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.currentTimeMillis()
        if (drill) drillTick(now)
        scriptTick(now)
        synchronized(ev) { while (ev.isNotEmpty()) handleTouch(ev.removeFirst(), ev.removeLast()) }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        nV = 0
        drawWorld()
        drawCursor()
        drawButtons()
        GLES20.glUseProgram(prog)
        posB.clear(); posB.put(posArr, 0, nV * 2); posB.position(0); posB.limit(nV * 2)
        colB.clear(); colB.put(colArr, 0, nV * 4); colB.position(0); colB.limit(nV * 4)
        val pLoc = GLES20.glGetAttribLocation(prog, "P")
        val cLoc = GLES20.glGetAttribLocation(prog, "C")
        GLES20.glEnableVertexAttribArray(pLoc)
        GLES20.glVertexAttribPointer(pLoc, 2, GLES20.GL_FLOAT, false, 0, posB)
        GLES20.glEnableVertexAttribArray(cLoc)
        GLES20.glVertexAttribPointer(cLoc, 4, GLES20.GL_FLOAT, false, 0, colB)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nV)
        pushHud?.invoke(hudText())
    }
}
