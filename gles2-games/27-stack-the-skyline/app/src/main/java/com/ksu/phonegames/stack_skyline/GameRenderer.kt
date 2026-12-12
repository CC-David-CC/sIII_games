package com.ksu.phonegames.stack_skyline

import com.ksu.phonegames.core.Session
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin

class GameRenderer : GLSurfaceView.Renderer, Session {
    companion object {
        const val TAG = "StackSky"
        val MENU_TEXT = "STACK THE SKYLINE\n\n" +
            "tap to place the sliding floor\n" +
            "only the overlap survives\n" +
            "wide base, 8-12 floors a level\n" +
            "perfect drops flash, build a\n" +
            "streak; every 3 in a row gives\n" +
            "+0.30 width back\n" +
            "later levels sweep, breathe,\n" +
            "wobble - learn the pattern\n\n" +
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
    var drillMode = "perfect"
    var forceLevel = 0
    private var streak = 0
    private var flashT = 0f
    private var hudMsg = ""
    private var hudMsgT = 0f
    private var drillPhase = 0
    private var drillDrops = 0
    private val BASE = 4.5f

    // floor: cx,cz center; sx,sz size; y base
    private val fx = ArrayList<Float>()
    private val fz = ArrayList<Float>()
    private val fsx = ArrayList<Float>()
    private val fsz = ArrayList<Float>()
    private val fy = ArrayList<Float>()
    private var axis = 0 // 0 = x, 1 = z
    private var t = 0f
    private var over = false
    private var won = false
    private var acc = 0f
    private var lastN = 0L

    private fun totalFloors() = 7 + level // 8..12 including the base
    private fun patternName() = when (level) {
        1 -> "slow sine"; 2 -> "fast sine"; 3 -> "straight sweep"
        4 -> "breathing sine"; else -> "double wobble"
    }

    private fun reset() {
        fx.clear(); fz.clear(); fsx.clear(); fsz.clear(); fy.clear()
        fx.add(0f); fz.add(0f); fsx.add(BASE); fsz.add(BASE); fy.add(0f)
        axis = 0; t = 0f; over = false; won = false
        streak = 0; flashT = 0f; hudMsg = ""; hudMsgT = 0f
        drillPhase = 0; drillDrops = 0
        Log.i(TAG, "reset: base ${BASE}x$BASE floors=1 level=$level pattern='${patternName()}' total=${totalFloors()}")
    }

    // five distinct approach patterns so later levels are not the same
    // oscillation at the same speed (REVIEW: same timing everywhere)
    private fun curPos(): Float = when (level) {
        1 -> sin(t * 1.0f) * 4.0f
        2 -> sin(t * 1.5f) * 4.5f
        3 -> { // linear sweep: 4.5 u/s one way, teaches pure timing
            val x = t * 0.18f
            val f = x - kotlin.math.floor(x)
            (if (f < 0.5f) f * 4f - 1f else 3f - f * 4f) * 4.5f
        }
        4 -> sin(t * 1.3f) * 4.5f * (0.55f + 0.45f * sin(t * 0.5f))
        else -> sin(t * 1.6f) * 3.2f + sin(t * 0.7f) * 1.3f
    }
    private fun topY(): Float = fy[fy.size - 1] + 0.5f

    private fun nextSize(): FloatArray {
        val i = fx.size - 1
        return floatArrayOf(fsx[i], fsz[i])
    }

    private fun place() {
        if (over) { reset(); drillPhase = 0; return }
        val pos = curPos()
        val i = fx.size - 1
        val pc = if (axis == 0) fx[i] else fz[i]
        val ps = if (axis == 0) fsx[i] else fsz[i]
        val lo = kotlin.math.max(pc - ps / 2f, pos - ps / 2f)
        val hi = kotlin.math.min(pc + ps / 2f, pos + ps / 2f)
        val ov = hi - lo
        val n = fx.size
        if (ov <= 0f) {
            over = true
            endKind = 2
            val msg = "GAME OVER\nfloors stacked: $n\n\nTAP TO RETRY LEVEL $level"
            Log.i(TAG, "miss - run over floors=$n")
            pushEnd?.invoke(msg)
            return
        }
        val nc = (lo + hi) / 2f
        if (axis == 0) { fx.add(nc); fz.add(fz[i]); fsx.add(ov); fsz.add(fsz[i]) }
        else { fz.add(nc); fx.add(fx[i]); fsz.add(ov); fsx.add(fsx[i]) }
        fy.add(topY())
        val off = abs(pos - pc)
        when {
            off < 0.15f -> {
                streak++
                flashT = 0.6f
                hudMsg = "PERFECT x$streak"; hudMsgT = 1.2f
                Log.i(TAG, "PERFECT drop off=%.2f streak=%d".format(off, streak))
            }
            off < 0.40f -> {
                streak++
                hudMsg = "clean x$streak"; hudMsgT = 1.0f
                Log.i(TAG, "clean drop off=%.2f streak=%d".format(off, streak))
            }
            else -> {
                if (streak > 0) Log.i(TAG, "streak broken off=%.2f (was x%d)".format(off, streak))
                streak = 0
            }
        }
        // consecutive accurate drops buy a little width back so one early
        // mistake cannot compound through the whole tower (REVIEW)
        if (streak > 0 && streak % 3 == 0) {
            val j = fx.size - 1
            val gx = (BASE - fsx[j]).coerceAtMost(0.3f)
            val gz = (BASE - fsz[j]).coerceAtMost(0.3f)
            fsx[j] += gx; fsz[j] += gz
            flashT = 0.9f
            hudMsg = "RECOVERED +%.2f width".format(gx); hudMsgT = 1.6f
            Log.i(TAG, "RECOVER +%.2f width (streak x%d) size=(%.2f,%.2f)".format(gx, streak, fsx[j], fsz[j]))
        }
        Log.i(TAG, "place floor $n axis=${if (axis == 0) "x" else "z"} offset=%.2f overlap=%.2f size=(%.2f,%.2f)".format(pos, ov, fsx[fx.size - 1], fsz[fx.size - 1]))
        Log.i(TAG, "next floor starts w=%.2f on axis ${if (axis == 0) "z" else "x"} (carried %.2f on ${if (axis == 0) "z" else "x"})".format(if (axis == 0) fsz[fx.size - 1] else fsx[fx.size - 1], if (axis == 0) fsx[fx.size - 1] else fsz[fx.size - 1]))
        axis = 1 - axis
        if (n + 1 >= totalFloors()) {
            won = true
            endKind = 1
            campaignDone = level >= maxLevel
            Log.i(TAG, "WIN floors=${fx.size} level=$level")
            pushEnd?.invoke(if (campaignDone)
                "SKYLINE MASTER!\n\nall $maxLevel skylines built\n\nTAP FOR MENU"
                else "LEVEL $level COMPLETE!\nfloors stacked: 10\n\nTAP FOR LEVEL ${level + 1}")
        }
    }

    private fun startGame() {
        endKind = 0
        menu = false
        paused = false
        campaignDone = false
        level = if (forceLevel > 0) forceLevel.coerceIn(1, maxLevel) else 1
        pushEnd?.invoke(null)
        reset()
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
            // retry/next level always starts from a fresh base; the stale
            // stack must never absorb the next tap as a free placement
            reset()
            endKind = 0
            won = false
            pushEnd?.invoke(null)
            Log.i(TAG, "fresh attempt level=$level")
            return
        }
        place()
    }

