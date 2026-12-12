package com.ksu.phonegames.top_down_space_shooter

import com.ksu.phonegames.core.Session
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 14 Top-Down Space Shooter: drag the ship along the lower edge (held slightly
 * above the fingertip); it fires on its own. Clear three drone formations, each
 * with a different movement pattern, with three lives. Ships, drones and bullets
 * share one runtime sprite atlas and are submitted as a single batch of quads;
 * bullets come from bounded pools released on hit or offscreen.
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec2 vUv;
        attribute vec4 vColor;
        varying vec2 vUvVar;
        varying vec4 vColorVar;
        void main() {
            vUvVar = vUv;
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform sampler2D uTex;
        varying vec2 vUvVar;
        varying vec4 vColorVar;
        void main() {
            gl_FragColor = texture2D(uTex, vUvVar) * vColorVar;
        }
    """.trimIndent()

    private val H = 1280f / 720f
    private val bandLo = -H + 0.25f
    private val bandHi = -H + 0.85f

    private class PBullet { var active = false; var x = 0f; var y = 0f }
    private class EBullet {
        var active = false; var x = 0f; var y = 0f
        var vx = 0f; var vy = 0f
    }
    private class Drone {
        var spawned = false; var alive = false
        var x = 0f; var y = 0f; var phase = 0f; var vx = 0f
        var nextFire = 0f
        var nextAim = 0f
        var flashT = 0f
        var trackV = 0f
        var posLogT = 0f
    }

    private val pBullets = Array(16) { PBullet() }
    private val eBullets = Array(24) { EBullet() }
    private val drones = Array(5) { Drone() }

    private var wave = 1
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
    var drillOver = false
    var drillMode = false
    var noFire = false

    fun debugWave(w: Int) {
        drillMode = true
        state = State.PLAY
        pushEnd?.invoke(null)
        startWave(w.coerceIn(1, 3))
    }

    fun debugShip(x: Float) {
        drillMode = true
        shipX = x.coerceIn(-0.9f, 0.9f)
        Log.i(TAG, "drill: ship parked at x=%.2f".format(shipX))
    }
    private var waveT = 0f
    private var fireT = 0f
    private var time = 0f
    private var invuln = 0f
    private var shipX = 0f
    private var shipY = -H + 0.5f

    private fun startGame() {
        restart()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
    }

    private fun endGame(win: Boolean) {
        done = true
        state = State.END
        pushEnd?.invoke(if (win) "ALL WAVES CLEARED!\n\n3 waves, $lives lives left\n\nTAP TO PLAY AGAIN"
            else "GAME OVER\n\nwave $wave/3\n\nTAP TO PLAY AGAIN")
        Log.i(TAG, if (win) "all waves cleared" else "game over wave=$wave lives=$lives")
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

    fun dragAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.END -> { startGame(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (done) return
        shipX = gx.coerceIn(-0.9f, 0.9f)
        // keep the ship slightly above the fingertip so shots stay visible
        shipY = (gy + 0.18f).coerceIn(bandLo, bandHi)
    }

    fun tapUp() {
        if (done) restart()
    }

    fun resetClock() { lastNanos = 0L }

    private fun spawnStraight(d: Drone) {
        for (b in eBullets) if (!b.active) {
            b.active = true; b.x = d.x; b.y = d.y - 0.1f; b.vx = 0f; b.vy = -1.05f
            Log.i(TAG, "straight shot drone ${drones.indexOf(d) + 1}")
            return
        }
    }

    private fun fireAimed(d: Drone) {
        for (b in eBullets) if (!b.active) {
            b.active = true; b.x = d.x; b.y = d.y - 0.1f
            val dx = shipX - d.x; val dy = shipY - d.y
            val len = maxOf(0.001f, sqrt(dx * dx + dy * dy))
            b.vx = dx / len * 0.95f; b.vy = dy / len * 0.95f
            Log.i(TAG, "aimed shot from (%.2f,%.2f) v=(%.2f,%.2f) at ship".format(d.x, d.y, b.vx, b.vy))
            return
        }
    }

    /** Runtime sprite atlas: ship | drone | player bullet | enemy bullet. */
    private fun buildAtlas(): Bitmap {
        val bmp = Bitmap.createBitmap(256, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // ship: yellow nose triangle
        p.color = Color.rgb(250, 200, 60)
        c.drawPath(android.graphics.Path().apply {
            moveTo(32f, 6f); lineTo(56f, 56f); lineTo(8f, 56f); close()
        }, p)
        p.color = Color.rgb(25, 51, 96)
        c.drawOval(26f, 26f, 38f, 46f, p)
        p.color = Color.rgb(90, 225, 255)
        c.drawRect(25f, 54f, 39f, 63f, p)
        // drone: red body with green wings
        p.color = Color.rgb(220, 60, 60)
        c.drawOval(72f, 7f, 120f, 57f, p)
        p.color = Color.rgb(80, 200, 90)
        c.drawRect(64f, 28f, 76f, 40f, p)
        c.drawRect(116f, 28f, 128f, 40f, p)
        p.color = Color.rgb(30, 15, 44)
        c.drawRect(82f, 25f, 110f, 37f, p)
        // Use enough of each atlas cell to keep projectiles legible on the S III.
        p.color = Color.WHITE
        c.drawRect(140f, 5f, 180f, 59f, p)
        // enemy bullet: orange blob
        p.color = Color.rgb(250, 140, 40)
        c.drawCircle(224f, 32f, 28f, p)
        p.color = Color.YELLOW
        c.drawCircle(224f, 32f, 12f, p)
        return bmp
    }

    private var formPhase = 0

    private fun startWave(w: Int) {
        wave = w
        waveT = 0f
        formPhase = 0
        for (b in pBullets) b.active = false
        for (b in eBullets) b.active = false
        for (d in drones) { d.spawned = false; d.alive = false; d.flashT = 0f; d.posLogT = 0f }
        val pat = when (w) {
            1 -> "trackers chase your x, contact hurts"
            2 -> "flash warns, then aimed shots"
            else -> "V wedge / wide line / column every 4s"
        }
        Log.i(TAG, "wave $w start: 5 drones, pattern=$pat")
        pushHud()
    }

    private fun formName(p: Int) = when (p) {
        0 -> "V wedge"
        1 -> "wide line"
        else -> "column stack"
    }

    /** Formation slot for drone i in phase p (world units). */
    private fun formSlotX(p: Int, i: Int) = when (p) {
        0 -> -0.6f + 0.3f * i
        1 -> -0.8f + 0.4f * i
        else -> 0f
    }

    private fun formSlotY(p: Int, i: Int) =
        1.30f - 0.05f * waveT + when (p) {
            0 -> 0.28f * abs(i - 2)
            1 -> 0f
            else -> -0.32f * i
        }

    fun restart() {
        val pb0 = pBullets.count { it.active }
        val eb0 = eBullets.count { it.active }
        for (b in pBullets) b.active = false
        for (b in eBullets) b.active = false
        lives = 3
        won = false
        done = false
        invuln = 0f
        shipX = 0f; shipY = -H + 0.5f
        startWave(1)
        Log.i(TAG, "restart: cleared $pb0 player / $eb0 enemy shots -> playfield clear")
        pushHud()
    }

    private fun pushHud() {
        val alive = drones.count { it.alive }
        onHud(if (done) {
            if (won) "ALL WAVES CLEARED - tap to restart" else "GAME OVER - tap to restart"
        } else "Lives: $lives  Wave: $wave  Drones: $alive")
    }

    private fun physics(dt: Float) {
        if (done || paused || state != State.PLAY) return
        time += dt
        waveT += dt
        if (invuln > 0) invuln -= dt
        // scheduled drone entry
        val gap = when (wave) { 1 -> 0.5f; 2 -> 0.6f; else -> 0.35f }
        for (i in 0 until drones.size) {
            val d = drones[i]
            if (!d.spawned && waveT >= 0.6f + gap * i) {
                d.spawned = true; d.alive = true
                d.phase = i * 1.3f
                d.flashT = 0f
                d.x = (-0.6f + 0.3f * i).coerceIn(-0.85f, 0.85f)
                when (wave) {
                    1 -> {
                        d.y = 1.25f
                        // safe first example: the first two trackers close slowly
                        d.trackV = if (i == 0) 0.45f else if (i == 1) 0.8f else 1.3f
                    }
                    2 -> {
                        d.y = 1.45f
                        d.nextAim = waveT + 2.0f + 0.9f * i
                    }
                    else -> {
                        d.x = formSlotX(0, i); d.y = formSlotY(0, i)
                    }
                }
                d.vx = 0f
                d.nextFire = waveT + 2.6f + 0.8f * i
                Log.i(TAG, "wave $wave drone ${i + 1} entered")
                pushHud()
            }
        }
        // auto-fire
        fireT -= dt
        if (!noFire && fireT <= 0f) {
            fireT = 0.4f
            for (b in pBullets) if (!b.active) {
                b.active = true; b.x = shipX; b.y = shipY + 0.12f; break
            }
        }
        // player bullets: move, release offscreen, hit drones
        for (b in pBullets) {
            if (!b.active) continue
            b.y += 2.2f * dt
            if (b.y > H + 0.2f) { b.active = false; continue }
            for (d in drones) {
                if (!d.alive) continue
                if (abs(b.x - d.x) < 0.11f && abs(b.y - d.y) < 0.09f) {
                    b.active = false
                    d.alive = false
                    val alive = drones.count { it.alive }
                    Log.i(TAG, "shot removed drone (wave $wave, alive left=$alive)")
                    pushHud()
                    break
                }
            }
        }
        // drone movement per wave pattern + fire
        for (d in drones) {
            if (!d.alive) continue
            val idx = drones.indexOf(d)
            when (wave) {
                1 -> {
                    // chase the ship's x at a capped speed; steady descent
                    val dx = shipX - d.x
                    val step = d.trackV * dt
                    d.x += if (abs(dx) <= step) dx else if (dx > 0) step else -step
                    d.y -= 0.25f * dt
                    d.posLogT -= dt
                    if (d.posLogT <= 0f) {
                        d.posLogT = 1.0f
                        Log.i(TAG, "wave 1 tracker ${idx + 1} closing dx=%.2f (ship %.2f drone %.2f)"
                            .format(shipX - d.x, shipX, d.x))
                    }
                }
                2 -> {
                    d.y -= 0.10f * dt
                    d.x = (-0.6f + 0.3f * idx +
                        0.25f * sin(2.5f * waveT + d.phase)).coerceIn(-0.85f, 0.85f)
                    if (d.flashT > 0f) {
                        d.flashT -= dt
                        if (d.flashT <= 0f) fireAimed(d)
                    } else if (waveT >= d.nextAim) {
                        d.flashT = 0.5f
                        d.nextAim = waveT + 2.4f
                        Log.i(TAG, "telegraph flash drone ${idx + 1} (wave 2)")
                    }
                }
                else -> {
                    // formations shift every 4s; drones lerp between slots
                    val ph = (waveT / 4f).toInt().coerceAtMost(2)
                    if (ph != formPhase) {
                        formPhase = ph
                        Log.i(TAG, "wave 3 formation -> ${formName(ph)}")
                    }
                    val k = minOf(1f, 2.5f * dt)
                    d.x += (formSlotX(ph, idx) - d.x) * k
                    d.y += (formSlotY(ph, idx) - d.y) * k
                    if (waveT >= d.nextFire && idx % 2 == 1) {
                        d.nextFire = waveT + 2.6f
                        spawnStraight(d)
                    }
                }
            }
            if (d.y < -H - 0.2f) {
                d.alive = false
                Log.i(TAG, "drone escaped bottom (wave $wave)")
                continue
            }
        }
        // enemy bullets: move, release offscreen, hit ship
        for (b in eBullets) {
            if (!b.active) continue
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.y < -H - 0.2f || abs(b.x) > 1.2f) { b.active = false; continue }
            if (invuln <= 0f &&
                abs(b.x - shipX) < 0.10f && abs(b.y - shipY) < 0.13f) {
                b.active = false
                lives--
                invuln = 1.2f
                Log.i(TAG, "ship hit - lives left=$lives")
                pushHud()
                if (lives <= 0) {
                    endGame(false)
                }
            }
        }
        // tracking drones hurt on contact
        if (invuln <= 0f) {
            for (d in drones) if (d.alive &&
                abs(d.x - shipX) < 0.12f && abs(d.y - shipY) < 0.12f) {
                d.alive = false
                lives--
                invuln = 1.2f
                Log.i(TAG, "drone collided with ship - lives left=$lives (wave $wave)")
                pushHud()
                if (lives <= 0) endGame(false)
                break
            }
        }
        // wave ends when every scheduled drone has appeared and been cleared
        if (drones.all { it.spawned } && drones.none { it.alive }) {
            if (wave >= 3) {
                won = true
                endGame(true)
            } else {
                Log.i(TAG, "wave $wave cleared")
                startWave(wave + 1)
            }
        }
        if (drillOver && !done && waveT >= 4.0f) {
            endGame(false)
        }
    }

    private var lastNanos = 0L
    private val STEP = 1f / 120f
    private var acc = 0f

    private var program = 0
    private var uMvp = 0
    private var uTex = 0
    private var aPos = 0
    private var aUv = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var uvBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(4000)
    private val uvV = ArrayList<Float>(4000)
    private val colV = ArrayList<Float>(6000)

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.03f, 0.08f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aUv = GLES20.glGetAttribLocation(program, "vUv")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glEnableVertexAttribArray(aCol)
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        atlasTex = tex[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTex)
        val bmp = buildAtlas()
        val px = IntArray(256 * 64)
        bmp.getPixels(px, 0, 256, 0, 0, 256, 64)
        val rgba = ByteArray(px.size * 4)
        for (i in px.indices) {
            val c = px[i]
            rgba[i * 4] = ((c shr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((c shr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (c and 0xFF).toByte()
            rgba[i * 4 + 3] = ((c shr 24) and 0xFF).toByte()
        }
        bmp.recycle()
        val texBuf = ByteBuffer.allocateDirect(rgba.size).order(ByteOrder.nativeOrder())
        texBuf.put(rgba); texBuf.position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 256, 64,
            0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, texBuf)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glUniform1i(uTex, 0)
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

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, cell: Int, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
        val u0 = cell * 0.25f
        val u1 = u0 + 0.25f
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy + hh, cy + hh, cy - hh, cy + hh, cy - hh, cy - hh)
        val us = floatArrayOf(u0, u1, u1, u0, u1, u0)
        val vs = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            uvV.add(us[i]); uvV.add(vs[i])
            colV.add(r); colV.add(g); colV.add(b); colV.add(1f)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear(); colV.clear()
        for (d in drones) if (d.alive) {
            if (d.flashT > 0f) {
                // telegraph: swollen tinted body + blinking warning dot above
                val pulse = 1.25f + 0.15f * sin(d.flashT * 30f)
                quad(d.x, d.y, 0.09f * pulse, 0.07f * pulse, 1, 1.5f, 0.6f, 0.5f)
                if ((d.flashT * 10f).toInt() % 2 == 0) quad(d.x, d.y + 0.16f, 0.035f, 0.035f, 3)
            } else quad(d.x, d.y, 0.09f, 0.07f, 1)
        }
        for (b in pBullets) if (b.active) quad(b.x, b.y, 0.02f, 0.07f, 2)
        for (b in eBullets) if (b.active) quad(b.x, b.y, 0.04f, 0.04f, 3)
        val blink = invuln > 0f && ((time * 10f).toInt() % 2 == 0)
        if (!blink) quad(shipX, shipY, 0.09f, 0.09f, 0)
        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val uv = FloatArray(uvV.size); for (i in uv.indices) uv[i] = uvV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        if (posBuffer == null || posBuffer!!.capacity() < pos.size) {
            posBuffer = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            uvBuffer = ByteBuffer.allocateDirect(uv.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val pb = posBuffer!!; val ub = uvBuffer!!; val cb = colBuffer!!
        pb.clear(); pb.put(pos); pb.position(0)
        ub.clear(); ub.put(uv); ub.position(0)
        cb.clear(); cb.put(col); cb.position(0)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTex)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, ub)
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 0, cb)
        // all sprite quads submitted together in one draw call
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, posV.size / 2)
    }

    private var atlasTex = 0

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
        const val TAG = "Shooter"
        val MENU_TEXT = "TOP-DOWN SPACE SHOOTER\n\n" +
            "drag along the bottom to steer\n" +
            "the ship fires automatically\n" +
            "wave 1: drones chase you\n" +
            "wave 2: flash = aimed shot\n" +
            "wave 3: formations shift\n" +
            "3 lives\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
