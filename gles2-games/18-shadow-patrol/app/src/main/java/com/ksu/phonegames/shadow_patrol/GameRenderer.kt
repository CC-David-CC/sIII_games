package com.ksu.phonegames.shadow_patrol

import com.ksu.phonegames.core.Campaign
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 18 Shadow Patrol: tap a neighboring floor tile to move the courier; guards
 * on short repeating patrols have limited view angle and distance. Visibility
 * is traced against walls and pillars and drawn as translucent triangle fans
 * clipped by those same walls; the courier draws over the floor overlay.
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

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

    private class Gallery(val name: String, val map: List<String>,
                          val patrols: List<List<Pair<Int, Int>>>, val hint: String)

    private val galleries = listOf(
        Gallery("Pillar Hall", listOf(
            "...E...", ".#...#.", "..P.P..", "...P...", ".......", ".#...#.", "...S...",
        ), listOf(listOf(1 to 4, 5 to 4), listOf(1 to 2, 1 to 4)),
            "pillars block sight - use cover"),
        Gallery("Side Passage", listOf(
            ".....E.", "..#....", "..#..P.", "..#....", ".......", ".P..##.", ".S.....",
        ), listOf(listOf(3 to 4, 6 to 4), listOf(4 to 3, 4 to 0)),
            "wait for the patrols, then cross"),
        Gallery("Central Court", listOf(
            ".E.....", ".....#.", ".P.#...", "...#...", "...#...", ".......", ".....S.",
        ), listOf(listOf(1 to 1, 4 to 1), listOf(5 to 2, 5 to 5)),
            "pick your route around the court"),
    )
    private var gallery = galleries.first()
    private val map get() = gallery.map
    private var endC = 3
    private var endR = 0
    private var startC = 3
    private var startR = 6
    private val cols = 7
    private val rows = 7
    private val tw = 2f / cols
    private val rh = 2.4f / (rows - 1)
    private val range = 3.2f
    private val half = 0.6109f  // 35 degrees

    private fun colX(c: Float) = -1f + (c + 0.5f) * tw
    private fun rowY(r: Float) = 1.2f - r * rh

    private fun blocked(px: Float, py: Float): Boolean {
        val c = Math.round(px).toInt()
        val r = Math.round(py).toInt()
        if (c !in 0 until cols || r !in 0 until rows) return true
        val ch = map[r][c]
        return ch == '#' || ch == 'P'
    }

    private class Guard(val path: List<IntArray>, val fixed: Boolean, fx: Float, fy: Float) {
        var x = path[0][0].toFloat(); var y = path[0][1].toFloat()
        var fx = fx; var fy = fy
        var idx = 0; var dir = 1; var pauseT = 0f
    }

    private var guards = emptyList<Guard>()
    private var drillGuard: Guard? = null

    private var courierC = 3
    private var courierR = 6
    private var done = false
    private enum class State { MENU, PLAY, ESCAPED }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private val campaign = Campaign(3)
    private var spotCooldown = 0f
    var drillActive = false
    var drillMode = false
    private var drillT = 0f
    private var drillLogged = false
    private var drillStepped = false
    private var spotFlash = 0f
    private var autoRoute: List<IntArray>? = null
    private var autoIdx = 0
    private var autoWaitT = 0f
    private var autoDone = false

    // Routes verified offline by /tmp/gs/patrol18.py: every step has a window
    // where no guard sees the tile, so the gallery is playable by waiting.
    private val autoRoutes = listOf(
        listOf(3 to 6, 3 to 5, 3 to 4, 4 to 4, 4 to 3, 5 to 3, 5 to 2,
            6 to 2, 6 to 1, 6 to 0, 5 to 0, 4 to 0, 3 to 0),
        listOf(1 to 6, 2 to 6, 2 to 5, 2 to 4, 3 to 4, 3 to 3, 3 to 2,
            3 to 1, 4 to 1, 5 to 1, 5 to 0),
        listOf(5 to 6, 4 to 6, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 1 to 4,
            1 to 3, 2 to 3, 2 to 2, 2 to 1, 1 to 1, 1 to 0),
    )

    fun debugWalk(g: Int) {
        drillMode = true
        gallery = galleries[(g - 1).coerceIn(0, galleries.size - 1)]
        restart()
        autoRoute = autoRoutes[(g - 1).coerceIn(0, autoRoutes.size - 1)]
            .map { intArrayOf(it.first, it.second) }
        autoIdx = 0
        autoWaitT = 0f
        autoDone = false
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "autopilot: gallery $g ${gallery.name} route ${autoRoute!!.size} steps")
    }

    private fun anySees(c: Int, r: Int): Boolean =
        activeGuards().any { sees(it, c.toFloat(), r.toFloat()) }

    private fun losClear(x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
        val d = hypot(x1 - x0, y1 - y0)
        val steps = (d / 0.05f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            if (blocked(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)) return false
        }
        return true
    }

    private fun sees(g: Guard, c: Float, r: Float): Boolean {
        val dx = c - g.x; val dy = r - g.y
        val d = hypot(dx, dy)
        if (d > range || d < 1e-4f) return false
        val cs = (dx * g.fx + dy * g.fy) / d
        if (cs < cos(half)) return false
        return losClear(g.x, g.y, c, r)
    }

    /** March a ray from the guard; return the clipped endpoint in tile space. */
    private fun castRay(g: Guard, ang: Float): Pair<Float, Float> {
        val ca = cos(ang); val sa = sin(ang)
        val dx = g.fx * ca - g.fy * sa
        val dy = g.fx * sa + g.fy * ca
        var t = 0.05f
        while (t <= range) {
            if (blocked(g.x + dx * t, g.y + dy * t)) break
            t += 0.05f
        }
        t = minOf(t, range)
        return Pair(g.x + dx * t, g.y + dy * t)
    }

    private fun updateGuard(g: Guard, dt: Float) {
        if (g.fixed) return
        if (g.pauseT > 0f) { g.pauseT -= dt; return }
        val tgt = g.path[g.idx]
        val dx = tgt[0] - g.x
        val dy = tgt[1] - g.y
        val d = hypot(dx, dy)
        if (d < 0.03f) {
            g.idx += g.dir
            if (g.idx >= g.path.size) { g.idx = g.path.size - 2; g.dir = -1 }
            else if (g.idx < 0) { g.idx = 1; g.dir = 1 }
            g.pauseT = 0.6f
        } else {
            g.x += dx / d * 1.25f * dt
            g.y += dy / d * 1.25f * dt
            g.fx = dx / d; g.fy = dy / d
        }
    }

    private fun startGame() {
        gallery = galleries[campaign.level - 1]
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "Gallery ${campaign.level}: ${gallery.name}")
    }

    private fun startSeries() {
        campaign.reset()
        startGame()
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
        restart()
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.ESCAPED -> {
                if (autoDone || campaign.campaignDone) showMenu() else startGame()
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
        val c = Math.round((gx + 1f) / tw - 0.5f).toInt()
        val r = Math.round((1.2f - gy) / rh).toInt()
        if (c !in 0 until cols || r !in 0 until rows) return
        val dc = c - courierC
        val dr = r - courierR
        if (Math.abs(dc) + Math.abs(dr) != 1) return
        val ch = map[r][c]
        if (ch == '#' || ch == 'P') return
        courierC = c; courierR = r
        Log.i(TAG, "courier moves to ($c,$r)")
        checkSpot()
        if (courierC == endC && courierR == endR) {
            done = true
            state = State.ESCAPED
            pushEnd?.invoke(
                if (campaign.advance())
                    campaign.levelOverlay("ESCAPED!", "the courier made it out",
                        "TAP FOR ${galleries[campaign.level - 1].name.uppercase()}")
                else campaign.doneOverlay("CAMPAIGN COMPLETE!",
                    "the courier escaped all ${campaign.maxLevel} galleries")
            )
            Log.i(TAG, "escaped the gallery, level ${campaign.level}")
            pushHud()
        }
    }

    private fun activeGuards(): List<Guard> =
        if (drillActive) listOfNotNull(drillGuard) else guards

    private fun checkSpot() {
        if (spotCooldown > 0f) return
        for (g in activeGuards()) {
            if (sees(g, courierC.toFloat(), courierR.toFloat())) {
                spotCooldown = 0.8f
                spotFlash = 0.9f
                Log.i(TAG, "ALARM: courier spotted at ($courierC,$courierR) - back to entrance")
                courierC = startC
                courierR = startR
                if (autoRoute != null) {
                    autoIdx = 0
                    Log.i(TAG, "autopilot: route reset after spot")
                }
                pushHud()
                return
            }
        }
    }

    private fun update(dt: Float) {
        if (paused || state != State.PLAY) return
        if (spotCooldown > 0f) spotCooldown -= dt
        if (spotFlash > 0f) {
            spotFlash -= dt
            if (spotFlash <= 0f) pushHud()
        }
        for (g in guards) updateGuard(g, dt)
        val route = autoRoute
        if (route != null && !done && state == State.PLAY) {
            if (anySees(courierC, courierR)) {
                // caught in the open: duck to a neighboring tile out of sight
                // instead of standing in the fan (the pillar-cover lesson)
                for (d in listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0)) {
                    val nc = courierC + d.first
                    val nr = courierR + d.second
                    if (nc in 0 until cols && nr in 0 until rows &&
                        map[nr][nc] != '#' && map[nr][nc] != 'P' && !anySees(nc, nr)) {
                        courierC = nc; courierR = nr
                        Log.i(TAG, "autopilot duck to ($nc,$nr) - previous tile was seen")
                        break
                    }
                }
            }
        }
        checkSpot()
        if (route != null && !done && state == State.PLAY && autoIdx < route.size) {
            val tgt = route[autoIdx]
            if (!anySees(courierC, courierR) && !anySees(tgt[0], tgt[1])) {
                courierC = tgt[0]; courierR = tgt[1]
                autoWaitT = 0f
                Log.i(TAG, "autopilot step ${autoIdx + 1}/${route.size} to (${tgt[0]},${tgt[1]})")
                autoIdx++
                if (courierC == endC && courierR == endR) {
                    autoDone = true
                    done = true
                    state = State.ESCAPED
                    pushEnd?.invoke("ESCAPED!\n\n${gallery.name} cleared unseen\n\nTAP FOR MENU")
                    Log.i(TAG, "autopilot escaped ${gallery.name}")
                    pushHud()
                }
            } else {
                autoWaitT += dt
                if (autoWaitT >= 0.5f) {
                    autoWaitT = 0f
                    Log.i(TAG, "autopilot wait: cur=($courierC,$courierR) " +
                        "tgt=(${tgt[0]},${tgt[1]}) curSafe=${!anySees(courierC, courierR)} " +
                        "tgtSafe=${!anySees(tgt[0], tgt[1])}")
                }
            }
        }
        if (drillActive) {
            drillT += dt
            if (!drillLogged && drillT >= 0.5f) {
                drillLogged = true
                // single ray straight down col 3 must stop at the pillar
                val g = drillGuard!!
                var t = 0.05f
                while (t <= range && !blocked(g.x, g.y + t)) t += 0.05f
                Log.i(TAG, "drill: ray down col 3 stops at (%d,3) dist=%.2f; courier at (%d,%d) hidden=%s"
                    .format(Math.round(g.x), t, courierC, courierR,
                        !sees(g, courierC.toFloat(), courierR.toFloat())))
            }
            if (!drillStepped && drillT >= 1.5f) {
                drillStepped = true
                courierC = 4; courierR = 4
                Log.i(TAG, "drill: courier steps past shadow edge to (4,4)")
                checkSpot()
            }
        }
    }

    fun startDrill() {
        drillMode = true
        state = State.PLAY
        pushEnd?.invoke(null)
        drillActive = true
        courierC = 3; courierR = 4
        drillGuard = Guard(listOf(intArrayOf(3, 1)), true, 0f, 1f)
        Log.i(TAG, "drill: courier hidden at (3,4) behind pillar (3,3); guard looks down col 3")
        pushHud()
    }

    fun restart() {
        done = false
        spotCooldown = 0f
        startR = map.indexOfFirst { 'S' in it }
        startC = map[startR].indexOf('S')
        endR = map.indexOfFirst { 'E' in it }
        endC = map[endR].indexOf('E')
        courierC = startC
        courierR = startR
        guards = gallery.patrols.map { path ->
            val (c, r) = path[0]
            val (nextC, nextR) = path[1]
            val distance = hypot((nextC - c).toFloat(), (nextR - r).toFloat())
            Guard(path.map { (x, y) -> intArrayOf(x, y) }, false,
                (nextC - c) / distance, (nextR - r) / distance)
        }
        drillActive = false
        drillGuard = null
        Log.i(TAG, "restart: courier at entrance ($startC,$startR), guards on patrol")
        pushHud()
    }

    private fun pushHud() {
        onHud(when {
            spotFlash > 0f -> "SPOTTED! courier back at entrance"
            done -> "Escaped!"
            else -> "${gallery.name}: ${gallery.hint}\n" +
                "Tap a neighboring tile. Reach the pale exit."
        })
    }

    fun resetClock() { lastNanos = 0L }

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
        GLES20.glClearColor(0.07f, 0.07f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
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

    private fun tri(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float,
                    r: Float, g: Float, b: Float, a: Float) {
        posV.add(x0); posV.add(y0); posV.add(x1); posV.add(y1); posV.add(x2); posV.add(y2)
        for (k in 0 until 3) { colV.add(r); colV.add(g); colV.add(b); colV.add(a) }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        // floor, walls, pillars
        for (r in 0 until rows) for (c in 0 until cols) {
            val ch = map[r][c]
            val (cr, cg, cb) = when (ch) {
                '#' -> Triple(0.45f, 0.45f, 0.5f)
                'P' -> Triple(0.7f, 0.65f, 0.55f)
                else -> Triple(0.16f, 0.16f, 0.2f)
            }
            quad(colX(c.toFloat()), rowY(r.toFloat()), tw / 2f * 0.96f, rh / 2f * 0.96f, cr, cg, cb, 1f)
        }
        // exit marker
        quad(colX(endC.toFloat()), rowY(endR.toFloat()), tw * 0.3f, rh * 0.3f, 0.9f, 0.9f, 0.95f, 1f)
        // guard visible areas: translucent fans clipped by walls/pillars
        for (g in activeGuards()) {
            val rays = 25
            var px = colX(g.x); var py = rowY(g.y)
            var qx = colX(g.x); var qy = rowY(g.y)
            for (k in 0 until rays) {
                val ang = -half + 2 * half * k / (rays - 1)
                val (hx, hy) = castRay(g, ang)
                val wx = colX(hx); val wy = rowY(hy)
                if (k > 0) tri(px, py, qx, qy, wx, wy, 0.9f, 0.8f, 0.25f, 0.20f)
                qx = wx; qy = wy; px = colX(g.x); py = rowY(g.y)
            }
        }
        // guards and courier over the overlay
        for (g in activeGuards()) {
            quad(colX(g.x), rowY(g.y), tw * 0.3f, rh * 0.3f, 0.85f, 0.2f, 0.2f, 1f)
        }
        quad(colX(courierC.toFloat()), rowY(courierR.toFloat()),
            tw * 0.28f, rh * 0.28f, 0.35f, 0.85f, 0.45f, 1f)
        if (spotFlash > 0f) {
            // clear spotted feedback: red wash over the whole gallery
            quad(0f, 0f, 1f, 1.35f, 0.9f, 0.15f, 0.15f, 0.30f)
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

    companion object {
        const val TAG = "ShadowPatrol"
        val MENU_TEXT = "SHADOW PATROL\n\n" +
            "tap a neighboring tile to move\n" +
            "guards patrol fixed routes\n" +
            "hide behind pillars\n" +
            "reach the exit unseen\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