    private fun step(dt: Float) {
        if (paused) return
        if (menu && !drill) return
        t += dt
        if (flashT > 0f) flashT -= dt
        if (hudMsgT > 0f) hudMsgT -= dt
    }

    // Self-driving probe: "imperfect" places two deliberately sloppy drops
    // (off ~0.28) then accurate ones, so the streak/recovery path can be
    // verified with imperfect timing (REVIEW test requirement).
    private fun drillTick() {
        if (over || won) return
        if (menu) { startGame(); return }
        val pos = curPos()
        val i = fx.size - 1
        val pc = if (axis == 0) fx[i] else fz[i]
        val off = abs(pos - pc)
        if (drillPhase == 0) {
            if (off > 1.5f) drillPhase = 1
            return
        }
        val target = if (drillMode == "imperfect" && drillDrops < 2) 0.28f else 0.02f
        if (abs(off - target) < 0.10f) {
            drillDrops++
            Log.i(TAG, "drill drop #$drillDrops mode=$drillMode target=%.2f off=%.2f".format(target, off))
            drillPhase = 0
            place()
        }
    }

    private fun ortho(l: Float, r: Float, b: Float, tp: Float, n: Float, f: Float): FloatArray =
        floatArrayOf(2f / (r - l), 0f, 0f, 0f, 0f, 2f / (tp - b), 0f, 0f, 0f, 0f, -2f / (f - n), 0f,
            -(r + l) / (r - l), -(tp + b) / (tp - b), -(f + n) / (f - n), 1f)

