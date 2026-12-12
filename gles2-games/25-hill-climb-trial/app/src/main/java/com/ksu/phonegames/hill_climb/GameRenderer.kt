package com.ksu.phonegames.hill_climb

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

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "HillClimb"
        val MENU_TEXT = "HILL CLIMB TRIAL\n\n" +
            "three routes:\n" +
            "rolling practice - gentle rollers\n" +
            "crest school - ease off before the crest\n" +
            "sprint landing - jump, land upright\n" +
            "hold = throttle, release = brake\n" +
            "best time saved per route\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
        const val DX = 0.5f
        const val NPTS = 241
        const val FINISH = 116f
        // three authored routes instead of one shape scaled six ways
        val ROUTES = arrayOf("rolling practice", "crest school", "sprint landing")
        val COURSES = listOf(
            // gentle rollers: slow driving finishes this one
            floatArrayOf(0f,0f, 8f,0f, 16f,1.1f, 26f,0.2f, 36f,1.3f, 46f,0.3f,
                56f,1.4f, 66f,0.4f, 76f,1.3f, 86f,0.5f, 96f,1.2f, 106f,0.6f, 116f,0.9f, 120f,0.9f),
            // long climb into a sharp crest then a steep drop: ease off or flip
            floatArrayOf(0f,0f, 10f,0f, 30f,3.2f, 50f,6.2f, 62f,7f, 66f,6.8f,
                74f,3.8f, 84f,1f, 96f,0.6f, 108f,1.2f, 116f,1.5f, 120f,1.5f),
            // flat sprint into a kicker and a flat landing: rotation control matters
            floatArrayOf(0f,0f, 20f,0f, 40f,0.4f, 58f,0.7f, 66f,1.6f, 70f,1.5f,
                74f,0.4f, 80f,0f, 100f,0f, 116f,0.2f, 120f,0.2f),
        )
    }

    var pushHud: ((String) -> Unit)? = null
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    private var menu = true
    private var paused = false
    private var campaignDone = false
    private val maxLevel = 3
    var forceLevel = 0
    var autoMode: String? = null
    private var repT = 0f
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    private var endKind = 0
    var seed = 1
    var drill = false
    var ctx: Context? = null

    private val h = FloatArray(NPTS)
    private var x = 2f
    private var y = 0f
    private var ang = 0f
    private var vx = 0f
    private var vy = 0f
    private var onGround = true
    private var throttle = false
    private var brake = false
    private var runTime = 0f
    private var best = 999f
    private var active = true
    private var airT = 0f
    private var acc = 0f
    private var simT = 0f
    private var drillRestarted = 0
    private var nextSample = 0f
    private var drillClock = 0f

    private fun buildTerrain() {
        val pts = COURSES[(level - 1).coerceIn(0, COURSES.size - 1)]
        for (i in 0 until NPTS) {
            val wx = i * DX
            var hi = 0
            while (hi < pts.size - 2 && pts[hi + 2] < wx) hi += 2
            val t = ((wx - pts[hi]) / (pts[hi + 2] - pts[hi])).coerceIn(0f, 1f)
            h[i] = pts[hi + 1] + (pts[hi + 3] - pts[hi + 1]) * t
        }
        for (pass in 0 until 3) {
            val c = h.copyOf()
            for (i in 1 until NPTS - 1) h[i] = (c[i - 1] + c[i] * 2f + c[i + 1]) * 0.25f
        }
    }

    private fun groundY(wx: Float): Float {
        val f = (wx / DX).coerceIn(0f, (NPTS - 1).toFloat())
        val i = f.toInt()
        if (i >= NPTS - 1) return h[NPTS - 1]
        return h[i] + (h[i + 1] - h[i]) * (f - i)
    }

    private fun slopeAt(wx: Float): Float {
        val a = groundY((wx - 0.4f).coerceIn(0f, (NPTS - 1) * DX))
        val b = groundY((wx + 0.4f).coerceIn(0f, (NPTS - 1) * DX))
        return kotlin.math.atan2(b - a, 0.8f)
    }

    private fun resetPose() {
        x = 2f
        ang = slopeAt(x)
        y = groundY(x) + 0.42f
        vx = 0f; vy = 0f
        onGround = true
        airT = 0f
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel in 1..maxLevel) forceLevel else 1
        pushEnd?.invoke(null)
        restart("start")
        Log.i(TAG, "startGame route=${ROUTES[(level-1).coerceIn(0,2)]}")
    }

    override fun togglePause() {
        if (menu || endKind != 0) return
        throttle = false
        brake = true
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

    private fun step(dt: Float) {
        if (paused || menu) return
        if (!active) return
        val am = autoMode
        if (am != null) {
            if (am == "slow") {
                throttle = vx < 3f
                brake = vx > 7f
            } else {
                val air = !onGround
                throttle = if (air) ang > -0.6f else true
                brake = air && ang < -0.6f
            }
        }
        runTime += dt
        simT += dt
        val rl = wheel(-0.55f, -0.2f)
        val fl = wheel(0.55f, -0.2f)
        val rc = rl[1] - 0.22f <= groundY(rl[0])
        val fc = fl[1] - 0.22f <= groundY(fl[0])
        val contact = rc || fc
        if (contact) {
            if (airT > 0.1f) Log.i(TAG, "landed t=%.1f x=%.1f".format(simT, x))
            airT = 0f
            onGround = true
            val gy = groundY(x) + 0.42f
            if (y > gy + 0.05f) { /* falling into ground: snap */ }
            y = gy
            vy = 0f
            ang += (slopeAt(x) - ang) * 0.35f
            if (throttle) vx += 7f * dt * cos(ang)
            if (brake) vx = (vx - 9f * dt).coerceAtLeast(0f)
            vx *= 0.995f
            if (vx > 12f) vx = 12f
            if (vx < -3f) vx = -3f
        } else {
            onGround = false
            airT += dt
            if (airT > 0.1f && airT - dt <= 0.1f) Log.i(TAG, "airborne t=%.1f x=%.1f".format(simT, x))
            vy -= 14f * dt
            if (throttle) ang -= 1.4f * dt
            if (brake) ang += 1.4f * dt
        }
        x += vx * dt
        if (contact) y += vy * dt * 0f
        if (x < 1f) { x = 1f; if (vx < 0) vx = 0f }
        if (x > 119.5f) { x = 119.5f; if (vx > 0) vx = 0f }
        if (active && contact && abs(ang) > 1.5f) {
            active = false
            endKind = 2
            Log.i(TAG, "attempt over: roof at x=%.1f t=%.1f".format(x, runTime))
            pushEnd?.invoke("GAME OVER\nroof at x=${x.toInt()}m level=$level\n\nTAP TO RETRY LEVEL $level")
        }
        if (active && x >= FINISH && abs(ang) < 1.0f) {
            active = false
            val t = runTime
            val nb = t < best
            if (nb) {
                best = t
                ctx?.getSharedPreferences("hc", 0)?.edit()?.putFloat(bestKey(), t)?.apply()
            }
            val route = ROUTES[(level - 1).coerceIn(0, 2)]
            Log.i(TAG, "FINISH route=$route time=%.2f best=%.2f newrecord=%s".format(t, best, nb))
            endKind = 1
            campaignDone = autoMode == null && level >= maxLevel
            pushEnd?.invoke(if (campaignDone)
                "TRIAL COMPLETE!\n\nall $maxLevel routes\nbest per route in menu\n\nTAP FOR MENU"
                else "$route COMPLETE!\ntime=%.2fs route best=%.2fs\n\nTAP FOR LEVEL ${level + 1}".format(t, best))
        }
    }

    private fun wheel(lx: Float, ly: Float): FloatArray {
        val c = cos(ang); val s = sin(ang)
        return floatArrayOf(x + lx * c - ly * s, y + lx * s + ly * c)
    }

    fun touch(down: Boolean) {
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
        synchronized(this) {
            if (endKind != 0) {
                if (down) {
                    if (campaignDone) { showMenu(); return }
                    if (endKind == 1) level++
                    endKind = 0
                    pushEnd?.invoke(null)
                    restart("next level")
                }
                return
            }
            if (down && !active) { restart("tap"); return }
            throttle = down
            brake = !down
        }
    }

    private fun restart(why: String) {
        throttle = false
        brake = false
        buildTerrain()
        resetPose()
        runTime = 0f
        simT = 0f
        active = true
        repT = 0f
        best = ctx?.getSharedPreferences("hc", 0)?.getFloat(bestKey(), 999f) ?: 999f
        Log.i(TAG, "restart ($why): route='${ROUTES[(level - 1).coerceIn(0, 2)]}' best=%s".format(
            if (best > 998f) "none" else "%.2f".format(best)))
    }

    private fun bestKey() = "best_r$level"

    private fun drillTick() {
        if (drillRestarted == 0 && drillClock >= 6.4f) { drillRestarted = 1; restart("drill crawl end") }
        if (drillRestarted == 1 && drillClock >= 13f) { drillRestarted = 2; restart("drill speed end") }
        if (drillRestarted == 2 && drillClock >= 22f) { drillRestarted = 3; restart("ai run start") }
        if (drillRestarted >= 3) {
            val air = !onGround
            throttle = if (air) ang > -0.6f else true
            brake = air && ang < -0.6f
        } else {
            throttle = when {
                drillClock < 0.4f -> false
                drillClock < 6.4f -> ((drillClock * 2f).toInt() % 2) == 0
                drillClock < 7f -> false
                else -> true
            }
            brake = false
        }
        if (drillClock >= nextSample) {
            nextSample += 1f
            Log.i(TAG, "sample t=%.1f x=%.1f y=%.2f ang=%.2f slope=%.2f contact=%s spd=%.1f"
                .format(simT, x, y, ang, slopeAt(x), onGround, vx))
        }
    }

    private var prog = 0
    private lateinit var posB: FloatBuffer
    private lateinit var colB: FloatBuffer
    private val posArr = FloatArray(8000 * 2)
    private val colArr = FloatArray(8000 * 4)
    private var nV = 0
    private var camX = 0f

    private fun vx2(wx: Float, wy: Float, r: Float, g: Float, b: Float, a: Float) {
        posArr[nV * 2] = wx - camX; posArr[nV * 2 + 1] = wy - (y + 1f)
        colArr[nV * 4] = r; colArr[nV * 4 + 1] = g; colArr[nV * 4 + 2] = b; colArr[nV * 4 + 3] = a
        nV++
    }
    private fun tri(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, r: Float, g: Float, b: Float, a: Float) {
        vx2(ax, ay, r, g, b, a); vx2(bx, by, r, g, b, a); vx2(cx, cy, r, g, b, a)
    }
    private fun quad4(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float, r: Float, g: Float, b: Float, a: Float) {
        tri(ax, ay, bx, by, cx, cy, r, g, b, a); tri(ax, ay, cx, cy, dx, dy, r, g, b, a)
    }
    private fun disc(px: Float, py: Float, rad: Float, r: Float, g: Float, b: Float, a: Float) {
        var qx = px + rad; var qy = py
        for (i in 0 until 10) {
            val an = (i + 1) * 0.62831853f
            val nx = px + rad * cos(an).toFloat()
            val ny = py + rad * sin(an).toFloat()
            tri(px, py, qx, qy, nx, ny, r, g, b, a)
            qx = nx; qy = ny
        }
    }

    private fun compile(t: Int, src: String): Int {
        val s = GLES20.glCreateShader(t)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.05f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec2 P;attribute vec4 C;varying vec4 vc;void main(){vc=C;gl_Position=vec4(P.x*0.1,P.y*0.05625,0.0,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec4 vc;void main(){gl_FragColor=vc;}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        posB = ByteBuffer.allocateDirect(posArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        colB = ByteBuffer.allocateDirect(colArr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        if (inMenu) buildTerrain()
        if (inMenu) resetPose()
        best = ctx?.getSharedPreferences("hc", 0)?.getFloat("best", 999f) ?: 999f
        Log.i(TAG, "started seed=$seed drill=$drill best=%.2f".format(best))
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h2: Int) { GLES20.glViewport(0, 0, w, h2) }

    private fun drawTerrain() {
        val i0 = ((camX - 12f) / DX).toInt().coerceIn(0, NPTS - 2)
        val i1 = ((camX + 12f) / DX).toInt().coerceIn(0, NPTS - 1)
        for (i in i0 until i1) {
            val xa = i * DX; val xb = (i + 1) * DX
            val ha = h[i]; val hb = h[i + 1]
            tri(xa, ha, xb, hb, xa, -8f, 0.13f, 0.2f, 0.1f, 1f)
            tri(xb, hb, xb, -8f, xa, -8f, 0.13f, 0.2f, 0.1f, 1f)
            val mx = (xa + xb) * 0.5f; val my = (ha + hb) * 0.5f
            val an = kotlin.math.atan2(hb - ha, DX)
            val c = cos(an); val s = sin(an)
            val lx = DX * 0.5f + 0.05f; val ly = 0.05f
            quad4(mx - lx * c + ly * s, my - lx * s - ly * c,
                mx + lx * c + ly * s, my + lx * s - ly * c,
                mx + lx * c - ly * s, my + lx * s + ly * c,
                mx - lx * c - ly * s, my - lx * s + ly * c,
                0.35f, 0.5f, 0.25f, 1f)
        }
        val fy = groundY(FINISH)
        quad4(FINISH - 0.15f, fy, FINISH + 0.15f, fy, FINISH + 0.15f, fy + 4f, FINISH - 0.15f, fy + 4f, 0.9f, 0.9f, 0.9f, 1f)
    }

    private fun drawBuggy() {
        val c = cos(ang); val s = sin(ang)
        fun lp(ax: Float, ay: Float): FloatArray = floatArrayOf(x + ax * c - ay * s, y + ax * s + ay * c)
        val a = lp(-0.7f, -0.25f); val b = lp(0.7f, -0.25f); val cc = lp(0.7f, 0.25f); val d = lp(-0.7f, 0.25f)
        quad4(a[0], a[1], b[0], b[1], cc[0], cc[1], d[0], d[1], 0.8f, 0.3f, 0.1f, 1f)
        val e = lp(0.1f, 0.25f); val f2 = lp(0.6f, 0.55f); val g2 = lp(-0.3f, 0.55f)
        tri(e[0], e[1], f2[0], f2[1], g2[0], g2[1], 0.5f, 0.7f, 0.9f, 1f)
        val w1 = wheel(-0.55f, -0.2f); val w2 = wheel(0.55f, -0.2f)
        disc(w1[0], w1[1], 0.22f, 0.1f, 0.1f, 0.12f, 1f)
        disc(w2[0], w2[1], 0.22f, 0.1f, 0.1f, 0.12f, 1f)
    }

    private var lastN = 0L

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastN == 0L) lastN = now
        var dt = (now - lastN) / 1e9f
        lastN = now
        if (dt > 0.08f) dt = 0.08f
        acc += dt
        while (acc >= 1f / 60f) {
            step(1f / 60f)
            acc -= 1f / 60f
        }
        drillClock += dt
        if (drill) drillTick()
        if (autoMode == "fast" && endKind == 1) {
            // repeat the sprint run so landings can be verified back to back
            repT += dt
            if (repT >= 1.2f) {
                repT = 0f
                endKind = 0
                pushEnd?.invoke(null)
                restart("auto repeat")
            }
        }
        camX = x + 3.5f
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        nV = 0
        drawTerrain()
        drawBuggy()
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
        val st = if (active) "RUN" else if (x >= FINISH - 0.01f) "FINISH" else "ROOF"
        pushHud?.invoke("${ROUTES[(level - 1).coerceIn(0, 2)]}   %.1fs   Best %s\nSpeed %.1f   %s   Hold to drive"
            .format(runTime, if (best > 998f) "-" else "%.2f".format(best), vx, st))
    }
}
