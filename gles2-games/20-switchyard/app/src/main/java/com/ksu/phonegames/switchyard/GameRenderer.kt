package com.ksu.phonegames.switchyard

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
import kotlin.math.hypot

/**
 * 20 Switchyard: tap switches on the railway diagram to guide three trains to
 * depots with matching symbols. The railway is a graph of connected segments;
 * trains travel along those same segments so the displayed switch position
 * predicts the route. A junction locks while a train crosses it, and occupied
 * stretches of rail make a second entry a collision that ends the shift.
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

    private val S = floatArrayOf(-0.85f, -1.5f)
    private val J1 = floatArrayOf(-0.85f, -0.7f)
    private val J2 = floatArrayOf(-0.85f, 0.3f)
    private val J3 = floatArrayOf(-0.85f, 1.2f)
    private val D1 = floatArrayOf(0.6f, -0.7f)
    private val D2 = floatArrayOf(0.6f, 0.3f)
    private val D3 = floatArrayOf(0.6f, 1.2f)

    // segments: e0 S->J1, e1 J1->D1, e2 J1->J2, e3 J2->D2, e4 J2->J3, e5 J3->D3
    private val segs = listOf(
        arrayOf(S, J1), arrayOf(J1, D1), arrayOf(J1, J2),
        arrayOf(J2, D2), arrayOf(J2, J3), arrayOf(J3, D3),
    )
    private fun segLen(i: Int): Float =
        hypot(segs[i][1][0] - segs[i][0][0], segs[i][1][1] - segs[i][0][1])

    private class Train(val id: Int, val sym: Int, val speed: Float, val spawnT: Float) {
        var spawned = false
        var alive = true
        var delivered = false
        var edge = -1
        var dist = 0f
    }

    private class TrainSpec(val sym: Int, val speed: Float, val spawnT: Float)
    private class Shift(val name: String, val specs: List<TrainSpec>,
                        val sched: List<Triple<Float, Int, Int>>)

    // Three distinct shifts (sched entries: time, switch, value for the
    // reference autopilot). Every scheduled tap sits >= 1.0s before its
    // junction locks, and arrival order matches spawn order in all shifts so
    // the HUD queue is an honest arrival preview. Verified offline with
    // /tmp/gs/yard20.py: all shifts complete, all deliveries MATCH.
    private val SHIFTS = listOf(
        Shift("generous windows",
            listOf(TrainSpec(0, 0.22f, 0f), TrainSpec(1, 0.22f, 8f), TrainSpec(2, 0.22f, 16f)),
            listOf(Triple(1.0f, 1, 1), Triple(9.0f, 1, 0), Triple(13.0f, 2, 1), Triple(21.0f, 2, 0))),
        Shift("new order, closer trains",
            listOf(TrainSpec(1, 0.30f, 0f), TrainSpec(0, 0.34f, 6f), TrainSpec(2, 0.34f, 11f)),
            listOf(Triple(3.5f, 2, 1), Triple(6.0f, 1, 1), Triple(10.5f, 1, 0), Triple(12.0f, 2, 0))),
        Shift("overlapping finale",
            listOf(TrainSpec(1, 0.30f, 0f), TrainSpec(0, 0.30f, 5f), TrainSpec(2, 0.30f, 10f), TrainSpec(1, 0.30f, 15f)),
            listOf(Triple(3.5f, 2, 1), Triple(5.5f, 1, 1), Triple(10.5f, 1, 0), Triple(13.5f, 2, 0), Triple(18.5f, 2, 1))),
    )
    private var trains: MutableList<Train> = mutableListOf()
    private val syms = arrayOf("circle", "square", "triangle")
    private var sw1 = 0   // 0 = up (e2), 1 = right (e1)
    private var sw2 = 0   // 0 = up (e4), 1 = right (e3)
    private var t = 0f
    private var done = false
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private val campaign = Campaign(3)
    private var delivered = 0
    var autoMode = false
    var forceLevel = 0
    private var autoIdx = 0

    private fun currentShift(): Shift {
        val lvl = if (forceLevel in 1..SHIFTS.size) forceLevel else campaign.level
        return SHIFTS[(lvl - 1).coerceIn(0, SHIFTS.size - 1)]
    }

    private fun occupied(edge: Int, except: Train): Boolean =
        trains.any { it.spawned && it.alive && it !== except && it.edge == edge }

    private fun junctionLocked(node: FloatArray): Boolean =
        trains.any { tr ->
            tr.spawned && tr.alive && tr.edge >= 0 && nearNode(tr, node)
        }

    private fun nearNode(tr: Train, node: FloatArray): Boolean {
        val (x, y) = posOn(tr.edge, tr.dist)
        return hypot(x - node[0], y - node[1]) < 0.35f
    }

    private fun posOn(edge: Int, dist: Float): Pair<Float, Float> {
        val (a, b) = segs[edge]
        val len = segLen(edge)
        val f = (dist / len).coerceIn(0f, 1f)
        return Pair(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
    }

    fun screenTap(): Boolean {
        when (state) {
            State.MENU -> { startSeries(); return true }
            State.END -> { if (campaign.campaignDone) showMenu() else startGame(); return true }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return true
            }
        }
        return false
    }

    private fun startGame() {
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame shift ${campaign.level}/${campaign.maxLevel}" +
            if (forceLevel > 0) " (forced $forceLevel)" else "")
    }

    private fun startSeries() {
        campaign.reset()
        startGame()
    }

    private fun endShift(win: Boolean, detail: String) {
        done = true
        state = State.END
        pushEnd?.invoke(
            if (!win) detail
            else if (forceLevel > 0)
                campaign.levelOverlay("SHIFT $forceLevel CLEAR", detail, "TAP TO RUN AGAIN")
            else if (campaign.advance())
                campaign.levelOverlay("SHIFT COMPLETE!", detail,
                    "TAP FOR SHIFT $campaign.level/${campaign.maxLevel}")
            else campaign.doneOverlay("CAMPAIGN COMPLETE!",
                "all ${campaign.maxLevel} shifts cleared")
        )
        Log.i(TAG, "shift over (win=$win): $detail")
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

    fun tapSwitch(which: Int) {
        if (done) { restart(); return }
        val node = if (which == 1) J1 else J2
        if (junctionLocked(node)) {
            Log.i(TAG, "switch S$which locked: train crossing; indicated route stays fixed")
            return
        }
        if (which == 1) sw1 = 1 - sw1 else sw2 = 1 - sw2
        val state = if (which == 1) sw1 else sw2
        Log.i(TAG, "switch S$which set to ${if (state == 0) "up" else "right"}")
        pushHud()
    }

    /** Reference-schedule autopilot: applies the current shift's planned taps.
     *  A tap deferred by a locked junction retries on the next frame. */
    private fun autoStep() {
        if (!autoMode || done || state != State.PLAY) return
        val sched = currentShift().sched
        while (autoIdx < sched.size && t >= sched[autoIdx].first) {
            val (schedT, which, value) = sched[autoIdx]
            val node = if (which == 1) J1 else J2
            if (junctionLocked(node)) {
                Log.i(TAG, "auto: S$which deferred at t=${"%.2f".format(t)} (sched $schedT) - junction locked")
                return
            }
            if (which == 1) sw1 = value else sw2 = value
            autoIdx++
            Log.i(TAG, "auto: S$which -> ${if (value == 0) "up" else "right"} at t=${"%.2f".format(t)} (sched $schedT)")
            pushHud()
        }
    }

    private fun update(dt: Float) {
        if (done || paused || state != State.PLAY) return
        t += dt
        autoStep()
        for (tr in trains) {
            if (!tr.spawned) {
                if (t >= tr.spawnT) {
                    tr.spawned = true
                    tr.edge = 0
                    tr.dist = 0f
                    Log.i(TAG, "train T${tr.id} (${syms[tr.sym]}) entered segment e0 from S")
                }
                continue
            }
            if (!tr.alive || tr.delivered) continue
            tr.dist += tr.speed * dt
            val len = segLen(tr.edge)
            while (tr.dist >= len) {
                // reached the far node of the current segment
                val (nx, ny) = segs[tr.edge][1]
                tr.dist -= len
                val next = nextEdge(tr.edge)
                if (next < 0) {
                    // depot arrival
                    tr.alive = false
                    val depotSym = when (tr.edge) { 1 -> 0; 3 -> 1; else -> 2 }
                    if (depotSym == tr.sym) {
                        tr.delivered = true
                        delivered++
                        Log.i(TAG, "T${tr.id} (${syms[tr.sym]}) delivered to matching depot")
                        if (delivered == trains.size) {
                            endShift(true, "$delivered/${trains.size} trains delivered")
                        }
                    } else {
                        endShift(false, "WRONG DELIVERY\n\nT${tr.id} reached the wrong depot\n\nTAP TO RETRY")
                    }
                    pushHud()
                    return
                }
                if (occupied(next, tr)) {
                    endShift(false, "COLLISION\n\ntrains met on the same track\n\nTAP TO RETRY")
                    return
                }
                val nodeName = when (next) { 1 -> "J1"; 2 -> "J1"; 3 -> "J2"; 4 -> "J2"; 5 -> "J3"; else -> "?" }
                Log.i(TAG, "T${tr.id} at $nodeName: switch route -> e$next")
                tr.edge = next
            }
        }
    }

    /** Next segment at the far node of `edge`; -1 means a depot was reached. */
    private fun nextEdge(edge: Int): Int = when (edge) {
        0 -> if (sw1 == 0) 2 else 1
        2 -> if (sw2 == 0) 4 else 3
        4 -> 5
        else -> -1
    }

    private fun restart() {
        val shift = currentShift()
        trains = shift.specs.mapIndexed { i, sp -> Train(i + 1, sp.sym, sp.speed, sp.spawnT) }.toMutableList()
        sw1 = 0; sw2 = 0; t = 0f; done = false; delivered = 0; autoIdx = 0
        Log.i(TAG, "restart: shift '${shift.name}' - " +
            trains.joinToString(", ") { "T${it.id}(${syms[it.sym]},v${it.speed}@${it.spawnT}s)" })
        pushHud()
    }

    private fun pushHud() {
        if (done) { onHud("Shift over - tap to continue"); return }
        val queue = trains.filter { !it.delivered }.sortedBy { it.spawnT }
            .joinToString(", ") { syms[it.sym] }
        onHud("S1 ${if (sw1 == 0) "up" else "right"}  S2 ${if (sw2 == 0) "up" else "right"}" +
            "  delivered $delivered/${trains.size}" +
            if (queue.isEmpty()) "" else "\nqueue (arrival order): $queue")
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
        GLES20.glClearColor(0.10f, 0.11f, 0.13f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        Log.i(TAG, "depots D1 circle D2 square D3 triangle; HUD shows arrival-order queue")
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

    private fun seg(cx0: Float, cy0: Float, cx1: Float, cy1: Float, hw: Float,
                    r: Float, g: Float, b: Float) {
        // thick line as a quad
        val dx = cx1 - cx0
        val dy = cy1 - cy0
        val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        val px = -dy / len * hw
        val py = dx / len * hw
        posV.add(cx0 - px); posV.add(cy0 - py)
        posV.add(cx1 - px); posV.add(cy1 - py)
        posV.add(cx1 + px); posV.add(cy1 + py)
        posV.add(cx0 - px); posV.add(cy0 - py)
        posV.add(cx1 + px); posV.add(cy1 + py)
        posV.add(cx0 + px); posV.add(cy0 + py)
        for (k in 0 until 6) { colV.add(r); colV.add(g); colV.add(b) }
    }

    private fun tri(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float,
                    r: Float, g: Float, b: Float) {
        posV.add(x0); posV.add(y0); posV.add(x1); posV.add(y1); posV.add(x2); posV.add(y2)
        for (k in 0 until 3) { colV.add(r); colV.add(g); colV.add(b) }
    }

    private fun symbol(x: Float, y: Float, s: Float, sym: Int) {
        val (r, g, b) = when (sym) { 0 -> Triple(0.9f, 0.3f, 0.3f); 1 -> Triple(0.3f, 0.85f, 0.4f); else -> Triple(0.35f, 0.5f, 0.95f) }
        when (sym) {
            0 -> {
                // disc approximated by a hexagon fan center
                for (i in 0 until 6) {
                    val a0 = Math.PI.toFloat() * 2f * i / 6f
                    val a1 = Math.PI.toFloat() * 2f * (i + 1) / 6f
                    tri(x, y, x + s * kotlin.math.cos(a0), y + s * kotlin.math.sin(a0),
                        x + s * kotlin.math.cos(a1), y + s * kotlin.math.sin(a1), r, g, b)
                }
            }
            1 -> quad(x, y, s * 0.8f, s * 0.8f, r, g, b)
            else -> tri(x, y + s, x - s, y - s * 0.7f, x + s, y - s * 0.7f, r, g, b)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        // rails along the same segments trains travel
        for (i in segs.indices) {
            val (a, b) = segs[i]
            seg(a[0], a[1], b[0], b[1], 0.045f, 0.45f, 0.45f, 0.5f)
            seg(a[0], a[1], b[0], b[1], 0.015f, 0.75f, 0.75f, 0.8f)
        }
        // depots with matching symbols
        symbol(D1[0], D1[1], 0.14f, 0)
        symbol(D2[0], D2[1], 0.14f, 1)
        symbol(D3[0], D3[1], 0.14f, 2)
        // switch levers: displayed state predicts the route
        quad(J1[0] - 0.12f, J1[1], 0.05f, 0.05f, 0.9f, 0.8f, 0.2f)
        if (sw1 == 0) seg(J1[0] - 0.12f, J1[1], J1[0] - 0.12f, J1[1] + 0.14f, 0.02f, 0.3f, 0.9f, 0.5f)
        else seg(J1[0] - 0.12f, J1[1], J1[0] + 0.14f, J1[1], 0.02f, 0.3f, 0.9f, 0.5f)
        quad(J2[0] - 0.12f, J2[1], 0.05f, 0.05f, 0.9f, 0.8f, 0.2f)
        if (sw2 == 0) seg(J2[0] - 0.12f, J2[1], J2[0] - 0.12f, J2[1] + 0.14f, 0.02f, 0.3f, 0.9f, 0.5f)
        else seg(J2[0] - 0.12f, J2[1], J2[0] + 0.14f, J2[1], 0.02f, 0.3f, 0.9f, 0.5f)
        // trains
        for (tr in trains) {
            if (!tr.spawned || !tr.alive || tr.edge < 0) continue
            val (x, y) = posOn(tr.edge, tr.dist)
            val (r, g, b) = when (tr.sym) { 0 -> Triple(0.9f, 0.3f, 0.3f); 1 -> Triple(0.3f, 0.85f, 0.4f); else -> Triple(0.35f, 0.5f, 0.95f) }
            quad(x, y, 0.07f, 0.05f, r, g, b)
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

    fun resetClock() { lastNanos = 0L }

    companion object {
        const val TAG = "Switchyard"
        val MENU_TEXT = "SWITCHYARD\n\n" +
            "tap the junctions to flip switches\n" +
            "guide every train to its matching depot\n" +
            "the HUD queue lists depots in arrival\n" +
            "order - plan your flips ahead\n" +
            "wrong delivery or collision\n" +
            "ends the shift\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
