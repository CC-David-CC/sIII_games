package com.ksu.phonegames.kart_time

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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "KartTime"
        val MENU_TEXT = "KART TIME TRIAL\n\n" +
            "3 circuits: oval,\n" +
            "hairpin, sweep\n" +
            "hold left or right half to steer\n" +
            "both halves brake\n" +
            "Stay on track for 3 laps\n" +
            "best lap per circuit\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
        const val NP = 40
        const val WID = 1.2f
        const val NCP = 4
    }

    var pushHud: ((String) -> Unit)? = null
    var seed = 1
    var drill = false
    var drillMode = "all"
    var forceLevel = 0
    var ctx: Context? = null

    // authored centerlines (Catmull-Rom through control points, arc-length
    // resampled to NP; clearance-checked offline): oval / hairpin / sweep+late apex
    private val trackData = arrayOf(
        "6.00,0.00;5.87,0.81;5.56,1.58;5.13,2.28;4.58,2.89;3.93,3.39;3.20,3.78;2.43,4.07;1.63,4.30;0.82,4.44;0.00,4.50;-0.82,4.44;-1.63,4.30;-2.43,4.07;-3.20,3.78;-3.93,3.39;-4.58,2.89;-5.13,2.28;-5.56,1.58;-5.87,0.81;-6.00,-0.00;-5.87,-0.81;-5.56,-1.58;-5.13,-2.28;-4.58,-2.89;-3.93,-3.39;-3.20,-3.78;-2.43,-4.07;-1.63,-4.30;-0.82,-4.44;0.00,-4.50;0.82,-4.44;1.63,-4.30;2.43,-4.07;3.20,-3.78;3.93,-3.39;4.58,-2.89;5.13,-2.28;5.56,-1.58;5.87,-0.81",
        "-5.00,4.00;-4.19,4.06;-3.37,4.07;-2.56,4.06;-1.75,4.04;-0.93,4.01;-0.12,4.00;0.70,4.01;1.51,4.02;2.33,4.03;3.14,4.03;3.95,4.00;4.77,3.93;5.57,3.82;6.35,3.58;6.99,3.09;7.40,2.39;7.50,1.59;7.24,0.82;6.66,0.26;5.89,0.04;5.08,0.03;4.28,0.22;3.47,0.30;2.66,0.26;1.85,0.17;1.04,0.08;0.23,0.01;-0.58,-0.02;-1.40,-0.05;-2.21,-0.05;-3.03,0.00;-3.83,0.13;-4.61,0.35;-5.36,0.66;-6.07,1.07;-6.59,1.68;-6.67,2.48;-6.36,3.23;-5.78,3.78",
        "-6.00,1.00;-6.03,1.89;-5.94,2.78;-5.69,3.63;-5.23,4.39;-4.60,5.02;-3.88,5.54;-3.10,5.96;-2.26,6.25;-1.38,6.42;-0.50,6.51;0.39,6.51;1.28,6.39;2.13,6.14;2.95,5.80;3.73,5.36;4.43,4.81;5.04,4.17;5.54,3.43;5.86,2.60;6.01,1.72;5.98,0.84;5.77,-0.03;5.43,-0.85;4.93,-1.58;4.20,-2.09;3.36,-2.39;2.50,-2.62;1.63,-2.77;0.74,-2.89;-0.14,-3.02;-1.01,-3.22;-1.88,-3.41;-2.76,-3.51;-3.64,-3.40;-4.46,-3.06;-5.06,-2.41;-5.43,-1.60;-5.69,-0.75;-5.88,0.12",
    )
    private val trackNames = arrayOf("oval", "hairpin", "sweep")

    private val cx = FloatArray(NP)
    private val cz = FloatArray(NP)
    private val tx = FloatArray(NP)
    private val tz = FloatArray(NP)
    private val sl = FloatArray(NP)
    private var kx = 0f
    private var kz = 0f
    private var yaw = 0f
    private var spd = 0f
    private var lapT = 0f
    private val bestArr = FloatArray(3)
    private var level = 1
    private val maxLevel = 3
    private var menu = true
    private var paused = false
    private var sessionDone = false
    private var lapsDone = 0
    private val maxLaps = 3
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = !menu && !sessionDone && !paused
    override val isPaused: Boolean get() = !menu && !sessionDone && paused
    override val inMenu: Boolean get() = menu

    private var cpNext = 0
    private var onGrass = false
    private var t = 0f
    private var acc = 0f
    private var lastN = 0L
    private var backLogged = false
    private var rejLogged = false
    private var armed = false
    private var missMsg = ""
    private var missT = -9f
    private val ptrs = HashMap<Int, Boolean>()

    fun clearInput() { synchronized(ptrs) { ptrs.clear() } }

    private fun best(): Float = bestArr[level - 1]

    private fun buildTrack() {
        val pts = trackData[(level - 1).coerceIn(0, trackData.size - 1)]
        for (i in 0 until NP) {
            val p = pts.split(";")[i].split(",")
            cx[i] = p[0].toFloat(); cz[i] = p[1].toFloat()
        }
        for (i in 0 until NP) {
            val p = (i + NP - 1) % NP
            val n = (i + 1) % NP
            var dx = cx[n] - cx[p]
            var dz = cz[n] - cz[p]
            val d = sqrt(dx * dx + dz * dz)
            tx[i] = dx / d; tz[i] = dz / d
        }
        // true per-segment length (i -> i+1); the tangent loop above spans two segments
        for (i in 0 until NP) {
            val j = (i + 1) % NP
            val dx = cx[j] - cx[i]; val dz = cz[j] - cz[i]
            sl[i] = sqrt(dx * dx + dz * dz)
        }
    }

    private fun startSession() {
        menu = false
        paused = false
        sessionDone = false
        lapsDone = 0
        buildTrack()
        resetKart(0)
        pushEnd?.invoke(null)
        Log.i(TAG, "startSession track ${trackNames[level - 1]} ($level/$maxLevel)")
    }

    private fun startSeries() {
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxLevel) else 1
        startSession()
    }

    override fun togglePause() {
        if (menu || sessionDone) return
        clearInput()
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        menu = true
        paused = false
        sessionDone = false
        resetKart(0)
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun steer(id: Int, left: Boolean, down: Boolean) {
        if (menu) {
            if (down) startSeries()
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
        if (sessionDone) {
            if (down) {
                if (level >= maxLevel) showMenu()
                else { level++; startSession() }
            }
            return
        }
        synchronized(ptrs) {
            if (down) ptrs[id] = left else ptrs.remove(id)
        }
    }

    private fun steerState(): BooleanArray {
        var l = false; var r = false
        synchronized(ptrs) { for (v in ptrs.values) { if (v) l = true else r = true } }
        return booleanArrayOf(l, r)
    }

    private fun segDist(x: Float, z: Float): Float {
        var m = 99f
        for (i in 0 until NP) {
            val j = (i + 1) % NP
            val ax = cx[i]; val az = cz[i]
            val dx = cx[j] - ax; val dz = cz[j] - az
            var tt = ((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz)
            tt = tt.coerceIn(0f, 1f)
            val qx = ax + dx * tt; val qz = az + dz * tt
            val d = sqrt((x - qx) * (x - qx) + (z - qz) * (z - qz))
            if (d < m) m = d
        }
        return m
    }

    private fun resetKart(afterCp: Int) {
        val i = afterCp * (NP / NCP)
        kx = cx[i] - tx[i] * 1.5f
        kz = cz[i] - tz[i] * 1.5f
        armed = false
        yaw = atan2(tx[i], -tz[i])
        spd = 3f
        lapT = 0f
        cpNext = 0
        backLogged = false
        Log.i(TAG, "kart reset at cp $afterCp")
    }

    private fun step(dt: Float) {
        if (paused || menu || sessionDone) return
        t += dt
        if (drill) drillTick(dt)
        if (drill && drillDone) return
        if (sessionDone) return
        lapT += dt
        val st = steerState()
        val brake = st[0] && st[1]
        var steer = 0f
        if (st[0] && !st[1]) steer = -1f
        if (st[1] && !st[0]) steer = 1f
        val distance = segDist(kx, kz)
        if (!drill && distance > WID * 3f) {
            // Recover at the last valid gate without skipping gates or resetting the timer.
            val gate = (cpNext - 1).coerceAtLeast(0) * (NP / NCP)
            kx = cx[gate]
            kz = cz[gate]
            yaw = atan2(tx[gate], -tz[gate])
            spd = 2f
            onGrass = false
            armed = false
            missMsg = "Back on track"
            missT = t
            return
        }
        onGrass = distance > WID
        val maxS = if (onGrass) 3f else 8f
        if (brake) spd *= 0.96f else spd += (maxS - spd) * (if (onGrass) 0.8f else 1.6f) * dt
        if (spd < 0.5f) spd = 0.5f
        yaw += steer * 2.2f * dt
        kx += sin(yaw) * spd * dt
        kz += -cos(yaw) * spd * dt
        // checkpoints at k*NP/NCP; finish = cp 0
        val cpBefore = cpNext
        for (k in 0 until NCP) {
            val ci = k * (NP / NCP)
            val d = sqrt((kx - cx[ci]) * (kx - cx[ci]) + (kz - cz[ci]) * (kz - cz[ci]))
            if (d < 1.8f) {
                val dot = sin(yaw) * tx[ci] + (-cos(yaw)) * tz[ci]
                if (dot <= 0f) {
                    if (ci == 0 && !backLogged) { backLogged = true; Log.i(TAG, "finish crossed backward - no lap") }
                } else if (k == cpNext) {
                    cpNext++
                    armed = false
                    Log.i(TAG, "checkpoint $k ok (next=$cpNext)")
                }
                if (ci == 0 && cpNext == NCP && dot > 0f) {
                    val time = lapT
                    cpNext = 1
                    lapT = 0f
                    backLogged = false
                    armed = false
                    val b = bestArr[level - 1]
                    if (b < 0f || time < b) {
                        bestArr[level - 1] = time
                        ctx?.getSharedPreferences("kt", 0)?.edit()?.putFloat("best$level", time)?.apply()
                        Log.i(TAG, "LAP time=%.2f NEW BEST track=$level".format(time))
                    } else {
                        Log.i(TAG, "LAP time=%.2f best=%.2f track=$level".format(time, b))
                    }
                    if (drill) {
                        drillDone = true
                        Log.i(TAG, "DRILL CLEAN track=$level lap=%.2f best=%.2f maxseg=%.2f (WID=%.1f)".format(time, bestArr[level - 1], aiMaxSeg, WID))
                        return
                    }
                    lapsDone++
                    sessionDone = lapsDone >= maxLaps
                    Log.i(TAG, "lap $lapsDone/$maxLaps time=%.2f".format(time))
                    if (sessionDone) {
                        pushEnd?.invoke(
                            if (level < maxLevel)
                                "SESSION $level COMPLETE!\n\n$maxLaps laps done\ntrack best=%.2fs\n\nTAP FOR ${trackNames[level]} (${level + 1}/$maxLevel)".format(bestArr[level - 1])
                            else "CAMPAIGN COMPLETE!\n\nall $maxLevel circuits cleared\n\nTAP FOR MENU")
                    }
                }
            }
        }
        // rejected lap: crossed finish forward with checkpoints missing
        val d0 = sqrt((kx - cx[0]) * (kx - cx[0]) + (kz - cz[0]) * (kz - cz[0]))
        val dot0 = sin(yaw) * tx[0] + (-cos(yaw)) * tz[0]
        if (d0 > 2.5f) { armed = true; rejLogged = false }
        if (d0 < 1.8f && dot0 > 0f && cpBefore in 1 until NCP && armed && !rejLogged) {
            rejLogged = true
            armed = false
            val missed = (cpNext until NCP).joinToString(",")
            missMsg = "missed cp $missed"
            missT = t
            Log.i(TAG, "lap rejected: $missMsg (next=$cpNext)")
        }
    }

    // ---- drill: backward crossing, shortcut rejection, clean AI lap ----
    private var dPhase = 0
    private var dT = 0f
    private var drillDone = false
    private var aiNi = 0

    private fun placeBackward() {
        kx = cx[0] + tx[0] * 1.8f
        kz = cz[0] + tz[0] * 1.8f
        yaw = atan2(-tx[0], tz[0])
        spd = 3f
        cpNext = 0
        lapT = 0f
        armed = false
        backLogged = false
        Log.i(TAG, "drill: backward approach across finish")
    }

    private fun placeShortcut() {
        kx = cx[0] - tx[0] * 2.2f
        kz = cz[0] - tz[0] * 2.2f
        yaw = atan2(tx[0], -tz[0])
        spd = 4f
        cpNext = 1
        lapT = 0f
        armed = true
        rejLogged = false
        Log.i(TAG, "drill: shortcut approach skipping cps 1-3")
    }

    private var aiLogT = 0f
    private var aiMaxSeg = 0f

    // follow the centerline: arc-length lookahead target + brake for curvature
    private fun aiDrive(dt: Float) {
        var bi = aiNi; var bd = 1e9f; var btt = 0f
        var bqx = kx; var bqz = kz
        for (k in -4..8) {
            val i = (aiNi + k + NP * 8) % NP
            val j = (i + 1) % NP
            val ax = cx[i]; val az = cz[i]
            val dx = cx[j] - ax; val dz = cz[j] - az
            var tt = ((kx - ax) * dx + (kz - az) * dz) / (dx * dx + dz * dz)
            tt = tt.coerceIn(0f, 1f)
            val qx = ax + dx * tt; val qz = az + dz * tt
            val d = (kx - qx) * (kx - qx) + (kz - qz) * (kz - qz)
            if (d < bd) { bd = d; bi = i; btt = tt; bqx = qx; bqz = qz }
        }
        aiNi = bi
        val sd = segDist(kx, kz)
        if (sd > aiMaxSeg) aiMaxSeg = sd
        // curvature from the kart's current segment across the corner ahead
        // (a window starting at the lookahead target misses the hairpin entry)
        // tightest segment curvature in a window starting 2 back: the binding
        // constraint is the local max, not the average (averages dilute exits)
        var kap = 0f
        var wi = (bi + NP - 2) % NP
        for (k in 0 until 8) {
            val a1 = (wi + 1) % NP
            var da = atan2(cx[a1] - cx[wi], -(cz[a1] - cz[wi])) - atan2(cx[wi] - cx[(wi + NP - 1) % NP], -(cz[wi] - cz[(wi + NP - 1) % NP]))
            while (da > 3.14159f) da -= 6.28318f
            while (da < -3.14159f) da += 6.28318f
            kap = max(kap, abs(da) / sl[wi])
            wi = a1
        }
        val vmax = if (kap < 1e-4f) 8f else (2.2f / kap) * 0.7f
        if (t - aiLogT > 0.5f) {
            aiLogT = t
            Log.i(TAG, "ai st spd=%.1f seg=%.2f grass=%s pos=(%.2f,%.2f) ni=%d kap=%.2f vmax=%.1f".format(spd, sd, sd > WID, kx, kz, bi, kap, vmax))
        }
        // target point L units of arc ahead on the centerline
        val j0 = (bi + 1) % NP
        val dl = sl[bi]
        // short lookahead: long pure-pursuit distances chord-cut corners
        val L = 1.6f + spd * 0.3f
        var acc = (1f - btt) * dl
        var ti = bi
        while (acc + sl[ti] < L) { acc += sl[ti]; ti = (ti + 1) % NP }
        val tj = (ti + 1) % NP
        val frac = ((L - acc) / sl[ti]).coerceIn(0f, 1f)
        var gx = cx[ti] + (cx[tj] - cx[ti]) * frac
        var gz = cz[ti] + (cz[tj] - cz[ti]) * frac
        // light pull toward the nearest centerline point to cancel residual cut
        gx += (bqx - gx) * 0.25f
        gz += (bqz - gz) * 0.25f
        val des = atan2(gx - kx, -(gz - kz))
        var dy = des - yaw
        while (dy > 3.14159f) dy -= 6.28318f
        while (dy < -3.14159f) dy += 6.28318f
        synchronized(ptrs) {
            ptrs.clear()
            if (spd > vmax) { ptrs[80] = true; ptrs[81] = false }
            else if (dy > 0.05f) ptrs[81] = false
            else if (dy < -0.05f) ptrs[80] = true
        }
    }

    private fun drillTick(dt: Float) {
        if (drillDone) return
        dT += dt
        when (dPhase) {
            0 -> if (dT > 0.8f) {
                dT = 0f
                if (drillMode == "clean") dPhase = 3 else dPhase = 1
                if (dPhase == 3) {
                    resetKart(0)
                    aiNi = 0
                    aiMaxSeg = 0f
                    Log.i(TAG, "drill: clean lap AI on ${trackNames[level - 1]}")
                }
            }
            1 -> {
                if (dT < dt * 1.5f) placeBackward()
                if (dT > 1.5f) {
                    dT = 0f
                    dPhase = if (drillMode == "bad") 9 else 2
                    if (dPhase == 9) { drillDone = true; Log.i(TAG, "DRILL BAD track=$level backward+shortcut tested") }
                }
            }
            2 -> {
                if (dT < dt * 1.5f) placeShortcut()
                if (dT > 1.2f) {
                    dT = 0f
                    dPhase = 3
                    resetKart(0)
                    aiNi = 0
                    aiMaxSeg = 0f
                    Log.i(TAG, "drill: clean lap AI on ${trackNames[level - 1]}")
                }
            }
            3 -> aiDrive(dt)
        }
    }

    // ---- 3D chase-camera scene over the same track collision data ----
    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(9000 * 3)
    private val colArr = FloatArray(9000 * 4)
    private var nV = 0
    private val lightDir = floatArrayOf(0.35f, 0.85f, -0.4f).also {
        val d = sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2])
        it[0] /= d; it[1] /= d; it[2] /= d
    }
    private var viewW = 720f
    private var viewH = 1280f
    private var pr = persp(1.2f, 720f / 1280f, 0.1f, 80f)

    private fun shade(nr: Float, ng: Float, nb: Float): Float =
        0.35f + 0.65f * max(0f, nr * lightDir[0] + ng * lightDir[1] + nb * lightDir[2])

    private fun v3(x: Float, y: Float, z: Float, nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        val s = shade(nr, ng, nb)
        posArr[nV * 3] = x; posArr[nV * 3 + 1] = y; posArr[nV * 3 + 2] = z
        colArr[nV * 4] = r * s; colArr[nV * 4 + 1] = g * s; colArr[nV * 4 + 2] = b * s; colArr[nV * 4 + 3] = 1f
        nV++
    }
    private fun tri3(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                     cx2: Float, cy: Float, cz: Float, nr: Float, ng: Float, nb: Float,
                     r: Float, g: Float, b: Float) {
        v3(ax, ay, az, nr, ng, nb, r, g, b); v3(bx, by, bz, nr, ng, nb, r, g, b); v3(cx2, cy, cz, nr, ng, nb, r, g, b)
    }
    private fun quad3(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                      cx2: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
                      nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        tri3(ax, ay, az, bx, by, bz, cx2, cy, cz, nr, ng, nb, r, g, b)
        tri3(ax, ay, az, cx2, cy, cz, dx, dy, dz, nr, ng, nb, r, g, b)
    }

    private fun edge(i: Int, side: Float): FloatArray {
        val nx = -tz[i]; val nz = tx[i]
        return floatArrayOf(cx[i] + nx * side, cz[i] + nz * side)
    }

    private fun drawWorld3D() {
        quad3(-30f, -0.02f, -30f, -30f, -0.02f, 30f, 30f, -0.02f, 30f, 30f, -0.02f, -30f,
            0f, 1f, 0f, 0.10f, 0.20f, 0.10f)
        for (i in 0 until NP) {
            val j = (i + 1) % NP
            val l1 = edge(i, WID); val r1 = edge(i, -WID)
            val l2 = edge(j, WID); val r2 = edge(j, -WID)
            quad3(l1[0], 0f, l1[1], r1[0], 0f, r1[1], r2[0], 0f, r2[1], l2[0], 0f, l2[1],
                0f, 1f, 0f, 0.30f, 0.30f, 0.33f)
            val cl1 = edge(i, WID + 0.4f); val cl2 = edge(j, WID + 0.4f)
            val cr1 = edge(i, -WID - 0.4f); val cr2 = edge(j, -WID - 0.4f)
            val red = i % 4 < 2
            val cr = if (red) 0.85f else 0.92f
            val cg = if (red) 0.2f else 0.92f
            quad3(l1[0], 0.015f, l1[1], cl1[0], 0.015f, cl1[1], cl2[0], 0.015f, cl2[1], l2[0], 0.015f, l2[1],
                0f, 1f, 0f, cr, cg, 0.2f)
            quad3(r1[0], 0.015f, r1[1], cr1[0], 0.015f, cr1[1], cr2[0], 0.015f, cr2[1], r2[0], 0.015f, r2[1],
                0f, 1f, 0f, cr, cg, 0.2f)
            // low barriers for trackside depth (chase cam at 2.0 sees over them)
            for (side in floatArrayOf(WID + 0.55f, -WID - 0.55f)) {
                val b1 = edge(i, side); val b2 = edge(j, side)
                val nx = -tz[i]; val nz = tx[i]
                val inward = if (side > 0f) floatArrayOf(-nx, -nz) else floatArrayOf(nx, nz)
                quad3(b1[0], 0f, b1[1], b2[0], 0f, b2[1], b2[0], 0.55f, b2[1], b1[0], 0.55f, b1[1],
                    inward[0], 0f, inward[1], if (red) 0.8f else 0.85f, if (red) 0.2f else 0.85f, if (red) 0.2f else 0.85f)
            }
        }
        // checkpoint gates: posts + banner, next cp yellow
        for (k in 0 until NCP) {
            val ci = k * (NP / NCP)
            val l1 = edge(ci, WID - 0.1f); val r1 = edge(ci, -WID + 0.1f)
            val nx = -tz[ci]; val nz = tx[ci]
            val col = when {
                k == cpNext -> floatArrayOf(0.95f, 0.85f, 0.2f)
                k == 0 -> floatArrayOf(0.92f, 0.92f, 0.92f)
                else -> floatArrayOf(0.55f, 0.58f, 0.62f)
            }
            for (e in arrayOf(l1, r1)) {
                quad3(e[0] - nx * 0.09f, 0f, e[1] - nz * 0.09f, e[0] + nx * 0.09f, 0f, e[1] + nz * 0.09f,
                    e[0] + nx * 0.09f, 1.4f, e[1] + nz * 0.09f, e[0] - nx * 0.09f, 1.4f, e[1] - nz * 0.09f,
                    -nx, 0f, -nz, col[0], col[1], col[2])
            }
            // A gate between the chase camera and the kart hides the road.
            val ahead = (cx[ci] - kx) * sin(yaw) - (cz[ci] - kz) * cos(yaw)
            if (ahead < 0f) continue
            if (k == 0) {
                quad3(l1[0], 1.05f, l1[1], (l1[0] + r1[0]) * 0.5f, 1.05f, (l1[1] + r1[1]) * 0.5f,
                    (l1[0] + r1[0]) * 0.5f, 1.45f, (l1[1] + r1[1]) * 0.5f, l1[0], 1.45f, l1[1],
                    -nx, 0f, -nz, 0.85f, 0.2f, 0.2f)
                quad3((l1[0] + r1[0]) * 0.5f, 1.05f, (l1[1] + r1[1]) * 0.5f, r1[0], 1.05f, r1[1],
                    r1[0], 1.45f, r1[1], (l1[0] + r1[0]) * 0.5f, 1.45f, (l1[1] + r1[1]) * 0.5f,
                    -nx, 0f, -nz, 0.92f, 0.92f, 0.92f)
            } else {
                quad3(l1[0], 1.05f, l1[1], r1[0], 1.05f, r1[1], r1[0], 1.45f, r1[1], l1[0], 1.45f, l1[1],
                    -nx, 0f, -nz, col[0], col[1], col[2])
            }
        }
        drawKart()
    }

    private fun drawKart() {
        val fx = sin(yaw); val fz = -cos(yaw)
        val rx = -fz; val rz = fx
        fun pt(fw: Float, rt: Float): FloatArray =
            floatArrayOf(kx + fx * fw + rx * rt, kz + fz * fw + rz * rt)
        // body box y 0.12..0.42
        val b1 = pt(-0.45f, -0.3f); val b2 = pt(0.45f, -0.3f); val b3 = pt(0.45f, 0.3f); val b4 = pt(-0.45f, 0.3f)
        val br = 0.8f; val bg = 0.15f; val bb = 0.12f
        quad3(b1[0], 0.42f, b1[1], b2[0], 0.42f, b2[1], b3[0], 0.42f, b3[1], b4[0], 0.42f, b4[1], 0f, 1f, 0f, br, bg, bb)
        quad3(b1[0], 0.12f, b1[1], b2[0], 0.12f, b2[1], b2[0], 0.42f, b2[1], b1[0], 0.42f, b1[1], rx, 0f, rz, br, bg, bb)
        quad3(b4[0], 0.12f, b4[1], b3[0], 0.12f, b3[1], b3[0], 0.42f, b3[1], b4[0], 0.42f, b4[1], -rx, 0f, -rz, br, bg, bb)
        quad3(b2[0], 0.12f, b2[1], b3[0], 0.12f, b3[1], b3[0], 0.42f, b3[1], b2[0], 0.42f, b2[1], fx, 0f, fz, br, bg, bb)
        quad3(b4[0], 0.12f, b4[1], b1[0], 0.12f, b1[1], b1[0], 0.42f, b1[1], b4[0], 0.42f, b4[1], -fx, 0f, -fz, br, bg, bb)
        // cabin box on top, gold
        val c1 = pt(0.0f, -0.2f); val c2 = pt(0.3f, -0.2f); val c3 = pt(0.3f, 0.2f); val c4 = pt(0.0f, 0.2f)
        val gr = 0.95f; val gg = 0.8f; val gb = 0.2f
        quad3(c1[0], 0.62f, c1[1], c2[0], 0.62f, c2[1], c3[0], 0.62f, c3[1], c4[0], 0.62f, c4[1], 0f, 1f, 0f, gr, gg, gb)
        quad3(c1[0], 0.42f, c1[1], c2[0], 0.42f, c2[1], c2[0], 0.62f, c2[1], c1[0], 0.62f, c1[1], rx, 0f, rz, gr, gg, gb)
        quad3(c4[0], 0.42f, c4[1], c3[0], 0.42f, c3[1], c3[0], 0.62f, c3[1], c4[0], 0.62f, c4[1], -rx, 0f, -rz, gr, gg, gb)
        quad3(c2[0], 0.42f, c2[1], c3[0], 0.42f, c3[1], c3[0], 0.62f, c3[1], c2[0], 0.62f, c2[1], fx, 0f, fz, gr, gg, gb)
        quad3(c4[0], 0.42f, c4[1], c1[0], 0.42f, c1[1], c1[0], 0.62f, c1[1], c4[0], 0.62f, c4[1], -fx, 0f, -fz, gr, gg, gb)
    }

    private fun persp(fovy: Float, aspect: Float, n: Float, f: Float): FloatArray {
        val th = 1f / kotlin.math.tan(fovy * 0.5f)
        return floatArrayOf(th / aspect, 0f, 0f, 0f,
            0f, th, 0f, 0f,
            0f, 0f, (f + n) / (n - f), -1f,
            0f, 0f, 2 * f * n / (n - f), 0f)
    }

    private fun lookAt(ex: Float, ey: Float, ez: Float, cx2: Float, cy: Float, cz: Float): FloatArray {
        var zx = ex - cx2; var zy = ey - cy; var zz = ez - cz
        var d = sqrt(zx * zx + zy * zy + zz * zz)
        zx /= d; zy /= d; zz /= d
        var xx = zz; var xy = 0f; var xz = -zx
        d = sqrt(xx * xx + xy * xy + xz * xz)
        xx /= d; xy /= d; xz /= d
        val yx = zy * xz - zz * xy
        val yy = zz * xx - zx * xz
        val yz = zx * xy - zy * xx
        return floatArrayOf(xx, yx, zx, 0f, xy, yy, zy, 0f, xz, yz, zz, 0f,
            -(xx * ex + xy * ey + xz * ez), -(yx * ex + yy * ey + yz * ez), -(zx * ex + zy * ey + zz * ez), 1f)
    }

    private fun compile(t: Int, src: String): Int {
        val s = GLES20.glCreateShader(t)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.45f, 0.62f, 0.80f, 1f)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec3 P;attribute vec4 C;uniform mat4 MV;uniform mat4 PR;varying vec4 vc;void main(){vc=C;gl_Position=PR*MV*vec4(P,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (l in 0 until 3) bestArr[l] = ctx?.getSharedPreferences("kt", 0)?.getFloat("best${l + 1}", -1f) ?: -1f
        if (inMenu) buildTrack()
        if (inMenu) resetKart(0)
        Log.i(TAG, "build=v12 seed=$seed drill=$drill mode=$drillMode bests=" +
            bestArr.joinToString(",") { if (it < 0f) "--" else "%.2f".format(it) })
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        viewW = w.toFloat(); viewH = h.toFloat()
        pr = persp(1.2f, viewW / viewH, 0.1f, 80f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastN == 0L) lastN = now
        var dt = (now - lastN) / 1e9f
        lastN = now
        if (dt > 0.08f) dt = 0.08f
        if (menu && drill) startSeries()
        acc += dt
        var n = 0
        while (acc >= 1f / 60f && n < 6) { step(1f / 60f); acc -= 1f / 60f; n++ }
        if (n == 6) acc = 0f
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        nV = 0
        drawWorld3D()
        GLES20.glUseProgram(prog)
        posB.clear(); posB.put(posArr, 0, nV * 3); posB.position(0); posB.limit(nV * 3)
        colB.clear(); colB.put(colArr, 0, nV * 4); colB.position(0); colB.limit(nV * 4)
        val pLoc = GLES20.glGetAttribLocation(prog, "P")
        val cLoc = GLES20.glGetAttribLocation(prog, "C")
        GLES20.glEnableVertexAttribArray(pLoc)
        GLES20.glVertexAttribPointer(pLoc, 3, GLES20.GL_FLOAT, false, 0, posB)
        GLES20.glEnableVertexAttribArray(cLoc)
        GLES20.glVertexAttribPointer(cLoc, 4, GLES20.GL_FLOAT, false, 0, colB)
        val fx = sin(yaw); val fz = -cos(yaw)
        val mv = lookAt(kx - fx * 3.4f, 2.0f, kz - fz * 3.4f, kx + fx * 2.6f, 0.4f, kz + fz * 2.6f)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, mv, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nV)
        val bs = if (best() < 0f) "--" else "%.2f".format(best())
        var hud = "%s   Lap ${(lapsDone + 1).coerceAtMost(maxLaps)}/$maxLaps   Speed %.1f\n%.1fs   Best %s   Gates %d/4   %s".format(
            trackNames[level - 1], spd, lapT, bs, cpNext, if (onGrass) "Grass" else "")
        if (t - missT < 3f) hud += "\n$missMsg"
        pushHud?.invoke(hud)
    }
}
