package com.ksu.phonegames.mini_golf_3d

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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "MiniGolf3D"
        val MENU_TEXT = "MINI GOLF\n\n" +
            "pull back from the ball\n" +
            "and release to putt\n" +
            "2 courses, 3 holes each\n" +
            "scorecard shows par and\n" +
            "strokes per hole\n" +
            "bank slopes carry the ball -\n" +
            "course 2 bends new shots\n\n" +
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
    private val maxCourse = 2
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    var seed = 1
    var drill = false
    var drillMode = "putt"
    var forceLevel = 0

    data class HoleDef(
        val teeX: Float, val teeZ: Float, val cupX: Float, val cupZ: Float, val par: Int,
        val extra: Array<FloatArray>,
        // bank push: mode 0 none, 1 z<1.5, 2 x>3.5; ax/az added to velocity
        val bankMode: Int, val bankAx: Float, val bankAz: Float,
        val straight: Array<FloatArray>, val better: Array<FloatArray>
    )

    private val courseHoles = listOf(
        listOf(
            HoleDef(-3.5f, -3.5f, 3f, 3f, 2, emptyArray(), 0, 0f, 0f,
                arrayOf(floatArrayOf(45f, 6.4f), floatArrayOf(40f, 4.2f)),
                arrayOf(floatArrayOf(45f, 10.1f))),
            HoleDef(3.5f, -3.5f, -3f, 3f, 3,
                arrayOf(floatArrayOf(2.5f, -1.5f, 0.2f, 2.2f)), 1, 0f, 1.5f,
                arrayOf(floatArrayOf(90f, 14f), floatArrayOf(166.4f, 4.2f), floatArrayOf(165.6f, 3.4f)),
                arrayOf(floatArrayOf(90f, 14f), floatArrayOf(168.3f, 7.2f))),
            HoleDef(-3.5f, 3.5f, 0f, -3f, 2,
                arrayOf(floatArrayOf(0f, 1.5f, 1.6f, 0.2f)), 0, 0f, 0f,
                arrayOf(floatArrayOf(-65.8f, 2.6f), floatArrayOf(-60f, 5.6f)),
                arrayOf(floatArrayOf(220f, 11.6f)))
        ),
        listOf(
            HoleDef(-3.5f, -3.5f, 3f, 3f, 3,
                arrayOf(floatArrayOf(1.5f, -1.5f, 0.2f, 2.2f)), 2, 0f, 1.2f,
                arrayOf(floatArrayOf(66f, 5.6f), floatArrayOf(24.4f, 5.4f)),
                arrayOf(floatArrayOf(44.5f, 10.2f))),
            HoleDef(3.5f, -3.5f, -3f, 3f, 3,
                arrayOf(floatArrayOf(-2.5f, -1.5f, 0.2f, 2.2f)), 1, 0f, -1.2f,
                arrayOf(floatArrayOf(90f, 7.8f), floatArrayOf(160.1f, 3.8f), floatArrayOf(165.7f, 4f)),
                arrayOf(floatArrayOf(111.6f, 9f), floatArrayOf(167.2f, 4.2f))),
            HoleDef(-3.5f, 3.5f, 0f, -3f, 3,
                arrayOf(floatArrayOf(-2.2f, 0f, 1.0f, 0.2f), floatArrayOf(2.2f, 0f, 1.0f, 0.2f)), 0, 0f, 0f,
                arrayOf(floatArrayOf(-31f, 3.4f), floatArrayOf(-44.9f, 2f), floatArrayOf(-97.4f, 4.4f)),
                arrayOf(floatArrayOf(-35.5f, 5f), floatArrayOf(-95.3f, 4.6f)))
        )
    )

    private var course = 0
    private var hole = 0
    private val scoreHoles = IntArray(3)
    private var bx = 0f
    private var bz = 0f
    private var vx = 0f
    private var vz = 0f
    private var strokes = 0
    private var total = 0
    private var settled = true
    private var inCup = false
    private var aiming = false
    private var aimX = 0f
    private var aimZ = 0f
    private var t = 0f
    private var lastN = 0L
    private var bankLogged = false
    private var cupLogged = false
    // route drill state
    private var rHole = 0
    private var rRoute = 0
    private var rPutt = 0
    private var rDone = false

    private fun holes() = courseHoles[course]
    private fun hd() = holes()[hole]
    private fun walls(): Array<FloatArray> =
        arrayOf(
            floatArrayOf(0f, -5.2f, 5f, 0.2f), floatArrayOf(0f, 5.2f, 5f, 0.2f),
            floatArrayOf(-5.2f, 0f, 0.2f, 5f), floatArrayOf(5.2f, 0f, 0.2f, 5f)
        ) + hd().extra

    private fun bankPush(): FloatArray {
        val h = hd()
        return when (h.bankMode) {
            1 -> if (bz < 1.5f) floatArrayOf(h.bankAx, h.bankAz) else floatArrayOf(0f, 0f)
            2 -> if (bx > 3.5f) floatArrayOf(h.bankAx, h.bankAz) else floatArrayOf(0f, 0f)
            else -> floatArrayOf(0f, 0f)
        }
    }

    private fun startHole() {
        val h = hd()
        bx = h.teeX; bz = h.teeZ
        vx = 0f; vz = 0f; strokes = 0; settled = true; inCup = false
        Log.i(TAG, "course=${course + 1} hole=${hole + 1} start ball=(%.1f,%.1f) par=%d".format(bx, bz, h.par))
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxCourse) else 1
        course = level - 1
        pushEnd?.invoke(null)
        hole = 0
        total = 0
        for (i in 0..2) scoreHoles[i] = 0
        startHole()
        Log.i(TAG, "startGame course=${course + 1}")
    }

    override fun togglePause() {
        if (menu || endKind != 0) return
        cancelAim()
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

    private fun scorecard(): String {
        val par = holes().sumOf { it.par }
        var s = "course ${course + 1} scorecard\n"
        for (i in 0..2) s += "hole ${i + 1}: ${scoreHoles[i]} (par ${holes()[i].par})\n"
        val diff = total - par
        val ds = if (diff == 0) "even" else if (diff > 0) "+$diff" else "$diff"
        s += "total $total (par $par) $ds"
        return s
    }

    fun touchDown(px: Float, py: Float) {
        if (menu) { startGame(); return }
        if (paused) {
            paused = false
            pushEnd?.invoke(null)
            Log.i(TAG, "resume")
            return
        }
        if (endKind != 0) {
            if (campaignDone) { showMenu(); return }
            if (endKind == 1) {
                level++
                course = level - 1
            }
            endKind = 0
            pushEnd?.invoke(null)
            hole = 0
            total = 0
            for (i in 0..2) scoreHoles[i] = 0
            startHole()
            Log.i(TAG, "next course level=$level")
            return
        }
        val w = touchWorld(px, py) ?: return
        if (!settled) return
        aiming = true
        aimX = w[0]; aimZ = w[1]
    }

    fun cancelAim() { aiming = false }

    fun touchMove(px: Float, py: Float) {
        if (!aiming) return
        val target = touchWorld(px, py) ?: return
        aimX = target[0]
        aimZ = target[1]
    }

    fun touchUp(px: Float, py: Float) {
        if (!aiming) return
        aiming = false
        val w = touchWorld(px, py) ?: return
        var dx = bx - w[0]
        var dz = bz - w[1]
        val d = sqrt(dx * dx + dz * dz)
        if (d < 0.2f) return
        dx /= d; dz /= d
        val pw = (d * 3f).coerceIn(2f, 14f)
        putt(dx, dz, pw)
    }

    private var acc = 0f

    // fixed 1/60 physics steps: variable frame dt made device trajectories
    // diverge from the offline mirror (a layup putt could cup by luck)
    private fun step(dt: Float) {
        if (paused) return
        if (menu && !drill) return
        t += dt
        if (drill) drillTick()
        acc += dt
        var iter = 0
        while (acc >= 1f / 60f && iter < 6) {
            physStep(1f / 60f)
            acc -= 1f / 60f
            iter++
        }
        if (iter == 6) acc = 0f
    }

    private fun physStep(dt: Float) {
        if (settled) return
        val bp = bankPush()
        vx += bp[0] * dt; vz += bp[1] * dt
        vx *= 1f - 1.1f * dt
        vz *= 1f - 1.1f * dt
        bx += vx * dt; bz += vz * dt
        for (w in walls()) {
            val dx = bx - w[0]; val dz = bz - w[1]
            val ex = w[2] + 0.18f; val ez = w[3] + 0.18f
            if (abs(dx) < ex && abs(dz) < ez) {
                val ox = ex - abs(dx); val oz = ez - abs(dz)
                if (ox < oz) {
                    bx += if (dx > 0) ox else -ox
                    if ((dx > 0 && vx < 0) || (dx < 0 && vx > 0)) {
                        vx = -vx * 0.7f
                        if (!bankLogged) { bankLogged = true; Log.i(TAG, "rebound rail at (%.1f,%.1f)".format(bx, bz)) }
                    }
                } else {
                    bz += if (dz > 0) oz else -oz
                    if ((dz > 0 && vz < 0) || (dz < 0 && vz > 0)) {
                        vz = -vz * 0.7f
                        if (!bankLogged) { bankLogged = true; Log.i(TAG, "rebound rail at (%.1f,%.1f)".format(bx, bz)) }
                    }
                }
            }
        }
        val c = hd()
        val d = sqrt((bx - c.cupX) * (bx - c.cupX) + (bz - c.cupZ) * (bz - c.cupZ))
        val sp = sqrt(vx * vx + vz * vz)
        if (d < 0.35f && sp < 3f && !inCup) {
            inCup = true
            settled = true
            scoreHoles[hole] = strokes
            total += strokes
            Log.i(TAG, "cup! course=${course + 1} hole=${hole + 1} strokes=$strokes total=$total")
            if (!cupLogged) cupLogged = true
            if (drill) {
                // route drill controls hole progression itself
                if (rRoute == 0) {
                    rRoute = 1; rPutt = 0
                    hole = rHole; startHole()
                } else {
                    rHole++; rRoute = 0; rPutt = 0
                    if (rHole >= 3) {
                        rDone = true
                        Log.i(TAG, "ROUTES DONE course=${course + 1}")
                        endKind = 1
                        pushEnd?.invoke(scorecard())
                    } else {
                        hole = rHole; startHole()
                    }
                }
                return
            }
            hole++
            if (hole > 2) {
                hole = 2
                endKind = 1
                campaignDone = level >= maxCourse
                Log.i(TAG, "COURSE TOTAL strokes=$total after 3 holes course=${course + 1} level=$level")
                pushEnd?.invoke(if (campaignDone)
                    "GOLF CHAMPION!\n\n$maxCourse courses done\n\n${scorecard()}\n\nTAP FOR MENU"
                    else "COURSE $level COMPLETE!\n\n${scorecard()}\n\nTAP FOR COURSE ${level + 1}")
            } else startHole()
        } else if (sp < 0.15f) {
            settled = true
            Log.i(TAG, "settled strokes=$strokes ball=(%.1f,%.1f)".format(bx, bz))
        }
    }

    private fun putt(dirX: Float, dirZ: Float, power: Float) {
        var dx = dirX; var dz = dirZ
        val d = sqrt(dx * dx + dz * dz)
        if (d < 1e-4) return
        dx /= d; dz /= d
        vx = dx * power; vz = dz * power
        strokes++
        settled = false
        Log.i(TAG, "stroke $strokes dir=(%.2f,%.2f) power=%.1f".format(dx, dz, power))
    }

    // Applies the mirror-verified route putts (same physics as play) so every
    // hole's straightforward and lower-stroke route is proven on the phone.
    private fun drillTick() {
        if (menu) { startGame(); return }
        if (endKind != 0 || rDone) return
        if (drillMode != "routes") return
        if (!settled) return
        val seq = if (rRoute == 0) hd().straight else hd().better
        if (rPutt >= seq.size) return
        val p = seq[rPutt]
        val a = p[0] * 3.14159265f / 180f
        Log.i(TAG, "route ${if (rRoute == 0) "straight" else "better"} course=${course + 1} hole=${rHole + 1} putt ${rPutt + 1}/${seq.size}")
        rPutt++
        putt(cos(a), sin(a), p[1])
    }

    // ---- 3D scene: perspective camera, raised walls, sloped bank mesh ----
    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(6000 * 3)
    private val colArr = FloatArray(6000 * 4)
    private var nV = 0
    private val lightDir = floatArrayOf(0.35f, 0.85f, -0.4f).also {
        val d = sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2])
        it[0] /= d; it[1] /= d; it[2] /= d
    }
    private var viewW = 720f
    private var viewH = 1280f
    private val pr = persp(1.15f, 720f / 1280f, 0.5f, 60f)
    private val mv = lookAt(0f, 10.5f, -9.5f, 0f, 0f, 0.5f)
    private val invVP = invert4(mul4(pr, mv))

    private fun shade(nr: Float, ng: Float, nb: Float): Float =
        0.35f + 0.65f * max(0f, nr * lightDir[0] + ng * lightDir[1] + nb * lightDir[2])

    private fun v3(x: Float, y: Float, z: Float, nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        val s = shade(nr, ng, nb)
        posArr[nV * 3] = x; posArr[nV * 3 + 1] = y; posArr[nV * 3 + 2] = z
        colArr[nV * 4] = r * s; colArr[nV * 4 + 1] = g * s; colArr[nV * 4 + 2] = b * s; colArr[nV * 4 + 3] = 1f
        nV++
    }
    private fun tri3(ax: Float, ay: Float, az: Float, bx2: Float, by: Float, bz2: Float,
                     cx: Float, cy: Float, cz: Float, nr: Float, ng: Float, nb: Float,
                     r: Float, g: Float, b: Float) {
        v3(ax, ay, az, nr, ng, nb, r, g, b); v3(bx2, by, bz2, nr, ng, nb, r, g, b); v3(cx, cy, cz, nr, ng, nb, r, g, b)
    }
    private fun quad3(ax: Float, ay: Float, az: Float, bx2: Float, by: Float, bz2: Float,
                      cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
                      nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        tri3(ax, ay, az, bx2, by, bz2, cx, cy, cz, nr, ng, nb, r, g, b)
        tri3(ax, ay, az, cx, cy, cz, dx, dy, dz, nr, ng, nb, r, g, b)
    }

    private fun wallBox(w: FloatArray) {
        val cx = w[0]; val cz = w[1]; val hx = w[2]; val hz = w[3]
        val h = 0.5f
        val r = 0.62f; val g = 0.66f; val b = 0.72f
        quad3(cx - hx, h, cz - hz, cx + hx, h, cz - hz, cx + hx, h, cz + hz, cx - hx, h, cz + hz, 0f, 1f, 0f, r, g, b)
        quad3(cx + hx, 0f, cz - hz, cx + hx, h, cz - hz, cx + hx, h, cz + hz, cx + hx, 0f, cz + hz, 1f, 0f, 0f, r, g, b)
        quad3(cx - hx, 0f, cz - hz, cx - hx, h, cz - hz, cx - hx, h, cz + hz, cx - hx, 0f, cz + hz, -1f, 0f, 0f, r, g, b)
        quad3(cx - hx, 0f, cz + hz, cx - hx, h, cz + hz, cx + hx, h, cz + hz, cx + hx, 0f, cz + hz, 0f, 0f, 1f, r, g, b)
        quad3(cx - hx, 0f, cz - hz, cx - hx, h, cz - hz, cx + hx, h, cz - hz, cx + hx, 0f, cz - hz, 0f, 0f, -1f, r, g, b)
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

    // sloped bank mesh matching the physics push direction
    private fun bankMesh() {
        val h = hd()
        val r = 0.16f; val g = 0.42f; val b = 0.20f
        val rise = 0.45f
        when (h.bankMode) {
            1 -> { // push +z while z<1.5: surface high at low z
                quad3(-5.0f, 0f, 1.5f, -5.0f, rise, -5.0f, 5.0f, rise, -5.0f, 5.0f, 0f, 1.5f, 0f, 1f, 0f, r, g, b)
            }
            2 -> { // push +z while x>3.5: surface high at high x
                quad3(3.5f, 0f, -5.0f, 3.5f, 0f, 5.0f, 5.0f, rise, 5.0f, 5.0f, rise, -5.0f, 0f, 1f, 0f, r, g, b)
            }
            3 -> { // push -x while z<1.5: surface high at high x
                quad3(-5.0f, 0f, -5.0f, -5.0f, 0f, 1.5f, 5.0f, rise, 1.5f, 5.0f, rise, -5.0f, 0f, 1f, 0f, r, g, b)
            }
        }
    }

    private val sph = ArrayList<Float>()
    private fun buildSphere() {
        val lat = 8; val lon = 12
        fun p(t: Float, p0: Float): FloatArray =
            floatArrayOf(sin(t) * cos(p0), cos(t), sin(t) * sin(p0))
        for (i in 0 until lat) {
            val t0 = (Math.PI * i / lat).toFloat()
            val t1 = (Math.PI * (i + 1) / lat).toFloat()
            for (j in 0 until lon) {
                val p0 = (2 * Math.PI * j / lon).toFloat()
                val p1 = (2 * Math.PI * (j + 1) / lon).toFloat()
                val a = p(t0, p0); val b = p(t1, p0); val c = p(t1, p1); val d = p(t0, p1)
                sph.add(a[0]); sph.add(a[1]); sph.add(a[2])
                sph.add(b[0]); sph.add(b[1]); sph.add(b[2])
                sph.add(c[0]); sph.add(c[1]); sph.add(c[2])
                sph.add(a[0]); sph.add(a[1]); sph.add(a[2])
                sph.add(c[0]); sph.add(c[1]); sph.add(c[2])
                sph.add(d[0]); sph.add(d[1]); sph.add(d[2])
            }
        }
    }

    private fun drawMarble() {
        val rad = 0.22f
        val r = 0.95f; val g = 0.95f; val b = 0.95f
        var i = 0
        while (i < sph.size) {
            val nx = sph[i]; val ny = sph[i + 1]; val nz = sph[i + 2]
            posArr[nV * 3] = bx + rad * nx; posArr[nV * 3 + 1] = rad + rad * ny; posArr[nV * 3 + 2] = bz + rad * nz
            val s = shade(nx, ny, nz)
            colArr[nV * 4] = r * s; colArr[nV * 4 + 1] = g * s; colArr[nV * 4 + 2] = b * s; colArr[nV * 4 + 3] = 1f
            nV++
            i += 3
        }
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

    private fun mul4(a: FloatArray, b: FloatArray): FloatArray {
        val o = FloatArray(16)
        for (c in 0 until 4) for (r in 0 until 4) {
            var s = 0f
            for (k in 0 until 4) s += a[k * 4 + r] * b[c * 4 + k]
            o[c * 4 + r] = s
        }
        return o
    }

    private fun invert4(m: FloatArray): FloatArray {
        val o = FloatArray(16)
        o[0] = m[5] * m[10] * m[15] - m[5] * m[11] * m[14] - m[9] * m[6] * m[15] + m[9] * m[7] * m[14] + m[13] * m[6] * m[11] - m[13] * m[7] * m[10]
        o[4] = -m[4] * m[10] * m[15] + m[4] * m[11] * m[14] + m[8] * m[6] * m[15] - m[8] * m[7] * m[14] - m[12] * m[6] * m[11] + m[12] * m[7] * m[10]
        o[8] = m[4] * m[9] * m[15] - m[4] * m[11] * m[13] - m[8] * m[5] * m[15] + m[8] * m[7] * m[13] + m[12] * m[5] * m[11] - m[12] * m[7] * m[9]
        o[12] = -m[4] * m[9] * m[14] + m[4] * m[10] * m[13] + m[8] * m[5] * m[14] - m[8] * m[6] * m[13] - m[12] * m[5] * m[10] + m[12] * m[6] * m[9]
        o[1] = -m[1] * m[10] * m[15] + m[1] * m[11] * m[14] + m[9] * m[2] * m[15] - m[9] * m[3] * m[14] - m[13] * m[2] * m[11] + m[13] * m[3] * m[10]
        o[5] = m[0] * m[10] * m[15] - m[0] * m[11] * m[14] - m[8] * m[2] * m[15] + m[8] * m[3] * m[14] + m[12] * m[2] * m[11] - m[12] * m[3] * m[10]
        o[9] = -m[0] * m[9] * m[15] + m[0] * m[11] * m[13] + m[8] * m[1] * m[15] - m[8] * m[3] * m[13] - m[12] * m[1] * m[11] + m[12] * m[3] * m[9]
        o[13] = m[0] * m[9] * m[14] - m[0] * m[10] * m[13] - m[8] * m[1] * m[14] + m[8] * m[2] * m[13] + m[12] * m[1] * m[10] - m[12] * m[2] * m[9]
        o[2] = m[1] * m[6] * m[15] - m[1] * m[7] * m[14] - m[5] * m[2] * m[15] + m[5] * m[3] * m[14] + m[13] * m[2] * m[7] - m[13] * m[3] * m[6]
        o[6] = -m[0] * m[6] * m[15] + m[0] * m[7] * m[14] + m[4] * m[2] * m[15] - m[4] * m[3] * m[14] - m[12] * m[2] * m[7] + m[12] * m[3] * m[6]
        o[10] = m[0] * m[5] * m[15] - m[0] * m[7] * m[13] - m[4] * m[1] * m[15] + m[4] * m[3] * m[13] + m[12] * m[1] * m[7] - m[12] * m[3] * m[5]
        o[14] = -m[0] * m[5] * m[14] + m[0] * m[6] * m[13] + m[4] * m[1] * m[14] - m[4] * m[2] * m[13] - m[12] * m[1] * m[6] + m[12] * m[2] * m[5]
        o[3] = -m[1] * m[6] * m[11] + m[1] * m[7] * m[10] + m[5] * m[2] * m[11] - m[5] * m[3] * m[10] - m[9] * m[2] * m[7] + m[9] * m[3] * m[6]
        o[7] = m[0] * m[6] * m[11] - m[0] * m[7] * m[10] - m[4] * m[2] * m[11] + m[4] * m[3] * m[10] + m[8] * m[2] * m[7] - m[8] * m[3] * m[6]
        o[11] = -m[0] * m[5] * m[11] + m[0] * m[7] * m[9] + m[4] * m[1] * m[11] - m[4] * m[3] * m[9] - m[8] * m[1] * m[7] + m[8] * m[3] * m[5]
        o[15] = m[0] * m[5] * m[10] - m[0] * m[6] * m[9] - m[4] * m[1] * m[10] + m[4] * m[2] * m[9] + m[8] * m[1] * m[6] - m[8] * m[2] * m[5]
        var det = m[0] * o[0] + m[1] * o[4] + m[2] * o[8] + m[3] * o[12]
        if (det == 0f) return FloatArray(16)
        det = 1f / det
        for (i in 0 until 16) o[i] *= det
        return o
    }

    // project a screen point onto the y=0 playing surface
    private fun touchWorld(px: Float, py: Float): FloatArray? {
        val nx = px / viewW * 2f - 1f
        val ny = 1f - py / viewH * 2f
        fun unproj(z: Float): FloatArray {
            val x = invVP[0] * nx + invVP[4] * ny + invVP[8] * z + invVP[12]
            val y = invVP[1] * nx + invVP[5] * ny + invVP[9] * z + invVP[13]
            val zz = invVP[2] * nx + invVP[6] * ny + invVP[10] * z + invVP[14]
            val w = invVP[3] * nx + invVP[7] * ny + invVP[11] * z + invVP[15]
            return floatArrayOf(x / w, y / w, zz / w)
        }
        val p0 = unproj(-1f)
        val p1 = unproj(1f)
        val dy = p1[1] - p0[1]
        if (abs(dy) < 1e-6) return null
        val tt = -p0[1] / dy
        return floatArrayOf(p0[0] + (p1[0] - p0[0]) * tt, p0[2] + (p1[2] - p0[2]) * tt)
    }

    private fun compile(t: Int, src: String): Int {
        val sh = GLES20.glCreateShader(t)
        GLES20.glShaderSource(sh, src)
        GLES20.glCompileShader(sh)
        return sh
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.06f, 0.05f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        buildSphere()
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec3 P;attribute vec4 C;uniform mat4 MV;uniform mat4 PR;varying vec4 vc;void main(){vc=C;gl_Position=PR*MV*vec4(P,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        Log.i(TAG, "started seed=$seed drill=$drill mode=$drillMode course=$level")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        viewW = w.toFloat(); viewH = h.toFloat()
    }

    private fun drawWorld() {
        quad3(-5.2f, 0f, -5.2f, -5.2f, 0f, 5.2f, 5.2f, 0f, 5.2f, 5.2f, 0f, -5.2f, 0f, 1f, 0f, 0.12f, 0.34f, 0.16f)
        bankMesh()
        for (w in walls()) wallBox(w)
        val c = hd()
        disc3(c.cupX, c.cupZ, 0.02f, 0.45f, 0.0f, 0.0f, 0.0f)
        // flag
        quad3(c.cupX + 0.45f, 0f, c.cupZ - 0.05f, c.cupX + 0.5f, 0f, c.cupZ - 0.05f,
            c.cupX + 0.5f, 1.1f, c.cupZ - 0.05f, c.cupX + 0.45f, 1.1f, c.cupZ - 0.05f, 0f, 0f, 1f, 0.85f, 0.85f, 0.85f)
        quad3(c.cupX + 0.5f, 1.1f, c.cupZ - 0.05f, c.cupX + 1.1f, 1.0f, c.cupZ - 0.05f,
            c.cupX + 0.5f, 0.8f, c.cupZ - 0.05f, c.cupX + 0.5f, 0.8f, c.cupZ - 0.05f,
            0f, 0f, 1f, 0.85f, 0.15f, 0.15f)
        drawMarble()
        if (aiming) {
            // aim line from ball toward the pull direction
            val dx = bx - aimX; val dz = bz - aimZ
            val d = sqrt(dx * dx + dz * dz)
            if (d > 0.2f) {
                val ux = dx / d; val uz = dz / d
                quad3(bx - uz * 0.05f, 0.25f, bz + ux * 0.05f,
                    bx + ux * min(d, 4f) - uz * 0.05f, 0.25f, bz + uz * min(d, 4f) + ux * 0.05f,
                    bx + ux * min(d, 4f) + uz * 0.05f, 0.25f, bz + uz * min(d, 4f) - ux * 0.05f,
                    bx + uz * 0.05f, 0.25f, bz - ux * 0.05f, 0f, 1f, 0f, 0.95f, 0.95f, 0.95f)
            }
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastN == 0L) lastN = now
        var dt = (now - lastN) / 1e9f
        lastN = now
        if (dt > 0.08f) dt = 0.08f
        step(dt)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        nV = 0
        drawWorld()
        GLES20.glUseProgram(prog)
        posB.clear(); posB.put(posArr, 0, nV * 3); posB.position(0); posB.limit(nV * 3)
        colB.clear(); colB.put(colArr, 0, nV * 4); colB.position(0); colB.limit(nV * 4)
        val pLoc = GLES20.glGetAttribLocation(prog, "P")
        val cLoc = GLES20.glGetAttribLocation(prog, "C")
        GLES20.glEnableVertexAttribArray(pLoc)
        GLES20.glVertexAttribPointer(pLoc, 3, GLES20.GL_FLOAT, false, 0, posB)
        GLES20.glEnableVertexAttribArray(cLoc)
        GLES20.glVertexAttribPointer(cLoc, 4, GLES20.GL_FLOAT, false, 0, colB)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, mv, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nV)
        pushHud?.invoke("Course ${course + 1}/$maxCourse   Hole ${hole + 1}/3   Par ${hd().par}\nStrokes $strokes   Total $total")
    }
}
