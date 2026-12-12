package com.ksu.phonegames.fp_key_hunt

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
        const val TAG = "FpKeyHunt"
        val MENU_TEXT = "FIRST-PERSON KEY HUNT\n\n" +
            "left thumb walks\n" +
            "right thumb turns\n" +
            "find the brass key\n" +
            "and unlock the red door\n" +
            "3 rooms: courtyard hut,\n" +
            "twin rooms, tower ring\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
        const val MC = 12
        const val MR = 12
        const val SPEED = 2.2f
        const val EYE = 0.75f
        const val WH = 1.7f
    }

    var pushHud: ((String) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    private var endKind = 0
    private var menu = true
    private var paused = false
    private var campaignDone = false
    private val maxLevel = 3
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    var seed = 1
    var drill = false
    var drillMode = "route"
    var forceLevel = 0

    // Three authored maps (BFS-verified: key and exit front reachable).
    // '#' wall, 'L' landmark wall, 'D' locked exit door, 'K' key, 'S' start.
    private val mapStrings = arrayOf(
        arrayOf(
            "##D#########",
            "#..........#",
            "#..L.......#",
            "#..........#",
            "#..#######.#",
            "#..#.....#.#",
            "#..#..K..#.#",
            "#..#.....#.#",
            "#..###.###.#",
            "#..........#",
            "#......S...#",
            "############"
        ),
        arrayOf(
            "############",
            "#D....#...L#",
            "#.....#...##",
            "#..L..#..L.#",
            "#.....#....#",
            "#.#####.####",
            "#.....#....#",
            "#..K..#....#",
            "#.....#....#",
            "####.##....#",
            "#......S...#",
            "############"
        ),
        arrayOf(
            "############",
            "#.........D#",
            "#..LLLLLL..#",
            "#..LLLLLL..#",
            "#..LLLLLL..#",
            "#..LLLLLL..#",
            "#..........#",
            "#...S......#",
            "#..........#",
            "#.....#K#..#",
            "#.....###..#",
            "############"
        )
    )
    private val mapNames = arrayOf("courtyard hut", "twin rooms", "tower ring")

    // 0 open, 1 wall, 2 door (locked exit), 3 landmark wall
    private val map = IntArray(MC * MR)
    private var startC = 7; private var startR = 10
    private var keyC = 6; private var keyR = 6
    private var doorC = 2; private var doorR = 0
    private var px = 7.5f
    private var pz = 10.5f
    private var yaw = 0f
    private var hasKey = false
    private var opened = false
    private var lockLogged = 0f
    private var t = 0f
    private var acc = 0f
    private val fixed = 1f / 60f
    private var lastN = 0L

    // pointers: id -> half(0 left,1 right), ox, oy
    private val pDown = HashMap<Int, Int>()
    private val pOrg = HashMap<Int, FloatArray>()

    fun clearInput() {
        pDown.clear()
        pOrg.clear()
        stickX = 0f
        stickY = 0f
    }
    private var stickX = 0f
    private var stickY = 0f

    private fun parseMap() {
        map.fill(0)
        val rows = mapStrings[(level - 1).coerceIn(0, mapStrings.size - 1)]
        for (r in 0 until MR) for (c in 0 until MC) {
            when (rows[r][c]) {
                '#' -> map[r * MC + c] = 1
                'L' -> map[r * MC + c] = 3
                'D' -> { map[r * MC + c] = 2; doorC = c; doorR = r }
                'K' -> { keyC = c; keyR = r }
                'S' -> { startC = c; startR = r }
            }
        }
    }

    private fun solid(c: Int, r: Int): Boolean {
        if (c < 0 || r < 0 || c >= MC || r >= MR) return true
        val v = map[r * MC + c]
        if (v == 1 || v == 3) return true
        if (v == 2 && !opened) return true
        return false
    }

    // start facing: hut doorway, key-room gap through the divider, tower-ring side corridor
    private val startYaw = floatArrayOf(-0.46f, -1.16f, 1.57f)

    private fun startLevel() {
        parseMap()
        px = startC + 0.5f; pz = startR + 0.5f
        yaw = startYaw[(level - 1).coerceIn(0, startYaw.size - 1)]
        hasKey = false; opened = false; lockLogged = 0f
        t = 0f; nextLog = 2f
        Log.i(TAG, "startLevel n=$level start=($startC,$startR) key=($keyC,$keyR) door=($doorC,$doorR)")
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxLevel) else 1
        pushEnd?.invoke(null)
        startLevel()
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

    fun ptrDown(id: Int, x: Float, y: Float) {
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
            startLevel()
            Log.i(TAG, "next level=$level")
            return
        }
        val half = if (x < viewW / 2f) 0 else 1
        pDown[id] = half
        pOrg[id] = floatArrayOf(x, y)
        Log.i(TAG, "ptrDown id=$id half=${if (half == 0) "L" else "R"}")
    }

    fun ptrMove(id: Int, x: Float, y: Float) {
        val o = pOrg[id] ?: return
        if (pDown[id] == 1) {
            yaw -= (x - o[0]) * 0.004f
            o[0] = x
        } else {
            stickX = ((x - o[0]) / 60f).coerceIn(-1f, 1f)
            stickY = ((y - o[1]) / 60f).coerceIn(-1f, 1f)
        }
    }

    fun ptrUp(id: Int) {
        if (pDown[id] == 0) { stickX = 0f; stickY = 0f }
        pDown.remove(id)
        pOrg.remove(id)
    }

    private fun tryMove(dx: Float, dz: Float) {
        val r = 0.3f
        var nx = px + dx
        if (!hits(nx, pz, r)) px = nx
        var nz = pz + dz
        if (!hits(px, nz, r)) pz = nz
    }

    private fun hits(x: Float, z: Float, r: Float): Boolean {
        val c0 = (x - r).toInt(); val c1 = (x + r).toInt()
        val r0 = (z - r).toInt(); val r1 = (z + r).toInt()
        for (rr in r0..r1) for (cc in c0..c1) {
            if (!solid(cc, rr)) continue
            val qx = x.coerceIn(cc.toFloat(), cc + 1f)
            val qz = z.coerceIn(rr.toFloat(), rr + 1f)
            val ddx = x - qx
            val ddz = z - qz
            if (ddx * ddx + ddz * ddz < r * r) return true
        }
        return false
    }

    private fun stepFixed(dt: Float) {
        if (paused || menu) return
        t += dt
        if (drill) drillTick(dt)
        if (endKind != 0) return
        val fx = sin(yaw); val fz = -cos(yaw)
        val rx = cos(yaw); val rz = sin(yaw)
        var mx = fx * -stickY + rx * stickX
        var mz = fz * -stickY + rz * stickX
        val d = sqrt(mx * mx + mz * mz)
        if (d > 1f) { mx /= d; mz /= d }
        if (d > 0.05f) {
            tryMove(mx * SPEED * dt, mz * SPEED * dt)
        }
        // key pickup
        if (!hasKey) {
            val kx = keyC + 0.5f; val kz = keyR + 0.5f
            if (abs(px - kx) < 0.6f && abs(pz - kz) < 0.6f) {
                hasKey = true
                Log.i(TAG, "key taken at ($keyC,$keyR) pos=(%.2f,%.2f)".format(px, pz))
            }
        }
        // exit door
        val dx = px - (doorC + 0.5f); val dz = pz - (doorR + 0.5f)
        if (sqrt(dx * dx + dz * dz) < 1.2f) {
            if (!hasKey) {
                if (t - lockLogged > 1.0f) { lockLogged = t; Log.i(TAG, "exit locked - need key") }
            } else if (!opened) {
                opened = true
                endKind = 1
                campaignDone = level >= maxLevel
                Log.i(TAG, "exit opened - LEVEL COMPLETE key=yes level=$level")
                pushEnd?.invoke(if (campaignDone)
                    "KEY MASTER!\n\nall $maxLevel rooms cleared\n\nTAP FOR MENU"
                    else "LEVEL $level COMPLETE!\nkey opened the door\n\nTAP FOR LEVEL ${level + 1}")
            }
        }
    }

    // ---- drill: teach walk+look with both thumbs, then autopilot routes ----
    private var drillPhase = 0
    private var drillT = 0f
    private var dWp = 0
    private var wpT = 0f
    private var drillDone = false
    private var nextLog = 2f

    // key routes (map cell centers) and exit routes per level
    private val keyWp = arrayOf(
        arrayOf(floatArrayOf(6.5f, 9.5f), floatArrayOf(6.5f, 8.5f), floatArrayOf(6.5f, 6.5f)),
        arrayOf(floatArrayOf(4.5f, 10.5f), floatArrayOf(4.5f, 9.5f), floatArrayOf(4.5f, 8.5f),
            floatArrayOf(3.5f, 8.5f), floatArrayOf(3.5f, 7.5f)),
        arrayOf(floatArrayOf(4.5f, 8.5f), floatArrayOf(7.5f, 8.5f), floatArrayOf(7.5f, 9.5f))
    )
    private val exitWp = arrayOf(
        arrayOf(
            floatArrayOf(6.5f, 8.5f), floatArrayOf(6.5f, 9.5f), floatArrayOf(2.5f, 9.5f),
            floatArrayOf(1.5f, 9.5f), floatArrayOf(1.5f, 1.5f), floatArrayOf(2.5f, 1.5f),
            floatArrayOf(2.5f, 1.3f)
        ),
        arrayOf(
            floatArrayOf(4.5f, 8.5f), floatArrayOf(4.5f, 9.5f), floatArrayOf(4.5f, 10.5f),
            floatArrayOf(7.5f, 10.5f), floatArrayOf(7.5f, 9.5f), floatArrayOf(7.5f, 8.5f),
            floatArrayOf(7.5f, 7.5f), floatArrayOf(7.5f, 6.5f), floatArrayOf(7.5f, 5.5f),
            floatArrayOf(7.5f, 4.5f), floatArrayOf(9.5f, 4.5f), floatArrayOf(10.5f, 4.5f),
            floatArrayOf(10.5f, 3.5f), // optional dead-end closet, then return route
            floatArrayOf(10.5f, 4.5f), floatArrayOf(7.5f, 4.5f), floatArrayOf(7.5f, 5.5f),
            floatArrayOf(7.5f, 6.5f), floatArrayOf(7.5f, 7.5f), floatArrayOf(7.5f, 8.5f),
            floatArrayOf(7.5f, 9.5f), floatArrayOf(7.5f, 10.5f), floatArrayOf(4.5f, 10.5f),
            floatArrayOf(4.5f, 9.5f), floatArrayOf(4.5f, 8.5f), floatArrayOf(1.5f, 8.5f),
            floatArrayOf(1.5f, 7.5f), floatArrayOf(1.5f, 6.5f), floatArrayOf(1.5f, 5.5f),
            floatArrayOf(1.5f, 4.5f), floatArrayOf(1.5f, 3.5f), floatArrayOf(1.5f, 2.3f)
        ),
        arrayOf(
            floatArrayOf(7.5f, 8.5f), floatArrayOf(9.5f, 8.5f), floatArrayOf(9.5f, 6.5f),
            floatArrayOf(9.5f, 4.5f), floatArrayOf(9.5f, 2.5f), floatArrayOf(10.5f, 2.3f)
        )
    )

    private fun goto(tx: Float, tz: Float): Boolean {
        val dt = fixed
        val dx = tx - px; val dz = tz - pz
        val d = sqrt(dx * dx + dz * dz)
        if (d < 0.35f) return true
        val yawT = atan2(dx, -dz)
        var dy = yawT - yaw
        while (dy > 3.14159f) dy -= 6.28318f
        while (dy < -3.14159f) dy += 6.28318f
        yaw += dy.coerceIn(-3.5f * dt, 3.5f * dt)
        if (abs(dy) < 0.5f) tryMove(dx / d * SPEED * dt, dz / d * SPEED * dt)
        return false
    }

    private fun drillTick(dt: Float) {
        if (drillDone) return
        if (endKind != 0) {
            drillDone = true
            Log.i(TAG, "DRILL WIN map=$level pos=(%.2f,%.2f) t=%.1f".format(px, pz, t))
            return
        }
        drillT += dt
        if (t >= nextLog) {
            nextLog = t + 2f
            Log.i(TAG, "drill st t=%.1f ph=%d wp=%d pos=(%.2f,%.2f) yaw=%.2f key=%s".format(t, drillPhase, dWp, px, pz, yaw, hasKey))
        }
        when (drillPhase) {
            0 -> {
                // teach simultaneous walking + looking with two thumbs
                if (drillT < 0.3f && dWp == 0) {
                    dWp = 1
                    ptrDown(90, 180f, 900f)
                    ptrDown(91, 540f, 900f)
                    stickY = -1f
                }
                if (dWp == 1) {
                    ptrMove(91, 540f + (drillT - 0.3f) * 160f, 900f)
                    if (drillT > 1.9f) {
                        Log.i(TAG, "teach done: walk+turn pos=(%.2f,%.2f) yaw=%.2f".format(px, pz, yaw))
                        ptrUp(90); ptrUp(91)
                        stickX = 0f; stickY = 0f
                        dWp = 0
                        // respawn at the start so the route runs from a known spot
                        px = startC + 0.5f; pz = startR + 0.5f
                        yaw = startYaw[(level - 1).coerceIn(0, startYaw.size - 1)]
                        drillPhase = 1
                        drillT = 0f
                    }
                }
            }
            1 -> {
                val seq = keyWp[level - 1]
                if (dWp >= seq.size) {
                    dWp = 0; wpT = 0f; drillPhase = 2; drillT = 0f
                    Log.i(TAG, "drill: key route done pos=(%.2f,%.2f), heading to exit".format(px, pz))
                } else if (goto(seq[dWp][0], seq[dWp][1])) {
                    dWp++; wpT = 0f
                } else {
                    wpT += dt
                    if (wpT > 8f) {
                        Log.i(TAG, "drill: wp $dWp stuck at (%.2f,%.2f) - skipping".format(px, pz))
                        dWp++; wpT = 0f
                    }
                }
            }
            2 -> {
                val seq = exitWp[level - 1]
                if (dWp >= seq.size) {
                    drillDone = true
                    Log.i(TAG, "drill: exit route done but exit NOT triggered pos=(%.2f,%.2f)".format(px, pz))
                } else if (goto(seq[dWp][0], seq[dWp][1])) {
                    dWp++; wpT = 0f
                } else {
                    wpT += dt
                    if (wpT > 8f) {
                        Log.i(TAG, "drill: wp $dWp stuck at (%.2f,%.2f) - skipping".format(px, pz))
                        dWp++; wpT = 0f
                    }
                }
            }
        }
    }

    // ---- 3D scene: eye-level camera, low-poly wall boxes, corner minimap ----
    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(8000 * 3)
    private val colArr = FloatArray(8000 * 4)
    private var nV = 0
    private var nVMain = 0
    private val lightDir = floatArrayOf(0.35f, 0.85f, -0.4f).also {
        val d = sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2])
        it[0] /= d; it[1] /= d; it[2] /= d
    }
    private var viewW = 720f
    private var viewH = 1280f
    private var pr = persp(1.15f, 720f / 1280f, 0.1f, 40f)
    private val ident = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }

    private fun shade(nr: Float, ng: Float, nb: Float): Float =
        0.35f + 0.65f * max(0f, nr * lightDir[0] + ng * lightDir[1] + nb * lightDir[2])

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

    private fun wallBox(cx: Float, cz: Float, r: Float, g: Float, b: Float) {
        val hx = 0.5f; val hz = 0.5f; val h = WH
        quad3(cx - hx, h, cz - hz, cx + hx, h, cz - hz, cx + hx, h, cz + hz, cx - hx, h, cz + hz, 0f, 1f, 0f, r, g, b)
        quad3(cx + hx, 0f, cz - hz, cx + hx, h, cz - hz, cx + hx, h, cz + hz, cx + hx, 0f, cz + hz, 1f, 0f, 0f, r, g, b)
        quad3(cx - hx, 0f, cz - hz, cx - hx, h, cz - hz, cx - hx, h, cz + hz, cx - hx, 0f, cz + hz, -1f, 0f, 0f, r, g, b)
        quad3(cx - hx, 0f, cz + hz, cx - hx, h, cz + hz, cx + hx, h, cz + hz, cx + hx, 0f, cz + hz, 0f, 0f, 1f, r, g, b)
        quad3(cx - hx, 0f, cz - hz, cx - hx, h, cz - hz, cx + hx, h, cz - hz, cx + hx, 0f, cz - hz, 0f, 0f, -1f, r, g, b)
    }

    private fun keyBox() {
        val cx = keyC + 0.5f; val cz = keyR + 0.5f
        val a = t * 2.2f
        val ca = cos(a); val sa = sin(a)
        val h = 0.16f
        fun rp(ox: Float, oz: Float): FloatArray =
            floatArrayOf(cx + ox * ca - oz * sa, cz + ox * sa + oz * ca)
        val p1 = rp(-h, -h); val p2 = rp(h, -h); val p3 = rp(h, h); val p4 = rp(-h, h)
        val y0 = 0.35f; val y1 = 0.65f
        val r = 0.95f; val g = 0.78f; val b = 0.15f
        val pts = arrayOf(p1, p2, p3, p4)
        for (i in 0..3) {
            val a2 = pts[i]; val b2 = pts[(i + 1) % 4]
            val ex = b2[0] - a2[0]; val ez = b2[1] - a2[1]
            var nx = ez; var nz = -ex
            val mx = (a2[0] + b2[0]) * 0.5f - cx
            val mz = (a2[1] + b2[1]) * 0.5f - cz
            if (nx * mx + nz * mz < 0f) { nx = -nx; nz = -nz }
            val nl = sqrt(nx * nx + nz * nz)
            if (nl > 1e-6f) { nx /= nl; nz /= nl } else { nx = 0f; nz = 1f }
            quad3(a2[0], y0, a2[1], b2[0], y0, b2[1], b2[0], y1, b2[1], a2[0], y1, a2[1], nx, 0f, nz, r, g, b)
        }
        quad3(p1[0], y1, p1[1], p2[0], y1, p2[1], p3[0], y1, p3[1], p4[0], y1, p4[1], 0f, 1f, 0f, r, g, b)
    }

    private fun drawWorld3D() {
        // checkered floor
        for (r in 0 until MR) for (c in 0 until MC) {
            val dark = (c + r) % 2 == 0
            val rr = if (dark) 0.13f else 0.17f
            quad3(c.toFloat(), 0f, r.toFloat(), (c + 1).toFloat(), 0f, r.toFloat(),
                (c + 1).toFloat(), 0f, (r + 1).toFloat(), c.toFloat(), 0f, (r + 1).toFloat(),
                0f, 1f, 0f, rr, rr, rr * 1.15f)
        }
        // walls, landmarks, door
        for (r in 0 until MR) for (c in 0 until MC) {
            val v = map[r * MC + c]
            if (v == 0) continue
            val cx = c + 0.5f; val cz = r + 0.5f
            when (v) {
                1 -> {
                    val tint = 0.90f + 0.10f * (((c * 7 + r * 13) % 3) / 2f)
                    wallBox(cx, cz, 0.55f * tint, 0.50f * tint, 0.46f * tint)
                }
                3 -> wallBox(cx, cz, 0.16f, 0.55f, 0.62f)
                2 -> {
                    if (!opened) wallBox(cx, cz, 0.72f, 0.20f, 0.20f)
                    else wallBox(cx, cz, 0.20f, 0.78f, 0.34f)
                }
            }
        }
        // green pad in front of the door once the key is held
        if (hasKey && !opened) {
            val nbs = arrayOf(intArrayOf(0, 1), intArrayOf(0, -1), intArrayOf(1, 0), intArrayOf(-1, 0))
            for (nb in nbs) {
                val nc = doorC + nb[0]; val nr = doorR + nb[1]
                if (nc in 0 until MC && nr in 0 until MR && map[nr * MC + nc] == 0) {
                    val x0 = nc.toFloat() + 0.15f; val z0 = nr.toFloat() + 0.15f
                    quad3(x0, 0.02f, z0, x0 + 0.7f, 0.02f, z0, x0 + 0.7f, 0.02f, z0 + 0.7f, x0, 0.02f, z0 + 0.7f,
                        0f, 1f, 0f, 0.15f, 0.7f, 0.3f)
                    break
                }
            }
        }
        if (!hasKey) keyBox()
    }

    // corner minimap drawn in NDC space (second pass, identity matrices)
    private val mx0 = 0.36f; private val mx1 = 0.96f; private val my0 = 0.60f; private val my1 = 0.96f
    private fun mmx(x: Float) = mx0 + x / 12f * (mx1 - mx0)
    private fun mmy(z: Float) = my1 - z / 12f * (my1 - my0)
    private fun mv2(x: Float, y: Float, r: Float, g: Float, b: Float) {
        posArr[nV * 3] = x; posArr[nV * 3 + 1] = y; posArr[nV * 3 + 2] = 0f
        colArr[nV * 4] = r; colArr[nV * 4 + 1] = g; colArr[nV * 4 + 2] = b; colArr[nV * 4 + 3] = 1f
        nV++
    }
    private fun mtri(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float) {
        mv2(x0, y0, r, g, b); mv2(x1, y1, r, g, b); mv2(x2, y2, r, g, b)
    }
    private fun mquad(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float,
                      r: Float, g: Float, b: Float) {
        mtri(x0, y0, x1, y1, x2, y2, r, g, b)
        mtri(x0, y0, x2, y2, x3, y3, r, g, b)
    }

    private fun drawMinimap() {
        mquad(mx0 - 0.015f, my0 - 0.015f, mx1 + 0.015f, my0 - 0.015f, mx1 + 0.015f, my1 + 0.015f,
            mx0 - 0.015f, my1 + 0.015f, 0.05f, 0.05f, 0.08f)
        for (r in 0 until MR) for (c in 0 until MC) {
            val v = map[r * MC + c]
            if (v == 0) continue
            val x0 = mmx(c.toFloat()); val x1 = mmx(c + 1f)
            val yTop = mmy(r.toFloat()); val yBot = mmy(r + 1f)
            when (v) {
                1 -> mquad(x0, yTop, x1, yTop, x1, yBot, x0, yBot, 0.45f, 0.42f, 0.40f)
                3 -> mquad(x0, yTop, x1, yTop, x1, yBot, x0, yBot, 0.16f, 0.60f, 0.68f)
                2 -> {
                    if (!opened) mquad(x0, yTop, x1, yTop, x1, yBot, x0, yBot, 0.80f, 0.25f, 0.25f)
                    else mquad(x0, yTop, x1, yTop, x1, yBot, x0, yBot, 0.25f, 0.85f, 0.40f)
                }
            }
        }
        if (!hasKey) {
            val kx = mmx(keyC + 0.5f); val ky = mmy(keyR + 0.5f)
            val sx = 0.35f / 12f * (mx1 - mx0); val sy = 0.35f / 12f * (my1 - my0)
            mquad(kx - sx, ky - sy, kx + sx, ky - sy, kx + sx, ky + sy, kx - sx, ky + sy, 0.95f, 0.80f, 0.20f)
        }
        val pxm = mmx(px); val pzm = mmy(pz)
        val sx = 0.22f / 12f * (mx1 - mx0); val sy = 0.22f / 12f * (my1 - my0)
        mquad(pxm - sx, pzm - sy, pxm + sx, pzm - sy, pxm + sx, pzm + sy, pxm - sx, pzm + sy, 0.95f, 0.95f, 0.98f)
        val fx = sin(yaw); val fz = -cos(yaw)
        val tipX = mmx(px + fx * 1.1f); val tipY = mmy(pz + fz * 1.1f)
        val b1x = mmx(px - fz * 0.4f); val b1y = mmy(pz + fx * 0.4f)
        val b2x = mmx(px + fz * 0.4f); val b2y = mmy(pz - fx * 0.4f)
        mtri(tipX, tipY, b1x, b1y, b2x, b2y, 0.40f, 0.90f, 1.00f)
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
        GLES20.glClearColor(0.05f, 0.06f, 0.10f, 1f)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec3 P;attribute vec4 C;uniform mat4 MV;uniform mat4 PR;varying vec4 vc;void main(){vc=C;gl_Position=PR*MV*vec4(P,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        if (inMenu) {
            parseMap()
            px = startC + 0.5f; pz = startR + 0.5f
        }
        Log.i(TAG, "started seed=$seed drill=$drill mode=$drillMode level=$level")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        viewW = w.toFloat(); viewH = h.toFloat()
        pr = persp(1.15f, viewW / viewH, 0.1f, 40f)
    }

    private fun render() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        nV = 0
        drawWorld3D()
        nVMain = nV
        drawMinimap()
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
        val mv = lookAt(px, EYE, pz, px + fx, EYE, pz + fz)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, mv, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nVMain)
        // minimap pass: NDC space, no depth
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, ident, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, ident, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, nVMain, nV - nVMain)
        var hud = "Room $level/$maxLevel   ${mapNames[level - 1]}" +
            "\n${if (opened) "Door open" else if (hasKey) "Key found • Go to red door" else "Find the brass key"}"
        if (level == 1 && t < 7f && !drill) hud += "\nleft thumb walks, right thumb turns"
        pushHud?.invoke(hud)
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
        while (acc >= fixed && n < 6) { stepFixed(fixed); acc -= fixed; n++ }
        if (n == 6) acc = 0f
        render()
    }
}