    private fun lookAt(ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float): FloatArray {
        var zx = ex - cx; var zy = ey - cy; var zz = ez - cz
        var d = kotlin.math.sqrt(zx * zx + zy * zy + zz * zz)
        zx /= d; zy /= d; zz /= d
        var xx = 0f * zz - 1f * 0f // up cross z
        var xy = 1f * 0f - 0f * zz
        var xz = 0f * 0f - 0f * zy
        // up=(0,1,0): x = up cross z = (1*zz-0*zy, 0*zx-0*zz, 0*zy-1*zx)
        xx = zz; xy = 0f; xz = -zx
        d = kotlin.math.sqrt(xx * xx + xy * xy + xz * xz)
        xx /= d; xy /= d; xz /= d
        val yx = zy * xz - zz * xy
        val yy = zz * xx - zx * xz
        val yz = zx * xy - zy * xx
        return floatArrayOf(xx, yx, zx, 0f, xy, yy, zy, 0f, xz, yz, zz, 0f,
            -(xx * ex + xy * ey + xz * ez), -(yx * ex + yy * ey + yz * ez), -(zx * ex + zy * ey + zz * ez), 1f)
    }

    private fun model(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float): FloatArray =
        floatArrayOf(sx, 0f, 0f, 0f, 0f, sy, 0f, 0f, 0f, 0f, sz, 0f, x, y, z, 1f)

    private val cubeV = floatArrayOf(
        -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f,
        -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
        0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
        0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, -0.5f,
        -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f
    )
    private val cubeT = floatArrayOf(
        1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f,
        0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f, 0.4f,
        0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f, 0.7f,
        0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f, 0.55f,
        0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f, 0.6f,
        0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f
    )
    private val cubeI = shortArrayOf(
        0, 1, 2, 0, 2, 3, 4, 6, 5, 4, 7, 6, 8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15, 16, 17, 18, 16, 18, 19, 20, 22, 21, 20, 23, 22
    )
    private val cols = arrayOf(
        floatArrayOf(0.9f, 0.5f, 0.3f), floatArrayOf(0.9f, 0.7f, 0.3f), floatArrayOf(0.6f, 0.8f, 0.3f),
        floatArrayOf(0.3f, 0.8f, 0.5f), floatArrayOf(0.3f, 0.7f, 0.9f), floatArrayOf(0.4f, 0.5f, 0.9f),
        floatArrayOf(0.7f, 0.4f, 0.9f), floatArrayOf(0.9f, 0.4f, 0.6f), floatArrayOf(0.9f, 0.6f, 0.5f),
        floatArrayOf(0.6f, 0.9f, 0.7f)
    )

    private var prog = 0
    private lateinit var vBuf: FloatBuffer
    private lateinit var tBuf: FloatBuffer
    private lateinit var iBuf: ShortBuffer
    private var uMV = 0
    private var uPR = 0
    private var uC = 0

