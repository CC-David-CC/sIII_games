package com.ksu.phonegames.pocket_pinball

import com.ksu.phonegames.core.Session
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "Pinball"
        // exact physics tick: matches the offline verifier's 1/60 s step
        const val TICK = 1.0 / 60.0
        val MENU_TEXT = "POCKET PINBALL\n\n" +
            "Hold left or right to flip.\n" +
            "1 first lane - launch lights\n" +
            "  the first bumper for you\n" +
            "2 bank lane - bank off the\n" +
            "  guard rail lights a bumper\n" +
            "3 return alley - feeders bring\n" +
            "  the ball home; every shot\n" +
            "  needs a flipper flick\n\n" +
            "flick as the ball arrives;\n" +
            "gold target pays +500,\n" +
            "best is saved per table\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }

    data class TableDef(
        val name: String,
        val balls: Int,
        val bumpX: DoubleArray, val bumpY: DoubleArray,
        val goalX: Double, val goalY: Double, val goalR: Double,
        val rails: Array<FloatArray>,
        // drill "shots": one hold schedule per ball, [t0, t1, side(0=L,1=R)],
        // times relative to that ball's launch. Verified offline by
        // /tmp/gs/pin26_final.py against the same physics constants.
        val ballHolds: Array<Array<FloatArray>>
    )

    private val guides = arrayOf(
        floatArrayOf(0.3f, 2.0f, 2.6f, 1.2f),
        floatArrayOf(8.6f, 2.0f, 7.4f, 1.2f)
    )
    private val common = arrayOf(
        floatArrayOf(0.3f, 2.0f, 0.3f, 15.7f),   // left wall
        floatArrayOf(0.3f, 15.7f, 9.7f, 15.7f),  // top wall
        floatArrayOf(9.7f, 0.0f, 9.7f, 15.7f),   // right wall
        floatArrayOf(8.6f, 0.8f, 8.6f, 12.5f),   // lane inner rail
        floatArrayOf(9.7f, 14.6f, 8.0f, 15.7f),  // deflector
        floatArrayOf(8.6f, 0.8f, 9.7f, 0.8f)     // lane floor
    )
    val tables = listOf(
        TableDef("first lane", 4,
            doubleArrayOf(4.5, 3.1, 7.7), doubleArrayOf(10.5, 12.9, 7.8),
            7.5, 14.6, 0.4, guides,
            arrayOf(
                arrayOf(floatArrayOf(4.6f, 5.0f, 1f)),
                arrayOf(floatArrayOf(5.4f, 5.8f, 1f)))),
        TableDef("bank lane", 3,
            doubleArrayOf(8.45, 2.4, 7.4), doubleArrayOf(10.2, 12.6, 12.7),
            5.4, 12.8, 0.4,
            arrayOf(floatArrayOf(6.2f, 15.7f, 6.2f, 12.2f), floatArrayOf(0.3f, 5.8f, 2.6f, 3.8f)) + guides,
            arrayOf(
                arrayOf(floatArrayOf(3.0f, 3.35f, 1f)),
                arrayOf(floatArrayOf(4.6f, 4.95f, 0f)),
                arrayOf(floatArrayOf(4.9f, 5.25f, 1f)))),
        // return alley: bumper spots are anchored to the device-logged
        // trajectories - b0 sits on the R-flipper shot's descent from the
        // top wall (lights before b2; b2 is the L shot's), b1 sits on the
        // L-flipper shot's post-goal return through the right feeder lane.
        TableDef("return alley", 3,
            doubleArrayOf(5.4, 8.3, 4.5), doubleArrayOf(13.9, 5.3, 12.4),
            5.8, 10.0, 0.4,
            arrayOf(floatArrayOf(0.3f, 4.6f, 3.0f, 2.6f), floatArrayOf(8.6f, 4.6f, 7.0f, 2.6f)),
            arrayOf(
                arrayOf(floatArrayOf(6.5f, 6.85f, 1f)),
                arrayOf(floatArrayOf(7.5f, 7.85f, 0f)),
                arrayOf(floatArrayOf(6.5f, 6.85f, 1f))))
    )

    var pushHud: ((String) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    var forceLevel = 0
    var launchPower = 1.0f
    private var endKind = 0
    private var menu = true
    private var paused = false
    private var campaignDone = false
    private val maxLevel get() = tables.size
    var ctx: Context? = null
    var drill = false
    var drillMode = "flippers"
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    private var laneWait = 0f
    private var laneFeed = false
    private var leftLane = false
    private var lastLaunchClock = 0f
    private var drillBall = 0

    private val tbl get() = tables[(level - 1).coerceIn(0, tables.size - 1)]
    private var walls: List<FloatArray> = common.toList()
    private var balls = 3
    private var score = 0
    private var best = 0
    private val bumpLit = BooleanArray(3)
    private val bumpCd = DoubleArray(3)
    private var goalHit = false
    private var outViol = 0
    private var won = false
    private var dead = false
    // flippers: pivot, angle, target, omega
    private val piv = arrayOf(doubleArrayOf(3.4, 2.0), doubleArrayOf(6.6, 2.0))
    private val fAng = doubleArrayOf(-0.55, Math.PI + 0.55)
    private val fUp = doubleArrayOf(0.45, Math.PI - 0.55)
    private val fRest = doubleArrayOf(-0.55, Math.PI + 0.55)
    private var heldL = false
    private var heldR = false
    private val ptrs = HashMap<Int, Boolean>()
    private var drillClock = 0f
    private var drillPhase = 0
    private var flipOmega0 = 0.0
    private var flipOmega1 = 0.0
    private var lastFlipLog = 0f
    private var nextSample = 0f
    private var subSteps = 0L
    private var launchSub = 0L
    // ball: Double physics so on-device trajectories match the offline
    // verifier (float64) bit-for-bit; Float32 diverged on long chaotic tours
    private var bx = 9.15
    private var by = 1.0
    private var bvx = 0.0
    private var bvy = 0.0

    private fun bestKey() = "best$level"

    private fun loadBest() {
        best = ctx?.getSharedPreferences("pb", 0)?.getInt(bestKey(), 0) ?: 0
    }

    private fun saveBest() {
        if (score > best) {
            best = score
            ctx?.getSharedPreferences("pb", 0)?.edit()?.putInt(bestKey(), best)?.apply()
            Log.i(TAG, "new table best for '$level' = $best")
        }
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel in 1..maxLevel) forceLevel else 1
        pushEnd?.invoke(null)
        resetTable()
        Log.i(TAG, "startGame level=$level '${tbl.name}' forceLevel=$forceLevel")
    }

    override fun togglePause() {
        if (menu || endKind != 0) return
        clearInput()
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        menu = true
        paused = false
        campaignDone = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun clearInput() {
        synchronized(ptrs) {
            ptrs.clear()
            heldL = false
            heldR = false
        }
    }

    fun pointer(id: Int, left: Boolean, down: Boolean) {
        if (menu) {
            if (down) startGame()
            return
        }
        if (paused) {
            if (down) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
            }
            return
        }
        if (endKind != 0) {
            if (down) {
                if (campaignDone) { showMenu(); return }
                if (endKind == 1) level++
                endKind = 0
                pushEnd?.invoke(null)
                resetTable()
            }
            return
        }
        if (drill) return // drills drive the flippers themselves
        synchronized(ptrs) {
            if (down) ptrs[id] = left else ptrs.remove(id)
            var l = false; var r = false
            for (v in ptrs.values) { if (v) l = true else r = true }
            heldL = l; heldR = r
            Log.i(TAG, "pointer id=$id side=${if (left) "L" else "R"} down=$down heldL=$heldL heldR=$heldR")
        }
    }

    private fun resetTable() {
        walls = common.toList() + tbl.rails.toList()
        balls = tbl.balls
        score = 0
        loadBest()
        bumpLit.fill(false)
        bumpCd.fill(0.0)
        goalHit = false
        outViol = 0
        won = false
        dead = false
        laneFeed = true
        laneWait = 0f
        leftLane = false
        bx = 9.15; by = 1.0; bvx = 0.0; bvy = 0.0
        heldL = false; heldR = false
        ptrs.clear()
        drillBall = 0
        Log.i(TAG, "resetTable level=$level '${tbl.name}' balls=$balls best=$best rails=${walls.size}")
    }

    fun launch(power: Float) {
        laneWait = 0f
        laneFeed = false
        leftLane = false
        bx = 9.15; by = 1.0
        bvx = 0.0; bvy = 8.0 + 12.0 * power.coerceIn(0f, 1f).toDouble()
        lastLaunchClock = drillClock
        launchSub = subSteps
        drillBall++
        Log.i(TAG, "launch power=$power bvy=$bvy ball#$drillBall")
    }

    private fun segHit(ax: Double, ay: Double, bx2: Double, by2: Double, rad: Double): Boolean {
        val dx = bx2 - ax; val dy = by2 - ay
        val len2 = dx * dx + dy * dy
        var t = ((bx - ax) * dx + (by - ay) * dy) / len2
        t = t.coerceIn(0.0, 1.0)
        val px = ax + dx * t; val py = ay + dy * t
        var nx = bx - px; var ny = by - py
        var d = sqrt(nx * nx + ny * ny)
        if (d >= rad) return false
        if (d < 1e-5) { nx = 0.0; ny = 1.0; d = 1.0 } else { nx /= d; ny /= d }
        bx = px + nx * rad; by = py + ny * rad
        val vn = bvx * nx + bvy * ny
        if (vn < 0.0) { bvx -= 1.75 * vn * nx; bvy -= 1.75 * vn * ny }
        return true
    }

    // 6 substeps per 1/60s frame: a 20 u/s ball moves 0.055 u per substep,
    // well under the 0.18 wall radius, so fast balls cannot tunnel rails.
    private fun step(dt: Double) {
        if (paused || menu || endKind != 0) return
        val t = tbl
        for (s in 0..5) {
            subSteps++
            val h = dt / 6.0
            if (drill && drillMode == "shots") {
                val rt = (subSteps - launchSub) / 360.0
                val holds = tbl.ballHolds[(drillBall - 1).coerceAtLeast(0) % tbl.ballHolds.size]
                var l = false; var r = false
                for (hd in holds) {
                    if (rt >= hd[0] && rt < hd[1]) {
                        if (hd[2] == 0f) l = true else r = true
                    }
                }
                heldL = l; heldR = r
            }
            bvy -= 12.0 * h
            bx += bvx * h; by += bvy * h
            for (w in walls) segHit(w[0].toDouble(), w[1].toDouble(), w[2].toDouble(), w[3].toDouble(), 0.18)
            for (i in 0 until 3) {
                if (bumpCd[i] > 0.0) { bumpCd[i] -= h; continue }
                val dx = bx - t.bumpX[i]; val dy = by - t.bumpY[i]
                val d = sqrt(dx * dx + dy * dy)
                if (d < 0.18 + 0.45 && d > 1e-4) {
                    val nx = dx / d; val ny = dy / d
                    bx = t.bumpX[i] + nx * 0.63; by = t.bumpY[i] + ny * 0.63
                    bvx = nx * 8.0; bvy = ny * 8.0
                    bumpCd[i] = 0.25
                    score += 100
                    if (!bumpLit[i]) {
                        bumpLit[i] = true
                        Log.i(TAG, "bumper $i lit score=$score")
                    } else Log.i(TAG, "bumper $i hit score=$score")
                    checkWin()
                }
            }
            flipStep(h)
            for (f in 0 until 2) flipCollide(f)
            // goal target sensor (once per table); checked after flipper
            // collisions to mirror the offline verifier's operation order
            if (!goalHit) {
                val gx = bx - t.goalX; val gy = by - t.goalY
                if (gx * gx + gy * gy < t.goalR * t.goalR) {
                    goalHit = true
                    score += 500
                    Log.i(TAG, "GOAL HIT +500 score=$score table='${t.name}'")
                }
            }
            if (by < 0.6 && !dead) {
                if (balls <= 0) {
                    dead = true
                    endKind = 2
                    saveBest()
                    Log.i(TAG, "GAME OVER score=$score best=$best")
                    pushEnd?.invoke("GAME OVER\nscore=$score best=$best\n\nTAP TO RETRY TABLE $level")
                } else {
                    balls--
                    Log.i(TAG, "drain balls=$balls score=$score")
                    laneFeed = true
                    leftLane = false
                    bx = 9.15; by = 1.0; bvx = 0.0; bvy = 0.0
                }
            }
            // track whether the ball ever left the shooter lane, so a ball
            // that falls back in can be recognized and re-launched instead
            // of rattling on the lane floor forever (old bvy==0 test never fired)
            if (!leftLane && bx < 8.42 && by > 12.68) leftLane = true
            if (leftLane && bx > 8.7 && by < 1.4 &&
                (bvx * bvx + bvy * bvy) < 4.0 && !laneFeed) {
                laneFeed = true
                leftLane = false
                Log.i(TAG, "ball returned to shooter lane - will relaunch")
            }
            if (bx < 0.2 || bx > 9.8 || by > 15.8 || by < -0.5) {
                outViol++
                Log.i(TAG, "OUT OF TABLE x=$bx y=$by violations=$outViol")
            }
        }
    }

    private fun checkWin() {
        if (!won && bumpLit[0] && bumpLit[1] && bumpLit[2]) {
            won = true
            endKind = 1
            campaignDone = level >= maxLevel
            saveBest()
            Log.i(TAG, "WIN table=$level '${tbl.name}' score=$score balls=$balls goal=$goalHit best=$best")
            pushEnd?.invoke(if (campaignDone)
                "TABLE MASTER!\n\nall $maxLevel tables cleared\nscore=$score best=$best\n\nTAP FOR MENU"
                else "TABLE $level COMPLETE!\n'${tbl.name}'\nscore=$score balls left=$balls\n\nTAP FOR TABLE ${level + 1}")
        }
    }

    private fun flipStep(h: Double) {
        val tgtL = if (heldL) fUp[0] else fRest[0]
        val tgtR = if (heldR) fUp[1] else fRest[1]
        val oldL = fAng[0]; val oldR = fAng[1]
        fAng[0] += (tgtL - fAng[0]).coerceIn(-10.0 * h, 10.0 * h)
        fAng[1] += (tgtR - fAng[1]).coerceIn(-10.0 * h, 10.0 * h)
        flipOmega0 = (fAng[0] - oldL) / h
        flipOmega1 = (fAng[1] - oldR) / h
    }

    private fun flipCollide(f: Int) {
        val px = piv[f][0]; val py = piv[f][1]
        val tx = px + 1.5 * cos(fAng[f]); val ty = py + 1.5 * sin(fAng[f])
        val dx = tx - px; val dy = ty - py
        var t = ((bx - px) * dx + (by - py) * dy) / (dx * dx + dy * dy)
        t = t.coerceIn(0.0, 1.0)
        val cx = px + dx * t; val cy = py + dy * t
        var nx = bx - cx; var ny = by - cy
        var d = sqrt(nx * nx + ny * ny)
        val rad = 0.18 + 0.12
        if (d >= rad) return
        if (d < 1e-5) { nx = 0.0; ny = 1.0; d = 1.0 } else { nx /= d; ny /= d }
        bx = cx + nx * rad; by = cy + ny * rad
        val om = if (f == 0) flipOmega0 else flipOmega1
        val rvx = -om * (cy - py); val rvy = om * (cx - px)
        val vn = (bvx - rvx) * nx + (bvy - rvy) * ny
        if (vn < 0.0) { bvx -= 1.6 * vn * nx; bvy -= 1.6 * vn * ny }
        bvx += rvx * 0.8; bvy += rvy * 0.8
        if (abs(vn) > 1.5 && drillClock - lastFlipLog > 0.3f) {
            lastFlipLog = drillClock
            Log.i(TAG, "flipper ${if (f == 0) "L" else "R"} hit v=(${"%.1f".format(bvx)},${"%.1f".format(bvy)}) pos=(${"%.2f".format(bx)},${"%.2f".format(by)}) ang=${"%.2f".format(fAng[f])}")
        }
    }

    private fun drillTick() {
        when (drillMode) {
            "flippers" -> when (drillPhase) {
                0 -> if (drillClock >= 0.5f) {
                    if (menu) startGame()
                    drillPhase = 1; launch(launchPower)
                }
                1 -> if (drillClock >= 2.0f) {
                    drillPhase = 2; heldL = true; heldR = true
                    Log.i(TAG, "drill: both flippers up")
                }
                2 -> if (drillClock >= 3.0f) {
                    drillPhase = 3; heldL = false
                    Log.i(TAG, "drill: release L finger")
                }
                3 -> if (drillClock >= 3.6f) {
                    drillPhase = 4
                    Log.i(TAG, "flipper angles L=%.2f R=%.2f (restL=%.2f restR=%.2f) - only L should have fallen"
                        .format(fAng[0], fAng[1], fRest[0], fRest[1]))
                }
                4 -> if (drillClock >= 4.2f) {
                    drillPhase = 5; heldR = false
                    Log.i(TAG, "drill: release R finger")
                }
                5 -> if (drillClock >= 5.0f) {
                    drillPhase = 6
                    Log.i(TAG, "flippers drill end: outViol=$outViol pos=(${"%.2f".format(bx)},${"%.2f".format(by)})")
                }
            }
            "fast" -> {
                if (drillPhase == 0 && drillClock >= 0.5f) {
                    if (menu) startGame()
                    drillPhase = 1
                    nextSample = 0.0f
                    launch(1.0f)
                    Log.i(TAG, "drill fast: max-power launch into the rails")
                }
                if (drillPhase == 1) {
                    val rt = drillClock - lastLaunchClock
                    if (rt >= nextSample) {
                        nextSample += 1.0f
                        Log.i(TAG, "fast sample t=${"%.1f".format(rt)} pos=(${"%.2f".format(bx)},${"%.2f".format(by)}) v=(${"%.1f".format(bvx)},${"%.1f".format(bvy)}) outViol=$outViol")
                    }
                    if (rt >= 6.0f) {
                        drillPhase = 2
                        Log.i(TAG, "fast drill end: outViol=$outViol pos=(${"%.2f".format(bx)},${"%.2f".format(by)}) score=$score ball stayed on table=$outViol")
                    }
                }
            }
            "shots" -> {
                if (drillPhase == 0 && drillClock >= 0.5f) {
                    if (menu) startGame()
                    drillPhase = 1
                    nextSample = 0.0f
                    launch(launchPower)
                }
                if (drillPhase == 1) {
                    val rt = drillClock - lastLaunchClock
                    if (rt >= nextSample) {
                        nextSample += 0.25f
                        Log.i(TAG, "shot sample t=${"%.2f".format(rt)} pos=(${"%.2f".format(bx)},${"%.2f".format(by)}) v=(${"%.1f".format(bvx)},${"%.1f".format(bvy)})")
                    }
                    if (rt >= 10.0f) {
                        val lit = bumpLit.count { it }
                        Log.i(TAG, "shots drill end: bumpers=$lit/3 goal=$goalHit score=$score balls=$balls outViol=$outViol won=$won")
                        if (!won && balls > 0) {
                            nextSample = 0.0f
                            launch(launchPower)
                        } else drillPhase = 2
                    }
                }
            }
        }
    }

    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(6000 * 2)
    private val colArr = FloatArray(6000 * 4)
    private var nV = 0

    private fun vx(x: Float, y: Float, r: Float, g: Float, b: Float, a: Float) {
        posArr[nV * 2] = x; posArr[nV * 2 + 1] = y
        colArr[nV * 4] = r; colArr[nV * 4 + 1] = g; colArr[nV * 4 + 2] = b; colArr[nV * 4 + 3] = a
        nV++
    }
    private fun tri(ax: Float, ay: Float, bx2: Float, by2: Float, cx: Float, cy: Float, r: Float, g: Float, b: Float, a: Float) {
        vx(ax, ay, r, g, b, a); vx(bx2, by2, r, g, b, a); vx(cx, cy, r, g, b, a)
    }
    private fun quad(ax: Float, ay: Float, bx2: Float, by2: Float, cx: Float, cy: Float, dx: Float, dy: Float, r: Float, g: Float, b: Float, a: Float) {
        tri(ax, ay, bx2, by2, cx, cy, r, g, b, a); tri(ax, ay, cx, cy, dx, dy, r, g, b, a)
    }
    private fun disc(px: Float, py: Float, rad: Float, r: Float, g: Float, b: Float, a: Float) {
        var qx = px + rad; var qy = py
        for (i in 0 until 12) {
            val an = (i + 1) * 0.5235988f
            val nx2 = px + rad * cos(an).toFloat()
            val ny2 = py + rad * sin(an).toFloat()
            tri(px, py, qx, qy, nx2, ny2, r, g, b, a)
            qx = nx2; qy = ny2
        }
    }
    private fun bar(ax: Float, ay: Float, bx2: Float, by2: Float, th: Float, r: Float, g: Float, b: Float) {
        val dx = bx2 - ax; val dy = by2 - ay
        val d = sqrt(dx * dx + dy * dy)
        val nx = -dy / d * th; val ny = dx / d * th
        quad(ax + nx, ay + ny, bx2 + nx, by2 + ny, bx2 - nx, by2 - ny, ax - nx, ay - ny, r, g, b, 1f)
    }

    private fun compile(t: Int, src: String): Int {
        val s = GLES20.glCreateShader(t)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.03f, 0.06f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec2 P;attribute vec4 C;varying vec4 vc;void main(){vc=C;gl_Position=vec4((P.x-5.0)*0.2,(P.y-8.0)*0.125,0.0,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        loadBest()
        Log.i(TAG, "started drill=$drill mode=$drillMode tables=${tables.size}")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { GLES20.glViewport(0, 0, w, h) }

    private fun hudText(): String {
        val lit = bumpLit.count { it }
        val t = tbl
        return "$level/$maxLevel  ${t.name}   Balls $balls\nScore $score   Best $best" +
            "\nBumpers $lit/3   ${if (goalHit) "Gold hit!" else "Aim for gold"}"
    }

    private fun drawTable() {
        for (w in walls) bar(w[0], w[1], w[2], w[3], 0.06f, 0.55f, 0.55f, 0.6f)
        val t = tbl
        // goal target: gold ring (dark center), grey once hit
        val gx = t.goalX.toFloat(); val gy = t.goalY.toFloat()
        if (!goalHit) {
            disc(gx, gy, (t.goalR + 0.06).toFloat(), 0.95f, 0.8f, 0.2f, 1f)
            disc(gx, gy, (t.goalR - 0.12).toFloat(), 0.03f, 0.03f, 0.06f, 1f)
        } else {
            disc(gx, gy, (t.goalR + 0.06).toFloat(), 0.35f, 0.35f, 0.4f, 1f)
            disc(gx, gy, (t.goalR - 0.12).toFloat(), 0.03f, 0.03f, 0.06f, 1f)
        }
        for (i in 0 until 3) {
            val c = if (bumpLit[i]) floatArrayOf(0.95f, 0.75f, 0.2f) else floatArrayOf(0.45f, 0.2f, 0.3f)
            disc(t.bumpX[i].toFloat(), t.bumpY[i].toFloat(), 0.45f, c[0], c[1], c[2], 1f)
        }
        for (f in 0 until 2) {
            val px = piv[f][0].toFloat(); val py = piv[f][1].toFloat()
            bar(px, py, px + (1.5 * cos(fAng[f])).toFloat(), py + (1.5 * sin(fAng[f])).toFloat(), 0.12f, 0.9f, 0.4f, 0.3f)
        }
        disc(bx.toFloat(), by.toFloat(), 0.18f, 0.85f, 0.85f, 0.9f, 1f)
    }

    private var last = 0L
    private var accD = 0.0

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (last == 0L) last = now
        var dt = (now - last) / 1e9f
        last = now
        if (dt > 0.08f) dt = 0.08f
        drillClock += dt
        if (drill) drillTick()
        // deterministic lane feed: after a drain (or a ball that fell back
        // into the shooter lane) wait 1.2s, then launch at full power
        if (!drill && isPlaying && laneFeed && !dead) {
            laneWait += dt
            if (laneWait >= 1.2f) {
                laneWait = 0f
                launch(launchPower)
            }
        }
        accD += dt
        while (accD >= TICK) {
            step(TICK)
            accD -= TICK
        }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        nV = 0
        drawTable()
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
