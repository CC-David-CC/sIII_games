package com.ksu.phonegames.garden_defense

import com.ksu.phonegames.core.Session
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.hypot

/**
 * 21 Garden Defense: spend a water budget on sprinklers beside a winding path.
 * Fast short-range spray or slower long-range spray. Beetles follow one shared
 * waypoint list; sprinklers have range, cooldown and a fixed targeting rule
 * (furthest-along beetle in range); beetle sprites come from a shared atlas and
 * are batched, capped at 12 per wave.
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

    // two trail layouts; waves 1-2 wind through trail A, waves 3-4 use the
    // parallel-lane trail B where the long spray can cover two lanes at once
    private val pathA = listOf(
        floatArrayOf(-1.0f, -1.5f), floatArrayOf(0.5f, -1.5f),
        floatArrayOf(0.5f, -0.6f), floatArrayOf(-0.6f, -0.6f),
        floatArrayOf(-0.6f, 0.3f), floatArrayOf(0.7f, 0.3f),
        floatArrayOf(0.7f, 1.0f), floatArrayOf(0.7f, 1.45f),
    )
    private val pathB = listOf(
        floatArrayOf(-1.0f, 1.45f), floatArrayOf(0.8f, 1.45f),
        floatArrayOf(0.8f, 0.6f), floatArrayOf(-0.8f, 0.6f),
        floatArrayOf(-0.8f, -0.2f), floatArrayOf(0.6f, -0.2f),
        floatArrayOf(0.6f, -1.0f), floatArrayOf(-0.5f, -1.0f),
    )
    private var path = pathA
    private val segCum = FloatArray(8)
    private var totalLen = 0f

    private fun setPath(p: List<FloatArray>) {
        path = p
        var acc = 0f
        for (i in 1 until p.size) {
            acc += hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1])
            segCum[i] = acc
        }
        totalLen = acc
    }

    init { setPath(pathA) }

    // kinds: 0 regular, 1 quick (fast + fragile), 2 tank (slow + durable)
    private class Beetle(val kind: Int, var hp: Int, val speed: Float) {
        var dist = 0f
        var alive = true
        val seen = BooleanArray(8)
    }
    private fun kindHp(k: Int) = when (k) { 1 -> 1; 2 -> 5; else -> 2 }
    private fun kindSpeed(k: Int) = when (k) { 1 -> 0.60f; 2 -> 0.22f; else -> 0.35f }
    private fun kindName(k: Int) = when (k) { 1 -> "quick"; 2 -> "tank"; else -> "regular" }

    private class Sprinkler(val x: Float, val y: Float, val fast: Boolean) {
        var cd = 0f
        var sprayT = 0f
        var tx = 0f
        var ty = 0f
    }

    private class WaveSpec(val label: String, val comp: List<Pair<Int, Int>>, val interval: Float)
    private val WAVES = listOf(
        WaveSpec("6 regular", listOf(0 to 6), 0.9f),
        WaveSpec("5 regular + 4 quick", listOf(0 to 5, 1 to 4), 0.8f),
        WaveSpec("4 regular + 4 tank", listOf(0 to 4, 2 to 4), 0.9f),
        WaveSpec("5 regular + 4 quick + 3 tank", listOf(0 to 5, 1 to 4, 2 to 3), 0.7f),
    )
    private var spawnQueue = listOf<Int>()
    private var queueI = 0
    private val maxBeetles = 12
    private val beetles = mutableListOf<Beetle>()
    private val sprinklers = mutableListOf<Sprinkler>()
    private var wave = 0
    private var waveT = 0f
    private var spawned = 0
    private var spawnT = 0f
    private var water = 20
    private var vault = 3
    private var done = false
    private enum class State { MENU, BUILD, PLAY, END }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = (state == State.PLAY || state == State.BUILD) && !paused
    override val isPaused: Boolean get() = (state == State.PLAY || state == State.BUILD) && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var won = false
    private var selFast = true
    private var holdX = 0f
    private var holdY = 0f
    private var holding = false
    var autoMode = false
    class PlanStep(val waveIdx: Int, val x: Float, val y: Float, val fast: Boolean)
    var plan: List<PlanStep> = emptyList()
    private val planDone = mutableSetOf<Int>()
    private var buildT = 0f

    private fun posAt(dist: Float): Pair<Float, Float> {
        var d = dist.coerceIn(0f, totalLen)
        for (i in 1 until path.size) {
            if (d <= segCum[i] || i == path.size - 1) {
                val a = path[i - 1]; val b = path[i]
                val sl = segCum[i] - segCum[i - 1]
                val f = if (sl < 1e-4f) 0f else (d - segCum[i - 1]) / sl
                return Pair(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
            }
        }
        return Pair(path.last()[0], path.last()[1])
    }

    fun selectFast() { selFast = true; Log.i(TAG, "selected: fast spray (range 0.45, cooldown 0.5, cost 10)"); pushHud() }
    fun selectLong() { selFast = false; Log.i(TAG, "selected: long spray (range 0.85, cooldown 1.2, cost 15)"); pushHud() }

    private fun cost() = if (selFast) 10 else 15
    private fun range() = if (selFast) 0.45f else 0.85f

    fun startGame() {
        restart()
        state = State.BUILD
        buildT = 0f
        applyPlanForWave()
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame: build phase before wave 1 - ${WAVES[0].label}")
        pushHud()
    }

    /** WAVE! button: leave the build phase and start spawning. */
    fun startWaveNow() {
        if (state != State.BUILD) {
            Log.i(TAG, "WAVE! ignored: not in build phase")
            return
        }
        startWave()
    }

    private fun startWave() {
        val spec = WAVES[wave]
        spawnQueue = buildQueue(spec)
        queueI = 0
        spawnT = 0f
        state = State.PLAY
        Log.i(TAG, "wave ${wave + 1}/4 start: ${spec.label} (interval ${spec.interval}s, trail ${if (path === pathA) "A" else "B"})")
        pushHud()
    }

    /** Round-robin interleave so beetle kinds alternate along the trail. */
    private fun buildQueue(spec: WaveSpec): List<Int> {
        val left = spec.comp.map { it.second }.toMutableList()
        val kinds = spec.comp.map { it.first }
        val q = mutableListOf<Int>()
        var guard = 0
        while (left.sum() > 0 && guard++ < 64) {
            for (ki in kinds.indices) {
                if (left[ki] > 0) { left[ki]--; q.add(kinds[ki]) }
            }
        }
        return q
    }

    /** Scripted build-phase placements for the current wave (drill/verification). */
    private fun applyPlanForWave() {
        plan.forEachIndexed { i, st ->
            if (st.waveIdx != wave || planDone.contains(i)) return@forEachIndexed
            planDone.add(i)
            selFast = st.fast
            placeSprinkler(st.x, st.y)
            Log.i(TAG, "plan: wave ${st.waveIdx + 1} build placement ${if (st.fast) "fast" else "long"} at (%.2f,%.2f)".format(st.x, st.y))
        }
        selFast = true
    }

    private fun endGame(win: Boolean) {
        done = true
        state = State.END
        pushEnd?.invoke(if (win) "GARDEN DEFENDED!\n\nall 4 waves cleared\nvault $vault/3 left\n\nTAP TO PLAY AGAIN"
            else "GARDEN LOST\n\nbeetles broke the vault\n\nTAP TO RETRY")
        Log.i(TAG, if (win) "garden defended" else "garden lost")
    }

    override fun togglePause() {
        if (state != State.PLAY && state != State.BUILD) return
        holding = false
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

    fun holdAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.END -> { startGame(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
            State.BUILD -> Unit // fall through: hold/release places during build
        }
        if (done) return
        holding = true
        holdX = gx; holdY = gy
    }

    fun cancelHold() { holding = false }

    fun release() {
        if (!holding) return
        holding = false
        if (done) return
        if ((state != State.PLAY && state != State.BUILD) || paused) return
        placeSprinkler(holdX, holdY)
    }

    private fun pathDist(px: Float, py: Float): Float {
        var best = 99f
        for (i in 1 until path.size) {
            val a = path[i - 1]; val b = path[i]
            val dx = b[0] - a[0]; val dy = b[1] - a[1]
            val l2 = dx * dx + dy * dy
            var t = ((px - a[0]) * dx + (py - a[1]) * dy) / l2
            t = t.coerceIn(0f, 1f)
            best = minOf(best, hypot(px - (a[0] + dx * t), py - (a[1] + dy * t)))
        }
        return best
    }

    private fun placeSprinkler(px: Float, py: Float) {
        if (water < cost()) {
            Log.i(TAG, "not enough water for placement (have $water, need ${cost()})")
            return
        }
        if (pathDist(px, py) < 0.18f) {
            Log.i(TAG, "placement refused: too close to the path")
            return
        }
        for (s in sprinklers) {
            if (hypot(s.x - px, s.y - py) < 0.3f) {
                Log.i(TAG, "placement refused: overlaps another sprinkler")
                return
            }
        }
        water -= cost()
        sprinklers.add(Sprinkler(px, py, selFast))
        Log.i(TAG, "placed ${if (selFast) "fast" else "long"} sprinkler at (%.2f,%.2f) water=%d".format(px, py, water))
        pushHud()
    }

    private fun update(dt: Float) {
        if (done || paused) return
        if (state == State.BUILD) {
            buildT += dt
            if (autoMode && buildT >= 2.5f) {
                Log.i(TAG, "auto: starting wave ${wave + 1} after build preview")
                startWave()
            }
            return
        }
        if (state != State.PLAY) return
        waveT += dt
        // spawn from the interleaved queue
        if (queueI < spawnQueue.size && beetles.size < maxBeetles) {
            spawnT -= dt
            if (spawnT <= 0f) {
                spawnT = WAVES[wave].interval
                val kind = spawnQueue[queueI++]
                beetles.add(Beetle(kind, kindHp(kind), kindSpeed(kind)))
                spawned++
                Log.i(TAG, "wave ${wave + 1}: ${kindName(kind)} beetle $spawned/${spawnQueue.size} entered the trail")
            }
        }
        // beetles follow the shared waypoints at their own kind speed
        for (b in beetles) {
            if (!b.alive) continue
            b.dist += b.speed * dt
            if (b.dist >= totalLen) {
                b.alive = false
                vault--
                Log.i(TAG, "beetle reached vault - vault point lost (vault=$vault)")
                if (vault <= 0) {
                    endGame(false)
                }
                pushHud()
            }
        }
        beetles.removeAll { !it.alive }
        // sprinklers: range, cooldown, furthest-along targeting
        for ((si, s) in sprinklers.withIndex()) {
            val rng = if (s.fast) 0.45f else 0.85f
            val cdMax = if (s.fast) 0.5f else 1.2f
            s.cd -= dt
            if (s.sprayT > 0f) s.sprayT -= dt
            var target: Beetle? = null
            var bestDist = -1f
            for (b in beetles) {
                if (!b.alive) continue
                val (bx, by) = posAt(b.dist)
                val d = hypot(bx - s.x, by - s.y)
                if (d <= rng) {
                    if (!b.seen[si]) {
                        b.seen[si] = true
                        Log.i(TAG, "beetle entered range of sprinkler $si")
                    }
                    if (b.dist > bestDist) { bestDist = b.dist; target = b }
                } else if (b.seen[si] && d > rng + 0.05f) {
                    b.seen[si] = false
                    Log.i(TAG, "beetle left range of sprinkler $si")
                }
            }
            if (target != null && s.cd <= 0f) {
                s.cd = cdMax
                s.sprayT = 0.12f
                val (bx, by) = posAt(target.dist)
                s.tx = bx; s.ty = by
                target.hp--
                Log.i(TAG, "spray: ${if (s.fast) "fast" else "long"} sprinkler $si hits beetle at dist=%.2f (interval %.1fs)".format(hypot(bx - s.x, by - s.y), cdMax))
                if (target.hp <= 0) {
                    target.alive = false
                    Log.i(TAG, "beetle defeated at dist=%.2f".format(target.dist))
                }
            }
        }
        // wave progression: clear -> build phase previewing the next wave
        if (queueI >= spawnQueue.size && beetles.isEmpty() && wave < WAVES.size) {
            wave++
            spawned = 0
            water += WAVE_REWARD
            if (wave >= WAVES.size) {
                won = true
                endGame(true)
            } else {
                if (wave == 2) {
                    setPath(pathB)
                    Log.i(TAG, "garden changes: beetles switch to trail B (parallel lanes)")
                }
                state = State.BUILD
                buildT = 0f
                applyPlanForWave()
                Log.i(TAG, "wave $wave cleared - earned $WAVE_REWARD water (water=$water); build phase before wave ${wave + 1}: ${WAVES[wave].label}")
            }
            pushHud()
        }
    }

    fun restart() {
        beetles.clear(); sprinklers.clear()
        setPath(pathA)
        wave = 0; spawned = 0; spawnT = 0f; waveT = 0f
        spawnQueue = emptyList(); queueI = 0
        water = 25; vault = 3; done = false; won = false
        buildT = 0f
        planDone.clear()
        Log.i(TAG, "restart: water=25 vault=3 trail A; waves: " + WAVES.joinToString(" | ") { it.label })
        pushHud()
    }

    private fun pushHud() {
        onHud(when {
            done -> if (won) "Garden defended! - tap to restart" else "Garden lost - tap to restart"
            state == State.BUILD -> "BUILD - water $water  vault $vault\n" +
                "next wave ${wave + 1}/4: ${WAVES[wave].label}\n" +
                (if (wave == 2) "new trail: parallel lanes - long spray covers two\n" else "") +
                "${if (selFast) "Fast" else "Long"} selected • Tap WAVE to start"
            else -> "Water $water  Vault $vault  Wave ${wave + 1}/4  ${if (selFast) "fast" else "long"} selected"
        })
    }

    /** Shared sprite atlas: beetle cell used for every beetle (batched quads). */
    private fun buildAtlas(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawRect(0f, 0f, 5f, 5f, p)
        p.color = Color.rgb(90, 30, 30)
        c.drawOval(16f, 20f, 48f, 44f, p)
        p.color = Color.rgb(40, 20, 20)
        c.drawRect(10f, 26f, 18f, 30f, p)
        c.drawRect(46f, 26f, 54f, 30f, p)
        c.drawRect(10f, 36f, 18f, 40f, p)
        c.drawRect(46f, 36f, 54f, 40f, p)
        p.color = Color.WHITE
        c.drawCircle(26f, 28f, 3f, p)
        c.drawCircle(38f, 28f, 3f, p)
        return bmp
    }

    private var lastNanos = 0L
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
    private var atlasTex = 0

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.16f, 0.24f, 0.14f, 1f)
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
        val px = IntArray(64 * 64)
        bmp.getPixels(px, 0, 64, 0, 0, 64, 64)
        val rgba = ByteArray(px.size * 4)
        for (i in px.indices) {
            val col = px[i]
            rgba[i * 4] = ((col shr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((col shr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (col and 0xFF).toByte()
            rgba[i * 4 + 3] = ((col shr 24) and 0xFF).toByte()
        }
        bmp.recycle()
        val texBuf = ByteBuffer.allocateDirect(rgba.size).order(ByteOrder.nativeOrder())
        texBuf.put(rgba); texBuf.position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 64, 64,
            0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, texBuf)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glUniform1i(uTex, 0)
        Log.i(TAG, "targeting rule: furthest-along beetle in range; beetle sprite cap $maxBeetles/wave")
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
        update(dt)
        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float, a: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            uvV.add(0.03f); uvV.add(0.03f)
            colV.add(r); colV.add(g); colV.add(b); colV.add(a)
        }
    }

    private fun seg(cx0: Float, cy0: Float, cx1: Float, cy1: Float, hw: Float,
                    r: Float, g: Float, b: Float, a: Float) {
        val dx = cx1 - cx0
        val dy = cy1 - cy0
        val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        val px = -dy / len * hw
        val py = dx / len * hw
        val xs = floatArrayOf(cx0 - px, cx1 - px, cx1 + px, cx0 - px, cx1 + px, cx0 + px)
        val ys = floatArrayOf(cy0 - py, cy1 - py, cy1 + py, cy0 - py, cy1 + py, cy0 + py)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            uvV.add(0.03f); uvV.add(0.03f)
            colV.add(r); colV.add(g); colV.add(b); colV.add(a)
        }
    }

    private fun sprite(cx: Float, cy: Float, size: Float, u0: Float, v0: Float, u1: Float, v1: Float) {
        val xs = floatArrayOf(cx - size, cx + size, cx + size, cx - size, cx + size, cx - size)
        val ys = floatArrayOf(cy + size, cy + size, cy - size, cy + size, cy - size, cy - size)
        val us = floatArrayOf(u0, u1, u1, u0, u1, u0)
        val vs = floatArrayOf(v0, v0, v1, v0, v1, v1)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            uvV.add(us[i]); uvV.add(vs[i])
            colV.add(1f); colV.add(1f); colV.add(1f); colV.add(1f)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear(); colV.clear()
        // winding path
        for (i in 1 until path.size) {
            seg(path[i - 1][0], path[i - 1][1], path[i][0], path[i][1], 0.09f, 0.55f, 0.42f, 0.28f, 1f)
        }
        // vault
        val v = path.last()
        quad(v[0], v[1], 0.14f, 0.12f, 0.7f, 0.7f, 0.75f, 1f)
        // range preview of the selected type before purchase
        if (holding && !done) {
            val rng = range()
            val n = 24
            for (i in 0 until n) {
                val a0 = Math.PI.toFloat() * 2f * i / n
                val a1 = Math.PI.toFloat() * 2f * (i + 1) / n
                val x0 = holdX + rng * kotlin.math.cos(a0)
                val y0 = holdY + rng * kotlin.math.sin(a0)
                val x1 = holdX + rng * kotlin.math.cos(a1)
                val y1 = holdY + rng * kotlin.math.sin(a1)
                posV.add(holdX); posV.add(holdY)
                posV.add(x0); posV.add(y0)
                posV.add(x1); posV.add(y1)
                uvV.add(0.03f); uvV.add(0.03f); uvV.add(0.03f); uvV.add(0.03f); uvV.add(0.03f); uvV.add(0.03f)
                for (k in 0 until 3) { colV.add(0.4f); colV.add(0.7f); colV.add(1f); colV.add(0.18f) }
            }
        }
        // sprinklers
        for (s in sprinklers) {
            quad(s.x, s.y, 0.07f, 0.07f, 0.3f, 0.6f, 0.9f, 1f)
            if (s.sprayT > 0f) seg(s.x, s.y, s.tx, s.ty, 0.02f, 0.6f, 0.85f, 1f, 0.8f)
        }
        // beetles: batched atlas sprites; quick = small + yellow ring,
        // tank = large + violet ring so the kinds read at a glance
        for (b in beetles) {
            if (!b.alive) continue
            val (bx, by) = posAt(b.dist)
            when (b.kind) {
                1 -> quad(bx, by, 0.09f, 0.09f, 0.95f, 0.85f, 0.2f, 0.55f)
                2 -> quad(bx, by, 0.13f, 0.13f, 0.7f, 0.35f, 0.9f, 0.55f)
            }
            val sz = when (b.kind) { 1 -> 0.06f; 2 -> 0.11f; else -> 0.08f }
            sprite(bx, by, sz, 0.15f, 0.15f, 0.85f, 0.85f)
        }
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

    fun resetClock() { lastNanos = 0L }

    companion object {
        const val TAG = "GardenDef"
        val MENU_TEXT = "GARDEN DEFENSE\n\n" +
            "hold and release to place a\n" +
            "sprinkler beside the trail\n" +
            "fast spray or long spray\n" +
            "build phase before each wave\n" +
            "previews what is coming\n" +
            "4 waves, 2 trails, 3 beetle kinds\n\n" +
            "TAP TO START"
        const val WAVE_REWARD = 20
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