    private fun compile(t: Int, src: String): Int {
        val s = GLES20.glCreateShader(t)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, cfg: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.04f, 0.08f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vp = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec3 P;attribute vec3 T;uniform mat4 MV;uniform mat4 PR;uniform vec3 C;varying vec3 vc;void main(){vc=C*T;gl_Position=PR*MV*vec4(P,1.0);}")
        val fp = compile(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec3 vc;void main(){gl_FragColor=vec4(vc,1.0);}")
        prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vp); GLES20.glAttachShader(prog, fp)
        GLES20.glLinkProgram(prog)
        vBuf = ByteBuffer.allocateDirect(cubeV.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(cubeV)
        tBuf = ByteBuffer.allocateDirect(cubeT.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        tBuf.put(cubeT)
        iBuf = ByteBuffer.allocateDirect(cubeI.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        iBuf.put(cubeI)
        iBuf.position(0)
        if (inMenu) reset()
        Log.i(TAG, "started seed=$seed drill=$drill")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { GLES20.glViewport(0, 0, w, h) }

    private fun drawBox(x: Float, y: Float, z: Float, sx: Float, sz: Float, c: FloatArray, pr: FloatArray, mv: FloatArray) {
        GLES20.glUniformMatrix4fv(uPR, 1, false, pr, 0)
        GLES20.glUniformMatrix4fv(uMV, 1, false, model(x, y, z, sx, 0.5f, sz), 0)
        GLES20.glUniform3f(uC, c[0], c[1], c[2])
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, cubeI.size, GLES20.GL_UNSIGNED_SHORT, iBuf)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        if (lastN == 0L) lastN = now
        var dt = (now - lastN) / 1e9f
        lastN = now
        if (dt > 0.08f) dt = 0.08f
        step(dt)
        if (drill && !paused) drillTick()
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(prog)
        val ty = topY() * 0.8f
        val hh = 4.2f * 1280f / 720f
        val pr2 = ortho(-4.2f, 4.2f, -hh, hh, 0.1f, 60f)
        val mv = lookAt(10f, ty + 8f, 10f, 0f, ty, 0f)
        val pLoc = GLES20.glGetAttribLocation(prog, "P")
        val tLoc = GLES20.glGetAttribLocation(prog, "T")
        uMV = GLES20.glGetUniformLocation(prog, "MV")
        uPR = GLES20.glGetUniformLocation(prog, "PR")
        uC = GLES20.glGetUniformLocation(prog, "C")
        GLES20.glEnableVertexAttribArray(pLoc)
        GLES20.glEnableVertexAttribArray(tLoc)
        vBuf.position(0)
        GLES20.glVertexAttribPointer(pLoc, 3, GLES20.GL_FLOAT, false, 0, vBuf)
        tBuf.position(0)
        GLES20.glVertexAttribPointer(tLoc, 3, GLES20.GL_FLOAT, false, 0, tBuf)
        val n = fx.size
        for (i in 0 until n) {
            val c = if (flashT > 0f && i == n - 1) floatArrayOf(1f, 0.85f, 0.25f) else cols[i % cols.size]
            drawBox(fx[i], fy[i] + 0.25f, fz[i], fsx[i], fsz[i], c, pr2, mv)
        }
        if (!over) {
            val i = n - 1
            val pos = curPos()
            if (axis == 0) drawBox(pos, topY() + 0.25f, fz[i], fsx[i], fsz[i], floatArrayOf(1f, 1f, 1f), pr2, mv)
            else drawBox(fx[i], topY() + 0.25f, pos, fsx[i], fsz[i], floatArrayOf(1f, 1f, 1f), pr2, mv)
        }
        val st = if (won) " WIN!" else if (over) " miss - tap to retry" else ""
        val msg = if (hudMsgT > 0f) "  |  $hudMsg" else ""
        pushHud?.invoke("Floor $n/${totalFloors()}   Streak ×$streak\n${patternName()}$st$msg")
    }
}
