package com.ksu.phonegames.river_crossing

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
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 15 River Crossing: swipe to hop one tile at a time across traffic lanes and
 * drifting logs to the far bank. Lane cars/logs repeat beyond the visible edge
 * with predictable spacing while travelling continuously; a resting frog is
 * carried by its log until it hops away or the log drifts out of play.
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

    private val cols = 9
    private val rows = 8
    private val cellW = 2f / cols
    private val cellH = 2.6f / (rows - 1)
    private val margin = 1.2f
    private val span = 2f + 2 * margin

    private class Lane(val row: Int, val river: Boolean, val speed: Float,
                       val spacing: Float, val half: Float, val offset: Float)

    private class Crossing(val name: String, val lanes: List<Lane>, val hint: String)
    // Car gaps widened to 3.5 cells and the fastest cars eased so every road row
    // leaves a safe dwell over 0.7s; log lanes keep 4-cell spacing.
    private val crossings = listOf(
        Crossing("Roadside", listOf(
            Lane(1, false, 0.45f, 3.5f * cellW, 0.10f, 0.3f),
            Lane(2, true, -0.4f, 4 * cellW, cellW, 1.1f),
            Lane(3, false, 0.55f, 3.5f * cellW, 0.10f, 2.0f),
            Lane(4, true, 0.45f, 4 * cellW, cellW, 0.6f),
            Lane(5, false, 0.45f, 3.5f * cellW, 0.10f, 1.4f),
            Lane(6, true, -0.4f, 4 * cellW, cellW, 0.0f),
        ), "ride the logs"),
        Crossing("Rest Island", listOf(
            Lane(1, false, -0.50f, 3.5f * cellW, 0.10f, 0.2f),
            Lane(2, true, 0.40f, 4 * cellW, 1.2f * cellW, 0.5f),
            Lane(4, true, -0.52f, 4 * cellW, 1.25f * cellW, 0.1f),
            Lane(5, true, 0.46f, 4 * cellW, 1.25f * cellW, 0.45f),
            Lane(6, false, -0.56f, 3.5f * cellW, 0.10f, 0.3f),
        ), "wait on the island"),
        Crossing("Rapids", listOf(
            Lane(1, false, 0.55f, 3.5f * cellW, 0.11f, 0.2f),
            Lane(2, true, -0.55f, 4 * cellW, 1.2f * cellW, 0.3f),
            Lane(3, true, 0.60f, 4 * cellW, 1.2f * cellW, 0.1f),
            Lane(4, true, -0.58f, 4 * cellW, 1.2f * cellW, 0.55f),
            Lane(6, false, 0.58f, 3.5f * cellW, 0.11f, 0.4f),
        ), "rapids drift fast"),
    )
    private var crossing = crossings.first()
    private val lanes get() = crossing.lanes

    private fun colX(c: Int) = -1f + (c + 0.5f) * cellW
    private fun rowY(r: Int) = -1.4f + r * cellH

    /** Continuous lane-object position; wraps so spacing repeats past the edges. */
    private fun laneX(l: Lane, i: Int, t: Float): Float {
        val period = laneCount(l) * l.spacing
        val v = l.offset + l.speed * t + i * l.spacing + 1f + margin
        return ((v % period + period) % period) - 1f - margin
    }

    private fun laneCount(l: Lane) = ceil(span / l.spacing).toInt()

    private var frogCol = 4
    private var frogRow = 0
    private var frogX = colX(4)
    private var frogY = rowY(0)
    private var riding = false
    private var rideLane: Lane? = null
    private var rideIdx = 0
    private var rideOff = 0f
    private var lives = 3
    private var done = false
    private var won = false
    private enum class State { MENU, PLAY, END }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private val campaign = Campaign(3)
    private var t = 0f
    private var logTimer = 0f
    var drillActive = false
    var drillMode = false
    private var drillPostLogged = false
    private var drillPostT = 0f

    fun debugCrossing(n: Int) {
        drillMode = true
        crossing = crossings[(n - 1).coerceIn(0, crossings.size - 1)]
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "drill: crossing ${n} = ${crossing.name} (${crossing.hint})")
    }

    /** Deterministic window probe: log safe/landable intervals for one row+col. */
    fun debugProbe(row: Int, col: Int) {
        val lane = lanes.firstOrNull { it.row == row }
        if (lane == null) {
            Log.i(TAG, "probe row=$row col=$col now=%.2f windows: open ground".format(t))
            return
        }
        val wins = ArrayList<String>()
        var openAt = -1.0
        val need = if (lane.river) lane.half - 0.02 else lane.half + 0.07
        for (j in 0 until 6 * 60) {
            val tt = j / 60.0
            var near = false
            for (i in 0 until laneCount(lane)) {
                if (Math.abs(laneX(lane, i, (tt + t).toFloat()) - colX(col)) < need) { near = true; break }
            }
            val ok = if (lane.river) near else !near
            if (ok && openAt < 0) openAt = tt
            if (!ok && openAt >= 0) { wins.add("%.2f-%.2f".format(openAt, tt)); openAt = -1.0 }
        }
        if (openAt >= 0) wins.add("%.2f-6.00".format(openAt))
        Log.i(TAG, "probe row=$row col=$col now=%.2f windows: ${wins.joinToString(", ")}".format(t))
    }

    private fun startGame() {
        crossing = crossings[campaign.level - 1]
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "Crossing ${campaign.level}: ${crossing.name}")
    }

    private fun startSeries() {
        campaign.reset()
        startGame()
    }

    private fun endGame(win: Boolean) {
        done = true
        state = State.END
        pushEnd?.invoke(
            if (!win) "GAME OVER\n\nall lives lost\n\nTAP TO RETRY"
            else if (campaign.advance())
                campaign.levelOverlay("CROSSING ${campaign.level - 1} CLEAR!",
                    "far bank reached with $lives lives left",
                    "TAP FOR ${crossings[campaign.level - 1].name.uppercase()}")
            else campaign.doneOverlay("CAMPAIGN COMPLETE!",
                "all ${campaign.maxLevel} crossings done")
        )
        Log.i(TAG, if (win) "win with $lives lives" else "game over")
        pushHud()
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

    fun swipe(dc: Int, dr: Int) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.END -> { if (campaign.campaignDone) showMenu() else startGame(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (done) return
        val currentCol = if (riding) ((frogX - colX(0)) / cellW).roundToInt().coerceIn(0, cols - 1) else frogCol
        Log.i(TAG, "swipe dc=$dc dr=$dr: frogX=%.2f visibleCol=%d storedCol=%d".format(frogX, currentCol, frogCol))
        val nc = currentCol + dc
        val nr = frogRow + dr
        if (nr !in 0 until rows || nc !in 0 until cols) {
            Log.i(TAG, "move blocked at edge (row=$frogRow col=$frogCol)")
            return
        }
        frogCol = nc
        frogRow = nr
        frogY = rowY(nr)
        val lane = lanes.firstOrNull { it.row == nr }
        if (lane != null && lane.river) {
            var landed = false
            for (i in 0 until laneCount(lane)) {
                val lx = laneX(lane, i, t)
                if (Math.abs(colX(nc) - lx) < lane.half - 0.02f) {
                    riding = true; rideLane = lane; rideIdx = i
                    rideOff = colX(nc) - lx
                    frogX = lx + rideOff
                    landed = true
                    Log.i(TAG, "landed on log (lane=$nr log x=%.2f speed=%.2f)".format(lx, lane.speed))
                    break
                }
            }
            if (!landed) {
                riding = false
                die("splash! no log at ($nc,$nr)")
                return
            }
        } else {
            riding = false
            frogX = colX(nc)
        }
        if (nr == rows - 1) {
            if (drillActive) {
                Log.i(TAG, "drill: hopped to bank - frog fixed on land at x=%.2f".format(frogX))
                drillPostLogged = true
                drillPostT = 0f
                pushHud()
                return
            }
            won = true
            endGame(true)
            return
        }
        checkCarHit()
        pushHud()
    }

    private fun checkCarHit() {
        val lane = lanes.firstOrNull { it.row == frogRow && !it.river } ?: return
        for (i in 0 until laneCount(lane)) {
            if (Math.abs(laneX(lane, i, t) - frogX) < lane.half + 0.07f) {
                die("car hit on lane $frogRow")
                return
            }
        }
    }

    private fun die(why: String) {
        lives--
        Log.i(TAG, "life lost ($why) - lives left=$lives")
        if (lives <= 0) {
            endGame(false)
        } else {
            frogCol = 4; frogRow = 0
            riding = false; rideLane = null
            frogX = colX(4); frogY = rowY(0)
        }
        pushHud()
    }

    fun tapUp() {
        when (state) {
            State.MENU -> startSeries()
            State.END -> if (campaign.campaignDone) showMenu() else startGame()
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
            }
        }
    }

    fun restart() {
        lives = 3
        won = false
        done = false
        drillActive = false
        frogCol = 4; frogRow = 0
        riding = false; rideLane = null
        frogX = colX(4); frogY = rowY(0)
        t = 0f
        Log.i(TAG, "restart: frog at (4,0) lives=3 lanes re-spawned")
        pushHud()
    }

    /** On-phone check: place the frog directly on a drifting log. */
    fun startDrillRide(row: Int = 6) {
        drillMode = true
        state = State.PLAY
        pushEnd?.invoke(null)
        frogCol = 4; frogRow = row
        frogY = rowY(row)
        lives = 3; won = false; done = false; t = 0f
        drillActive = true
        drillPostLogged = false
        val lane = lanes.first { it.row == row }
        // pick a log that drifts toward mid-screen so the drill stays alive
        val target = if (lane.speed > 0f) -0.8f else 0.8f
        var best = 0
        var bestD = 99f
        for (i in 0 until laneCount(lane)) {
            val d = Math.abs(laneX(lane, i, 0f) - target)
            if (d < bestD) { bestD = d; best = i }
        }
        riding = true; rideLane = lane; rideIdx = best; rideOff = 0f
        frogX = laneX(lane, best, 0f)
        Log.i(TAG, "drill: frog placed on log (row=$row log x=%.2f speed=%.2f)".format(frogX, lane.speed))
        pushHud()
    }

    private fun pushHud() {
        onHud(if (done) {
            if (won) "YOU WIN - tap to restart" else "GAME OVER - tap to restart"
        } else "${crossing.name}: ${crossing.hint}  |  Lives: $lives")
    }

    private fun physics(dt: Float) {
        if (done || paused || state != State.PLAY) return
        t += dt
        if (riding) {
            val lane = rideLane ?: return
            // carry the frog by the log's continuous displacement
            frogX = laneX(lane, rideIdx, t) + rideOff
            if (Math.abs(frogX) > 1.05f) {
                if (drillActive) {
                    // drill holds the frog at the edge so swipe timing cannot
                    // race the drift; normal play still dies on drift
                    frogX = if (frogX > 0f) 1.0f else -1.0f
                } else {
                    die("drifted off edge on log")
                    return
                }
            }
            logTimer += dt
            if (logTimer >= 0.5f) {
                logTimer = 0f
                Log.i(TAG, "riding log v=%.2f frog x=%.2f".format(lane.speed, frogX))
            }
        } else {
            checkCarHit()
        }
        if (drillActive && frogRow == rows - 1) {
            if (!drillPostLogged) {
                drillPostLogged = true
                drillPostT = 0f
                Log.i(TAG, "drill: hopped to bank - frog fixed on land at x=%.2f".format(frogX))
            } else {
                drillPostT += dt
                if (drillPostT >= 1.0f) {
                    drillPostT = 0f
                    val lane = lanes.first { it.row == 6 }
                    Log.i(TAG, "drill: log moved farther to x=%.2f while frog stays on land x=%.2f"
                        .format(laneX(lane, rideIdx, t), frogX))
                }
            }
        }
    }

    private var lastNanos = 0L
    private val STEP = 1f / 120f
    private var acc = 0f

    fun resetClock() { lastNanos = 0L }

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.08f, 0.12f, 1f)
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
        acc += dt
        while (acc >= STEP) { physics(STEP); acc -= STEP }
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
        for (row in 0 until rows) {
            if (lanes.none { it.row == row }) {
                quad(0f, rowY(row), 1f, cellH / 2f, 0.20f, 0.45f, 0.20f)
            }
        }
        for (l in lanes) {
            val river = l.river
            quad(0f, rowY(l.row), 1f, cellH / 2f * 0.92f,
                if (river) 0.10f else 0.22f, if (river) 0.22f else 0.22f, if (river) 0.40f else 0.26f)
            val cnt = laneCount(l)
            for (i in 0 until cnt) {
                val x = laneX(l, i, t)
                if (x < -1.3f || x > 1.3f) continue
                if (river) {
                    quad(x, rowY(l.row), l.half, cellH / 2f * 0.7f, 0.45f, 0.30f, 0.16f)
                } else {
                    quad(x, rowY(l.row), l.half, cellH / 2f * 0.6f, 0.85f, 0.25f, 0.20f)
                }
            }
        }
        quad(frogX, frogY, cellW * 0.35f, cellH * 0.35f, 0.45f, 0.85f, 0.35f)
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

    companion object {
        const val TAG = "RiverCross"
        val MENU_TEXT = "RIVER CROSSING\n\n" +
            "swipe to hop the frog\n" +
            "dodge traffic, ride logs\n" +
            "crossing 1: ride the logs\n" +
            "crossing 2: wait on the island\n" +
            "crossing 3: rapids drift fast\n" +
            "reach the far bank\n" +
            "3 lives\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
