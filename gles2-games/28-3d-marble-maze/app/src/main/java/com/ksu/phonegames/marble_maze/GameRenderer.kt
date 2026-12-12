package com.ksu.phonegames.marble_maze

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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "MarbleMaze"
        val MENU_TEXT = "3D MARBLE MAZE\n\n" +
            "hold the phone comfortably\n" +
            "to set neutral, then tilt\n" +
            "3 mazes: gentle steering,\n" +
            "  a narrow S-turn, and a fork\n" +
            "  with a risky shortcut\n" +
            "tap any time to re-set neutral\n\n" +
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
    private val maxLevel = 3
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    private var falls = 0
    var seed = 1
    var drill = false
    var drillMode = "physics"
    var routeMode = "safe"
    var forceLevel = 0
    var tiltOverride: FloatArray? = null
    private var hudMsg = ""
    private var hudMsgT = 0f

    // board coords x,z in -5..5; marble radius 0.3 (collision plane unchanged)
    private var mx = 0f
    private var mz = 0f
    private var vx = 0f
    private var vz = 0f
    private var nx = 0f
    private var ny = 0f
    private var sx = 0f
    private var sz = 0f
    private var calib = false
    private var rawLogged = false
    private var t = 0f
    private var acc = 0f
    private var lastN = 0L
    private var drillPhase = 0
    private var wallLogged = false
    private var holeLogged = false
    private var exitLogged = false

    // per-level authored geometry
    private val outerWalls = arrayOf(
        floatArrayOf(0f, -4.7f, 5f, 0.2f),
        floatArrayOf(0f, 4.7f, 5f, 0.2f),
        floatArrayOf(-4.7f, 0f, 0.2f, 5f),
        floatArrayOf(4.7f, 0f, 0.2f, 5f)
    )
    private var walls: Array<FloatArray> = outerWalls
    private val holes = ArrayList<FloatArray>()
    private var holeR = 0.55f
    private var exitX = 0f
    private var exitZ = 4f
    private var startX = 0f
    private var startZ = 0f
    private var routeName = "gentle steering"
    private var wps: Array<FloatArray> = emptyArray()
    private var wpI = 0

    fun sensor(ax: Float, ay: Float) {
        if (!rawLogged) {
            rawLogged = true
            Log.i(TAG, "sensor raw a=($ax,$ay)")
        }
        synchronized(this) {
            if (!calib) {
                nx = ax; ny = ay; calib = true
                sx = 0f; sz = 0f
                Log.i(TAG, "neutral captured n=($nx,$ny) marble rests here")
            }
            val raw = floatArrayOf(-(ax - nx), -(ay - ny))
            sx += (raw[0] - sx) * 0.15f
            sz += (raw[1] - sz) * 0.15f
        }
    }

    private fun tilt(): FloatArray {
        tiltOverride?.let { return it }
        return floatArrayOf(sx, sz)
    }

    private fun step(dt: Float) {
        if (paused) return
        if (menu && !drill) return
        t += dt
        if (hudMsgT > 0f) hudMsgT -= dt
        if (drill) drillTick()
        val tl = tilt()
        // tilt right -> move +x; tilt forward (top away) -> move +z
        vx += tl[0] * 6f * dt
        vz += tl[1] * 6f * dt
        vx *= 0.985f; vz *= 0.985f
        mx += vx * dt; mz += vz * dt
        for (w in walls) {
            val dx = mx - w[0]
            val dz = mz - w[1]
            val ex = w[2] + 0.3f
            val ez = w[3] + 0.3f
            if (abs(dx) < ex && abs(dz) < ez) {
                val ox = ex - abs(dx)
                val oz = ez - abs(dz)
                if (ox < oz) {
                    mx += if (dx > 0) ox else -ox
                    if ((dx > 0 && vx < 0) || (dx < 0 && vx > 0)) {
                        vx = -vx * 0.4f
                        if (abs(vx) < 1.5f) {
                            vx = 0f
                            if (!wallLogged) { wallLogged = true; Log.i(TAG, "stop against wall x=%.2f z=%.2f".format(mx, mz)) }
                        }
                    }
                } else {
                    mz += if (dz > 0) oz else -oz
                    if ((dz > 0 && vz < 0) || (dz < 0 && vz > 0)) vz = -vz * 0.4f
                }
            }
        }
        for (hl in holes) {
            val d = sqrt((mx - hl[0]) * (mx - hl[0]) + (mz - hl[1]) * (mz - hl[1]))
            if (d < 0.8f) Log.i(TAG, "near hole d=%.2f mx=%.2f mz=%.2f".format(d, mx, mz))
            if (d < holeR - 0.15f) {
                mx = startX; mz = startZ; vx = 0f; vz = 0f
                falls++
                if (falls >= 3) {
                    endKind = 2
                    Log.i(TAG, "3 falls - game over level=$level")
                    pushEnd?.invoke("GAME OVER\n3 falls into holes level=$level\n\nTAP TO RETRY LEVEL $level")
                } else if (!holeLogged) { holeLogged = true; Log.i(TAG, "fell in hole - reset to start (falls=$falls)") }
                else Log.i(TAG, "fell in hole again - reset (falls=$falls)")
            }
        }
        if (!exitLogged && abs(mx - exitX) < 0.5f && abs(mz - exitZ) < 0.5f) {
            exitLogged = true
            endKind = 1
            campaignDone = level >= maxLevel
            Log.i(TAG, "EXIT reached at (%.1f,%.1f) level=%d route='%s' falls=%d".format(exitX, exitZ, level, routeName, falls))
            pushEnd?.invoke(if (campaignDone)
                "MAZE MASTER!\n\nall $maxLevel mazes solved\n\nTAP FOR MENU"
                else "LEVEL $level COMPLETE!\nmarble reached the green pad\n\nTAP FOR LEVEL ${level + 1}")
        }
    }

    private var nextS = 0f
    private fun drillTick() {
        if (menu) { startGame(); return }
        if (endKind != 0) { tiltOverride = null; return }
        if (drillMode == "route") { routeTick(); return }
        if (t >= nextS) {
            nextS += 0.5f
            Log.i(TAG, "drill pos t=%.1f x=%.2f z=%.2f vx=%.2f vz=%.2f tilt=(%.2f,%.2f)".format(t, mx, mz, vx, vz, tilt()[0], tilt()[1]))
        }
        when (drillPhase) {
            0 -> if (t >= 1.0f) {
                drillPhase = 1; tiltOverride = floatArrayOf(-0.6f, 0f)
                mx = startX; mz = startZ; vx = 0f; vz = 0f
                wallLogged = false; holeLogged = false; exitLogged = false
            }
            1 -> if (t >= 3.5f) {
                Log.i(TAG, "drill: wall check x=%.2f vx=%.2f".format(mx, vx))
                drillPhase = 2; tiltOverride = floatArrayOf(0.6f, 0f)
            }
            2 -> if (t >= 7.5f) {
                drillPhase = 3; tiltOverride = floatArrayOf(0f, 0.6f)
                mx = startX; mz = startZ; vx = 0f; vz = 0f
                exitLogged = false
            }
            3 -> if (t >= 10.5f) {
                drillPhase = 4
                Log.i(TAG, "drill end: x=%.2f z=%.2f wall=%s hole=%s exit=%s".format(mx, mz, wallLogged, holeLogged, exitLogged))
            }
        }
    }

    // Waypoint autopilot: proves each authored route is physically drivable
    // on the phone (axis direction, stopping distance, collisions, holes).
    private fun routeTick() {
        if (wpI >= wps.size) { tiltOverride = floatArrayOf(0f, 0f); return }
        val wp = wps[wpI]
        val dx = wp[0] - mx
        val dz = wp[1] - mz
        if (dx * dx + dz * dz < 0.36f) {
            wpI++
            Log.i(TAG, "route wp $wpI/${wps.size} reached at (%.2f,%.2f)".format(mx, mz))
        } else {
            val dvx = (dx * 1.6f).coerceIn(-1.4f, 1.4f)
            val dvz = (dz * 1.6f).coerceIn(-1.4f, 1.4f)
            tiltOverride = floatArrayOf(
                ((dvx - vx) * 0.9f).coerceIn(-0.55f, 0.55f),
                ((dvz - vz) * 0.9f).coerceIn(-0.55f, 0.55f))
        }
    }

    private fun resetMaze() {
        mx = 0f; mz = 0f; vx = 0f; vz = 0f
        falls = 0
        exitLogged = false; holeLogged = false; wallLogged = false
        wpI = 0
        holes.clear()
        when (level) {
            1 -> {
                routeName = "gentle steering"
                holeR = 0.55f
                walls = outerWalls + arrayOf(floatArrayOf(0f, 1.5f, 1.5f, 0.5f))
                holes.add(floatArrayOf(-2.5f, 2.0f))
                exitX = 0f; exitZ = 4f
                startX = 0f; startZ = 0f
                wps = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(2.6f, 0.8f),
                    floatArrayOf(2.6f, 3.0f), floatArrayOf(0.5f, 3.8f), floatArrayOf(0f, 4f))
            }
            2 -> {
                routeName = "narrow S-turn"
                holeR = 0.6f
                walls = outerWalls + arrayOf(
                    floatArrayOf(-1.2f, -1.5f, 2.6f, 0.3f),
                    floatArrayOf(1.2f, 1.0f, 2.6f, 0.3f))
                holes.add(floatArrayOf(3.1f, -0.3f))
                holes.add(floatArrayOf(-3.2f, 2.4f))
                exitX = 0f; exitZ = 4f
                startX = 0f; startZ = -4f
                wps = arrayOf(floatArrayOf(0f, -4f), floatArrayOf(2.6f, -2.6f),
                    floatArrayOf(2.6f, -0.6f), floatArrayOf(0f, 0f), floatArrayOf(-2.6f, 0.3f),
                    floatArrayOf(-2.6f, 1.9f), floatArrayOf(-1.0f, 3.2f), floatArrayOf(0f, 4f))
            }
            else -> {
                routeName = "fork + risky shortcut"
                holeR = 0.6f
                walls = outerWalls + arrayOf(
                    floatArrayOf(0f, -1.6f, 0.3f, 1.6f),
                    floatArrayOf(2.7f, -0.8f, 0.2f, 2.6f),
                    floatArrayOf(4.3f, -0.8f, 0.2f, 2.6f))
                holes.add(floatArrayOf(1.8f, 0.0f))
                holes.add(floatArrayOf(4.2f, 2.6f))
                exitX = 0f; exitZ = 4f
                startX = -3.5f; startZ = -4f
                wps = if (routeMode == "short")
                    arrayOf(floatArrayOf(-3.5f, -4f), floatArrayOf(1.5f, -4f), floatArrayOf(3.5f, -3.9f),
                        floatArrayOf(3.5f, -1f), floatArrayOf(3.5f, 1f), floatArrayOf(3.5f, 2.4f),
                        floatArrayOf(1.5f, 3.4f), floatArrayOf(0f, 4f))
                else
                    arrayOf(floatArrayOf(-3.5f, -4f), floatArrayOf(-3.5f, -0.5f),
                        floatArrayOf(-2.6f, 2.2f), floatArrayOf(0f, 4f))
            }
        }
        mx = startX; mz = startZ
        Log.i(TAG, "resetMaze level=$level route='$routeName' mode=$routeMode holes=${holes.size} holeR=$holeR walls=${walls.size} start=(%.1f,%.1f)".format(startX, startZ))
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxLevel) else 1
        pushEnd?.invoke(null)
        resetMaze()
        Log.i(TAG, "startGame level=$level")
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
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    fun touch(px: Float, py: Float) {
        synchronized(this) {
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
                resetMaze()
                return
            }
            calib = false
            hudMsg = "NEUTRAL RESET"; hudMsgT = 1.5f
            Log.i(TAG, "tap: recalibrate neutral on next sensor event")
        }
    }

    // ---- 3D depth-tested board scene: raised wall boxes + marble sphere ----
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

    private fun shade(nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float): Float {
        val lam = max(0f, nr * lightDir[0] + ng * lightDir[1] + nb * lightDir[2])
        return 0.35f + 0.65f * lam
    }

    private fun v3(x: Float, y: Float, z: Float, nr: Float, ng: Float, nb: Float, r: Float, g: Float, b: Float) {
        val s = shade(nr, ng, nb, r, g, b)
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

    // raised wall box: top + four sides, y 0..0.55
    private fun wallBox(w: FloatArray) {
        val cx = w[0]; val cz = w[1]; val hx = w[2]; val hz = w[3]
        val h = 0.55f
        val r = 0.60f; val g = 0.65f; val b = 0.72f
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

    // unit sphere (lat/long) for the marble, translated per frame
    private val sph = ArrayList<Float>()
    private fun buildSphere() {
        val lat = 9; val lon = 12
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
        val rad = 0.3f
        val r = 0.93f; val g = 0.47f; val b = 0.16f
        var i = 0
        while (i < sph.size) {
            val nxr = sph[i]; val nyr = sph[i + 1]; val nzr = sph[i + 2]
            val lam = max(0f, nxr * lightDir[0] + nyr * lightDir[1] + nzr * lightDir[2])
            val s = 0.30f + 0.75f * lam
            posArr[nV * 3] = mx + rad * nxr; posArr[nV * 3 + 1] = rad + rad * nyr; posArr[nV * 3 + 2] = mz + rad * nzr
            colArr[nV * 4] = min(1f, r * s); colArr[nV * 4 + 1] = min(1f, g * s); colArr[nV * 4 + 2] = min(1f, b * s); colArr[nV * 4 + 3] = 1f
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

    private fun compile(t: Int, src: String): Int {
        val sh = GLES20.glCreateShader(t)
        GLES20.glShaderSource(sh, src)
        GLES20.glCompileShader(sh)
        return sh
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.05f, 0.09f, 1f)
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
        Log.i(TAG, "started seed=$seed drill=$drill mode=$drillMode level=$level")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { GLES20.glViewport(0, 0, w, h) }

    private fun hudText(): String {
        val msg = if (hudMsgT > 0f) "  |  $hudMsg" else ""
        return "Maze $level/$maxLevel   $routeName\nFalls $falls   ${if (calib) "Tap to recalibrate" else "Hold still"}$msg"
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
        // board plane (collision plane stays at y=0)
        quad3(-5f, 0f, -5f, -5f, 0f, 5f, 5f, 0f, 5f, 5f, 0f, -5f, 0f, 1f, 0f, 0.30f, 0.22f, 0.14f)
        for (hl in holes) disc3(hl[0], hl[1], 0.015f, holeR + 0.04f, 0.10f, 0.08f, 0.08f)
        for (hl in holes) disc3(hl[0], hl[1], 0.02f, holeR, 0.01f, 0.01f, 0.02f)
        disc3(exitX, exitZ, 0.015f, 0.55f, 0.10f, 0.55f, 0.18f)
        disc3(exitX, exitZ, 0.02f, 0.3f, 0.35f, 0.9f, 0.35f)
        for (w in walls) wallBox(w)
        drawMarble()
        GLES20.glUseProgram(prog)
        posB.clear(); posB.put(posArr, 0, nV * 3); posB.position(0); posB.limit(nV * 3)
        colB.clear(); colB.put(colArr, 0, nV * 4); colB.position(0); colB.limit(nV * 4)
        val pLoc = GLES20.glGetAttribLocation(prog, "P")
        val cLoc = GLES20.glGetAttribLocation(prog, "C")
        GLES20.glEnableVertexAttribArray(pLoc)
        GLES20.glVertexAttribPointer(pLoc, 3, GLES20.GL_FLOAT, false, 0, posB)
        GLES20.glEnableVertexAttribArray(cLoc)
        GLES20.glVertexAttribPointer(cLoc, 4, GLES20.GL_FLOAT, false, 0, colB)
        val pr = persp(1.19f, 720f / 1280f, 0.5f, 60f)
        val mv = lookAt(0f, 10.5f, -9.5f, 0f, 0f, 0.5f)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "PR"), 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "MV"), 1, false, mv, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, nV)
        pushHud?.invoke(hudText())
    }
}
