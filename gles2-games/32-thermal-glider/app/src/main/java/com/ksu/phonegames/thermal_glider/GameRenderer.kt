package com.ksu.phonegames.thermal_glider

import com.ksu.phonegames.core.Session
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
        const val TAG = "ThermalGlider"
        val MENU_TEXT = "THERMAL GLIDER\n\n" +
            "thumb controls bank and pitch\n" +
            "training: bank gates, then\n" +
            "climb a thermal to target\n" +
            "then 3 full flights:\n" +
            "ring routes and runway\n" +
            "approaches all differ\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }

    var pushHud: ((String) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    private var endKind = 0
    private var menu = true
    private var paused = false
    private var campaignDone = false
    private val maxLevel = 5
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    var seed = 1
    var drill = false
    var drillMode = "credit"
    var forceLevel = 0

    data class RingD(val x: Float, val y: Float, val z: Float, val nx: Float, val ny: Float, val nz: Float)

    data class LevelD(
        val name: String, val training: Int,
        val sx: Float, val sy: Float, val sz: Float, val syaw: Float,
        val rings: List<RingD>,
        val thX: FloatArray, val thZ: FloatArray, val thR: Float,
        val runX0: Float, val runX1: Float, val runZ0: Float, val runZ1: Float,
        val targetAlt: Float
    )

    // 5 flights: 2 training hops then 3 full routes with different headings
    private val levels = listOf(
        LevelD("bank training", 1, 0f, 12f, 20f, 0f,
            listOf(RingD(0f, 10f, 10f, 0f, 0f, -1f), RingD(-10f, 9f, 2f, -1f, 0f, 0f)),
            floatArrayOf(5f), floatArrayOf(5f), 8f, 999f, 999f, 999f, 999f, 10f),
        LevelD("lift training", 2, 0f, 8f, 14f, 0f,
            emptyList(),
            floatArrayOf(8f), floatArrayOf(8f), 8f, 999f, 999f, 999f, 999f, 16f),
        LevelD("south run", 0, 0f, 14f, 16f, 0f,
            listOf(
                RingD(0f, 12f, 8f, 0f, 0f, -1f), RingD(0f, 11f, 0f, 0f, 0f, -1f),
                RingD(-6f, 10f, -8f, -0.7f, 0f, -0.7f), RingD(-8f, 9f, -14f, -1f, 0f, 0f),
                RingD(-8f, 8f, -20f, 0f, 0f, -1f)),
            floatArrayOf(6f, -16f), floatArrayOf(-16f, 2f), 8f, -12f, -4f, -28f, -20f, 14f),
        LevelD("west run", 0, 18f, 13f, 10f, -1.5708f,
            listOf(
                RingD(10f, 12f, 10f, -1f, 0f, 0f), RingD(2f, 11f, 10f, -1f, 0f, 0f),
                RingD(-6f, 10f, 4f, -1f, 0f, 0f), RingD(-12f, 9f, -2f, -1f, 0f, 0f)),
            floatArrayOf(8f, -8f), floatArrayOf(10f, 6f), 8f, -20f, -12f, -6f, 2f, 13f),
        LevelD("east run", 0, -18f, 13f, -10f, 1.5708f,
            listOf(
                RingD(-10f, 12f, -10f, 1f, 0f, 0f), RingD(-2f, 11f, -4f, 0.7f, 0f, -0.7f),
                RingD(6f, 10f, -6f, 1f, 0f, 0f), RingD(12f, 9f, -8f, 1f, 0f, 0f)),
            floatArrayOf(-8f, 8f), floatArrayOf(4f, -14f), 8f, 12f, 20f, -12f, -4f, 13f)
    )
    private val ringR = 1.8f

    private fun ld() = levels[(level - 1).coerceIn(0, levels.size - 1)]

    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var yaw = 0f
    private var bank = 0f
    private var pitch = 0f
    private var pgx = 0f
    private var pgy = 0f
    private var pgz = 0f
    private var ringNext = 0
    private var landed = false
    private var crashed = false
    private var inTh = false
    private var t = 0f
    private var acc = 0f
    private var lastN = 0L
    private val fixed = 1f / 60f

    // drill
    private var dPhase = 0
    private var dT = 0f
    private var drillDone = false
    private var edgeCredit = -1
    private var centerCredit = -1

    private val pDown = HashMap<Int, FloatArray>()

    fun clearInput() {
        pDown.clear()
        bank = 0f
        pitch = 0f
    }

    private fun resetFlight() {
        val d = ld()
        gx = d.sx; gy = d.sy; gz = d.sz; yaw = d.syaw
        pgx = gx; pgy = gy; pgz = gz
        ringNext = 0; landed = false; crashed = false; bank = 0f; pitch = 0f
        Log.i(TAG, "flight reset lvl=$level ${d.name} alt=%.1f rings=%d".format(gy, d.rings.size))
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxLevel) else 1
        pushEnd?.invoke(null)
        resetFlight()
        Log.i(TAG, "startGame level=$level drill=$drill mode=$drillMode")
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

    private fun finishLevel(msg: String) {
        endKind = 1
        campaignDone = level >= maxLevel
        Log.i(TAG, msg + " level=$level")
        pushEnd?.invoke(if (campaignDone) "GLIDER CHAMPION!\n\nall $maxLevel flights done\n\nTAP FOR MENU"
        else "$msg\n\nTAP FOR LEVEL ${level + 1}")
    }

    fun thumbDown(id: Int, x: Float, y: Float) {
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
            pushEnd?.invoke(null)
            resetFlight()
            return
        }
        if (pDown.isEmpty()) pDown[id] = floatArrayOf(x, y)
    }

    fun thumbMove(id: Int, x: Float, y: Float) {
        if (paused || menu) return
        val o = pDown[id] ?: return
        bank = ((x - o[0]) / 80f).coerceIn(-1f, 1f)
        pitch = ((o[1] - y) / 80f).coerceIn(-1f, 1f)
    }

    fun thumbUp(id: Int) {
        if (pDown.remove(id) == null) return
        bank = 0f; pitch = 0f
    }

    private fun inThermal(): Boolean {
        val d = ld()
        for (i in 0 until d.thX.size) {
            val dx = gx - d.thX[i]; val dz = gz - d.thZ[i]
            if (dx * dx + dz * dz < d.thR * d.thR) return true
        }
        return false
    }

    private fun step(dt: Float) {
        if (paused || menu) return
        t += dt
        if (drill) drillTick(dt)
        if (landed || crashed || endKind != 0) return
        val d = ld()
        pgx = gx; pgy = gy; pgz = gz
        yaw += bank * 1.4f * dt
        var vy = -1.3f - pitch * 2f
        inTh = inThermal()
        if (inTh) vy = 2.4f
        gy += vy * dt
        gx += sin(yaw) * 8f * dt
        gz += -cos(yaw) * 8f * dt
        // ring credit: oriented-plane crossing inside the opening
        if (ringNext < d.rings.size) {
            val r = d.rings[ringNext]
            val d0 = (pgx - r.x) * r.nx + (pgy - r.y) * r.ny + (pgz - r.z) * r.nz
            val d1 = (gx - r.x) * r.nx + (gy - r.y) * r.ny + (gz - r.z) * r.nz
            if (d0 * d1 < 0f) {
                val tt = d0 / (d0 - d1)
                val ix = pgx + (gx - pgx) * tt - r.x
                val iy = pgy + (gy - pgy) * tt - r.y
                val iz = pgz + (gz - pgz) * tt - r.z
                val od = sqrt(ix * ix + iy * iy + iz * iz)
                if (od < ringR) {
                    ringNext++
                    if (drill) {
                        if (dPhase == 1) edgeCredit = ringNext
                        if (dPhase == 2) centerCredit = ringNext
                    }
                    Log.i(TAG, "ring $ringNext passed by plane crossing off=%.2f next=%d".format(od, ringNext))
                } else if (dPhase == 1) {
                    Log.i(TAG, "ring crossing outside opening off=%.2f - no credit".format(od))
                }
            }
        }
        // training objectives
        if (d.training == 1 && ringNext >= d.rings.size) {
            finishLevel("BANK TRAINING COMPLETE!")
            return
        }
        if (d.training == 2 && gy >= d.targetAlt) {
            finishLevel("LIFT TRAINING COMPLETE! alt=%.1f".format(gy))
            return
        }
        // landing / crash on full flights
        if (gy < 0.8f) {
            val onStrip = gx > d.runX0 && gx < d.runX1 && gz > d.runZ0 && gz < d.runZ1
            if (onStrip && ringNext >= d.rings.size) {
                landed = true
                finishLevel("LANDED on the airstrip rings=${d.rings.size}")
            } else {
                crashed = true
                endKind = 2
                Log.i(TAG, "crashed at (%.1f,%.1f) alt=%.1f rings=%d".format(gx, gz, gy, ringNext))
                pushEnd?.invoke("GAME OVER\ncrashed at (%.1f,%.1f) rings=%d/%d\n\nTAP TO RETRY LEVEL $level".format(gx, gz, ringNext, d.rings.size))
            }
        }
    }

    // ---- autopilot for drills ----
    private fun apFly(tx: Float, ty: Float, tz: Float): Boolean {
        val dx = tx - gx; val dz = tz - gz
        val d = sqrt(dx * dx + dz * dz)
        val des = atan2(dx, -dz)
        var dy = des - yaw
        while (dy > 3.14159f) dy -= 6.28318f
        while (dy < -3.14159f) dy += 6.28318f
        bank = (dy * 2f).coerceIn(-1f, 1f)
        val vyWant = ((ty - gy) * 0.5f).coerceIn(-2f, 1.5f)
        pitch = (-(1.3f + vyWant) / 2f).coerceIn(-1f, 1f)
        return d < 1.5f && abs(gy - ty) < 1.5f
    }

    private var nextS = 0f
    private fun drillTick(dt: Float) {
        if (drillDone) return
        dT += dt
        if (t >= nextS) {
            nextS = t + 1f
            Log.i(TAG, "drill st t=%.1f ph=%d pos=(%.1f,%.1f) alt=%.1f rings=%d th=%s".format(
                t, dPhase, gx, gz, gy, ringNext, inTh))
        }
        when (dPhase) {
            0 -> if (dT > 0.5f) {
                dT = 0f
                when (drillMode) {
                    "lift" -> { dPhase = 1; Log.i(TAG, "drill: bank into the thermal") }
                    "land" -> {
                        dPhase = 1
                        val d = ld()
                        gx = -8f; gy = 4.5f; gz = -4f; yaw = 0f
                        ringNext = d.rings.size
                        bank = 0f; pitch = 0f
                        pgx = gx; pgy = gy; pgz = gz
                        Log.i(TAG, "drill: straight glide onto the airstrip")
                    }
                    else -> { dPhase = 1; setupCredit(); Log.i(TAG, "drill: parallel edge pass past ring 0") }
                }
            }
            1 -> {
                when (drillMode) {
                    "lift" -> {
                        val d = ld()
                        if (apFly(d.thX[0], 8f, d.thZ[0])) {
                            bank = 0f
                            if (dT > 4f && gy >= d.targetAlt) {
                                drillDone = true
                                Log.i(TAG, "DRILL LIFT done alt=%.1f target=%.1f".format(gy, d.targetAlt))
                            }
                        }
                    }
                    "land" -> {
                        bank = 0f; pitch = 0f
                        if (landed) {
                            drillDone = true
                            Log.i(TAG, "DRILL LAND touchdown at (%.1f,%.1f) rings bypassed".format(gx, gz))
                        }
                    }
                    else -> {
                        // fly parallel to the ring plane past the opening edge
                        val r = ld().rings[0]
                        val (ux, uz) = perpOf(r)
                        if (dT > 3.0f) {
                            dT = 0f
                            dPhase = 2
                            setupCenter(r)
                            Log.i(TAG, "drill: edge pass done (credit=%d) - now cross center".format(edgeCredit))
                        } else {
                            bank = 0f
                            pitch = -(1.3f - 0.0f) / 2f
                            yawTo(r.nx, r.nz, 1f) // hold heading along the edge path
                        }
                    }
                }
            }
            2 -> {
                if (drillMode == "full") {
                    if (landed) {
                        drillDone = true
                        Log.i(TAG, "DRILL FULL landed rings=${ld().rings.size} alt=%.1f".format(gy))
                    }
                } else {
                    if (dT > 2.5f) {
                        drillDone = true
                        Log.i(TAG, "DRILL CREDIT edge=%d center=%d (edge must be -1)".format(edgeCredit, centerCredit))
                    }
                }
            }
        }
    }

    private var apNi = 0

    private fun perpOf(r: RingD): Pair<Float, Float> {
        // horizontal unit perpendicular to the ring normal
        val l = sqrt(r.nx * r.nx + r.nz * r.nz)
        return Pair(-r.nz / l, r.nx / l)
    }

    private fun yawTo(nx: Float, nz: Float, s: Float) {
        // heading along s*(normal-perp direction)
        val (ux, uz) = perpOf(RingD(0f, 0f, 0f, nx, 0f, nz))
        yaw = atan2(ux * s, -uz * s)
    }

    private fun setupCredit() {
        val r = ld().rings[0]
        val (ux, uz) = perpOf(r)
        gx = r.x - ux * (ringR + 2f); gz = r.z - uz * (ringR + 2f); gy = r.y
        yawTo(r.nx, r.nz, 1f)
        bank = 0f; pitch = -(1.3f) / 2f
        pgx = gx; pgy = gy; pgz = gz
    }

    private fun setupCenter(r: RingD) {
        gx = r.x - r.nx * 4f; gz = r.z - r.nz * 4f; gy = r.y
        yaw = atan2(r.nx, -r.nz)
        bank = 0f; pitch = -(1.3f) / 2f
        pgx = gx; pgy = gy; pgz = gz
    }

    // ---- 3D depth-tested scene ----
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
    private var pr = persp(1.2f, 720f / 1280f, 0.1f, 120f)

    private fun shade(nr: Float, ng: Float, nb: Float): Float =
        0.4f + 0.6f * max(0f, nr * lightDir[0] + ng * lightDir[1] + nb * lightDir[2])

    private fun v3(x: Float, y: Float, z: Float, nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        val s = shade(nr, ng, nb)
        posArr[nV * 3] = x; posArr[nV * 3 + 1] = y; posArr[nV * 3 + 2] = z
        colArr[nV * 4] = r * s; colArr[nV * 4 + 1] = g * s; colArr[nV * 4 + 2] = b * s; colArr[nV * 4 + 3] = 1f
        nV++
    }
    private fun tri3(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                     cx: Float, cy: Float, cz: Float, nr: Float, ng: Float, nb: Float,
                     r: Float, g: Float, b: Float) {
        v3(ax, ay, az, nr, ng, nb, r, g, b); v3(bx, by, bz, nr, ng, nb, r, g, b); v3(cx, cy, cz, nr, ng, nb, r, g, b)
    }
    private fun quad3(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                      cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
                      nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        tri3(ax, ay, az, bx, by, bz, cx, cy, cz, nr, ng, nb, r, g, b)
        tri3(ax, ay, az, cx, cy, cz, dx, dy, dz, nr, ng, nb, r, g, b)
    }

    private fun disc3(cx: Float, cz: Float, y: Float, rad: Float, r: Float, g: Float, b: Float) {
        val n = 18
        for (i in 0 until n) {
            val a0 = (2 * Math.PI * i / n).toFloat()
            val a1 = (2 * Math.PI * (i + 1) / n).toFloat()
            tri3(cx, y, cz, cx + rad * cos(a0), y, cz + rad * sin(a0),
                cx + rad * cos(a1), y, cz + rad * sin(a1), 0f, 1f, 0f, r, g, b)
        }
    }

    private fun drawWorld3D() {
        val d = ld()
        // water + island
        quad3(-150f, -0.1f, -150f, -150f, -0.1f, 150f, 150f, -0.1f, 150f, 150f, -0.1f, -150f,
            0f, 1f, 0f, 0.08f, 0.20f, 0.35f)
        disc3(0f, 0f, 0f, 34f, 0.16f, 0.38f, 0.18f)
        // runway strip
        if (d.runX0 < 900f) {
            quad3(d.runX0, 0.03f, d.runZ0, d.runX1, 0.03f, d.runZ0, d.runX1, 0.03f, d.runZ1, d.runX0, 0.03f, d.runZ1,
                0f, 1f, 0f, 0.35f, 0.35f, 0.38f)
            val mx = (d.runX0 + d.runX1) * 0.5f; val mz = (d.runZ0 + d.runZ1) * 0.5f
            quad3(mx - 0.3f, 0.05f, d.runZ0 + 1f, mx + 0.3f, 0.05f, d.runZ0 + 1f,
                mx + 0.3f, 0.05f, d.runZ1 - 1f, mx - 0.3f, 0.05f, d.runZ1 - 1f, 0f, 1f, 0f, 0.9f, 0.9f, 0.9f)
        }
        // thermal columns: thin vertical stripes around the perimeter (see-through)
        // + ground disc; crossed full faces would wall off the chase view
        for (i in 0 until d.thX.size) {
            val tx = d.thX[i]; val tz = d.thZ[i]; val rr = d.thR
            disc3(tx, tz, 0.04f, rr, 0.25f, 0.75f, 0.75f)
            for (k in 0 until 6) {
                val a = (2 * Math.PI * k / 6).toFloat()
                val ca = cos(a); val sa = sin(a)
                val px = tx + ca * rr * 0.95f; val pz = tz + sa * rr * 0.95f
                // Keep nearby markers out of the flight path and chase camera.
                val ahead = (px - gx) * sin(yaw) - (pz - gz) * cos(yaw)
                val sideways = (px - gx) * cos(yaw) + (pz - gz) * sin(yaw)
                if (ahead < 1f && abs(sideways) < 1.8f) continue
                val gx2 = -sa * 0.16f
                val gz2 = ca * 0.16f
                quad3(px - gx2, 0f, pz - gz2, px + gx2, 0f, pz + gz2,
                    px + gx2, 20f, pz + gz2, px - gx2, 20f, pz - gz2,
                    -ca, 0f, -sa, 0.25f, 0.75f, 0.75f)
            }
        }
        // altitude target frame above the thermal (lift training)
        if (d.training == 2) {
            val ty = d.targetAlt; val tx = d.thX[0]; val tz = d.thZ[0]; val s = d.thR + 1f
            val w = 0.25f
            quad3(tx - s, ty, tz - s, tx + s, ty, tz - s, tx + s, ty, tz - s + w, tx - s, ty, tz - s + w, 0f, 1f, 0f, 0.95f, 0.95f, 0.3f)
            quad3(tx - s, ty, tz + s - w, tx + s, ty, tz + s - w, tx + s, ty, tz + s, tx - s, ty, tz + s, 0f, 1f, 0f, 0.95f, 0.95f, 0.3f)
            quad3(tx - s, ty, tz - s, tx - s + w, ty, tz - s, tx - s + w, ty, tz + s, tx - s, ty, tz + s, 0f, 1f, 0f, 0.95f, 0.95f, 0.3f)
            quad3(tx + s - w, ty, tz - s, tx + s, ty, tz - s, tx + s, ty, tz + s, tx + s - w, ty, tz + s, 0f, 1f, 0f, 0.95f, 0.95f, 0.3f)
        }
        // rings as oriented hoops (band extended along the ring normal)
        for (k in d.rings.indices) {
            val r = d.rings[k]
            val col = when {
                k < ringNext -> floatArrayOf(0.2f, 0.8f, 0.35f)
                k == ringNext -> floatArrayOf(0.95f, 0.85f, 0.2f)
                else -> floatArrayOf(0.55f, 0.6f, 0.65f)
            }
            val (ux, uz) = perpOf(r)
            // V = cross(N, U) with U=(ux,0,uz)
            val wx = r.ny * uz
            val wy = r.nz * ux - r.nx * uz
            val wz = -r.ny * ux
            val wl = sqrt(wx * wx + wy * wy + wz * wz)
            val w = 0.22f
            val n = 16
            for (i in 0 until n) {
                val a0 = 2 * Math.PI * i / n.toFloat()
                val a1 = 2 * Math.PI * (i + 1) / n.toFloat()
                val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
                val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
                val v0x = wx / wl; val v0y = wy / wl; val v0z = wz / wl
                val ax0 = r.x + ux * c0 + v0x * s0
                val ay0 = r.y + v0y * s0
                val az0 = r.z + uz * c0 + v0z * s0
                val ax1 = r.x + ux * c1 + v0x * s1
                val ay1 = r.y + v0y * s1
                val az1 = r.z + uz * c1 + v0z * s1
                quad3(ax0, ay0, az0, ax1, ay1, az1,
                    ax1 + r.nx * w, ay1 + r.ny * w, az1 + r.nz * w,
                    ax0 + r.nx * w, ay0 + r.ny * w, az0 + r.nz * w,
                    r.nx, r.ny, r.nz, col[0], col[1], col[2])
            }
        }
        drawGlider()
    }

    private fun drawGlider() {
        val cy = cos(yaw); val sy = sin(yaw)
        val vyVis = if (inTh) 2.4f else -1.3f - pitch * 2f
        val vp = atan2(vyVis, 8f)
        var fx = sy * cos(vp); var fy = sin(vp); var fz = -cy * cos(vp)
        var ux = -sy * sin(vp); var uy = cos(vp); var uz = cy * sin(vp)
        val rb = bank * 0.6f
        val cb = cos(rb); val sb = sin(rb)
        var rx = cy; var ry = 0f; var rz = sy
        val r2x = rx * cb + ux * sb; val r2y = ry * cb + uy * sb; val r2z = rz * cb + uz * sb
        val u2x = ux * cb - rx * sb; val u2y = uy * cb - ry * sb; val u2z = uz * cb - rz * sb
        fun pt(fw: Float, up: Float, rt: Float): FloatArray =
            floatArrayOf(gx + fx * fw + u2x * up + r2x * rt, gy + fy * fw + u2y * up + r2y * rt,
                gz + fz * fw + u2z * up + r2z * rt)
        fun box(cx0: Float, cu: Float, cr: Float, hf: Float, hu: Float, hr: Float,
                r: Float, g: Float, b: Float) {
            val c = pt(cx0, cu, cr)
            val f1 = pt(cx0 - hf, cu - hu, cr - hr); val f2 = pt(cx0 + hf, cu - hu, cr - hr)
            val f3 = pt(cx0 + hf, cu - hu, cr + hr); val f4 = pt(cx0 - hf, cu - hu, cr + hr)
            val t1 = pt(cx0 - hf, cu + hu, cr - hr); val t2 = pt(cx0 + hf, cu + hu, cr - hr)
            val t3 = pt(cx0 + hf, cu + hu, cr + hr); val t4 = pt(cx0 - hf, cu + hu, cr + hr)
            quad3(t1[0], t1[1], t1[2], t2[0], t2[1], t2[2], t3[0], t3[1], t3[2], t4[0], t4[1], t4[2], u2x, u2y, u2z, r, g, b)
            quad3(f4[0], f4[1], f4[2], f3[0], f3[1], f3[2], f2[0], f2[1], f2[2], f1[0], f1[1], f1[2], -u2x, -u2y, -u2z, r * 0.7f, g * 0.7f, b * 0.7f)
            quad3(f1[0], f1[1], f1[2], f2[0], f2[1], f2[2], t2[0], t2[1], t2[2], t1[0], t1[1], t1[2], r2x, r2y, r2z, r, g, b)
            quad3(f3[0], f3[1], f3[2], f4[0], f4[1], f4[2], t4[0], t4[1], t4[2], t3[0], t3[1], t3[2], -r2x, -r2y, -r2z, r, g, b)
            quad3(f2[0], f2[1], f2[2], f3[0], f3[1], f3[2], t3[0], t3[1], t3[2], t2[0], t2[1], t2[2], fx, fy, fz, r, g, b)
            quad3(f4[0], f4[1], f4[2], f1[0], f1[1], f1[2], t1[0], t1[1], t1[2], t4[0], t4[1], t4[2], -fx, -fy, -fz, r, g, b)
            c.let { }
        }
        box(0f, 0f, 0f, 0.9f, 0.12f, 0.15f, 0.9f, 0.9f, 0.95f)       // fuselage
        box(0.1f, 0.05f, 0f, 0.15f, 0.04f, 1.1f, 0.85f, 0.2f, 0.15f) // wing
        box(-0.8f, 0.25f, 0f, 0.15f, 0.2f, 0.04f, 0.85f, 0.2f, 0.15f) // tail
    }

    private fun persp(fovy: Float, aspect: Float, n: Float, f: Float): FloatArray {
        val th = 1f / kotlin.math.tan(fovy * 0.5f)
        return floatArrayOf(th / aspect, 0f, 0f, 0f,
            0f, th, 0f, 0f,
            0f, 0f, (f + n) / (n - f), -1f,
            0f, 0f, 2 * f * n / (n - f), 0f)
    }

    private fun lookAt(ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float): FloatArray {
        var zx = ex - cx; var zy = ey - cy; var zz = ez - cz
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
        val sh = GLES20.glCreateShader(t)
        GLES20.glShaderSource(sh, src)
        GLES20.glCompileShader(sh)
        return sh
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.45f, 0.62f, 0.80f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec3 P;attribute vec4 C;uniform mat4 MV;uniform mat4 PR;varying vec4 vc;void main(){vc=C;gl_Position=PR*MV*vec4(P,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        if (inMenu) resetFlight()
        Log.i(TAG, "started seed=$seed drill=$drill mode=$drillMode level=$level")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        viewW = w.toFloat(); viewH = h.toFloat()
        pr = persp(1.2f, viewW / viewH, 0.1f, 120f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastN == 0L) lastN = now
        var dt = (now - lastN) / 1e9f
        lastN = now
        if (dt > 0.08f) dt = 0.08f
        if (menu && drill) startGame()
        acc += dt
        var n = 0
        while (acc >= fixed && n < 6) { step(fixed); acc -= fixed; n++ }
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
        val cy = cos(yaw); val sy = sin(yaw)
        val mv = lookAt(gx - sy * 7f, gy + 2.6f, gz + cy * 7f, gx + sy * 5f, gy, gz - cy * 5f)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, mv, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nV)
        val d = ld()
        var hud = "%s   Altitude %.1f\nRings %d/%d   %s".format(d.name, gy, ringNext, d.rings.size,
            if (landed) "LANDED" else if (crashed) "crash" else if (inTh) "THERMAL" else "glide")
        if (d.training == 2) hud += "   Target %.0f".format(d.targetAlt)
        pushHud?.invoke(hud)
    }
}
