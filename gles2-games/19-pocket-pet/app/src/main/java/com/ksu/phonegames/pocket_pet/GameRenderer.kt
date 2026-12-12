package com.ksu.phonegames.pocket_pet

import com.ksu.phonegames.core.Campaign
import com.ksu.phonegames.core.Session
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 19 Pocket Pet: care for a pet through one wake-to-sleep cycle. Hunger,
 * energy and the current activity live in the pet state; poses and expressions
 * are drawn from a runtime sprite sheet (waiting calm/hungry/tired, eating,
 * playing, resting, two frames each). Needs and activity are saved on leave
 * so returning picks up at the same recognizable moment.
 */
class GameRenderer(
    private val ctx: Context,
    private val onHud: (String) -> Unit,
) : GLSurfaceView.Renderer, Session {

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

    private enum class Act { WAITING, EATING, PLAYING, RESTING }

    private var hunger = 40f
    private var energy = 80f
    private var act = Act.WAITING
    private var actT = 0f
    private var t = 0f
    private var cycleDone = false
    private var doneEat = false
    private var donePlay = false
    private var restoredFresh = false
    private var hudMsg: String? = null
    private var hudMsgT = 0f
    private enum class State { MENU, PLAY, CYCLE_DONE }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private val campaign = Campaign(3)

    private fun poseRow(): Int = when (act) {
        Act.EATING -> 3
        Act.PLAYING -> 4
        Act.RESTING -> 5
        Act.WAITING -> when {
            hunger > 60f -> 1
            energy < 30f -> 2
            energy > 90f -> 4   // overexcited: bouncing pose shows the need
            else -> 0
        }
    }

    fun feed() {
        if (state != State.PLAY) return
        if (act == Act.RESTING) return
        act = Act.EATING
        actT = 0f
        doneEat = true
        hunger = (hunger - 30f).coerceAtLeast(0f)
        Log.i(TAG, "feed: hunger=%.0f activity=EATING".format(hunger))
        pushHud()
    }

    fun play() {
        if (!isPlaying) return
        if (act == Act.RESTING || act == Act.PLAYING) return
        if (energy <= 20f) {
            Log.i(TAG, "play refused: too tired (energy=%.0f)".format(energy))
            return
        }
        energy -= 18f
        act = Act.PLAYING
        actT = 0f
        donePlay = true
        Log.i(TAG, "play: energy=%.0f activity=PLAYING".format(energy))
        if (energy < 30f) Log.i(TAG, "pet looks tired (energy=%.0f)".format(energy))
        pushHud()
    }

    fun bed() {
        if (!isPlaying || act == Act.RESTING) return
        // a routine is not over just because someone tapped BED
        val need = ArrayList<String>()
        if (!doneEat) need.add("feed")
        if (!donePlay) need.add("play")
        if (campaign.level == 2 && hunger > 70f) need.add("still too hungry to rest")
        if (campaign.level == 3 && energy > 90f) need.add("too excited to rest - play first")
        if (need.isNotEmpty()) {
            hudMsg = "BED refused: ${need.joinToString(", ")}"
            hudMsgT = 0f
            Log.i(TAG, "bed refused before routine complete: ${need.joinToString(", ")} " +
                "(hunger=%.0f energy=%.0f act=%s)".format(hunger, energy, act.name))
            pushHud()
            return
        }
        hudMsg = null
        act = Act.RESTING
        actT = 0f
        Log.i(TAG, "put to bed: sleep animation starting (routine complete)")
        pushHud()
    }

    fun screenTap() {
        when (state) {
            State.MENU -> resumeOrStart()
            State.CYCLE_DONE -> if (campaign.campaignDone) showMenu() else nextCycle()
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
            }
        }
    }

    private fun startGame() {
        // keep the restored moment: activity and its elapsed time survive a
        // relaunch instead of being reset to waiting
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "startGame: activity=%s actT=%.1f (restored moment kept)"
            .format(act.name, actT))
    }

    private fun resetCycle() {
        when (campaign.level) {
            2 -> { hunger = 75f; energy = 70f }
            3 -> { hunger = 50f; energy = 95f }
            else -> { hunger = 40f; energy = 80f }
        }
        act = Act.WAITING
        actT = 0f
        doneEat = false
        donePlay = false
        cycleDone = false
        val routine = when (campaign.level) {
            2 -> "cycle 2 routine: help the hungry pet - feed before hunger peaks"
            3 -> "cycle 3 routine: settle the overexcited pet - play burns energy, then bed"
            else -> "cycle 1 routine: care for the pet - feed, play, then bed"
        }
        Log.i(TAG, routine)
        Log.i(TAG, "cycle ${campaign.level} start: hunger=%.0f energy=%.0f"
            .format(hunger, energy))
    }

    private fun resumeOrStart() {
        if (campaign.campaignDone || !restoredFresh) {
            campaign.reset()
            resetCycle()
        }
        restoredFresh = false
        startGame()
        Log.i(TAG, "resumeOrStart: level=${campaign.level} activity=%s actT=%.1f"
            .format(act.name, actT))
    }

    private fun nextCycle() {
        resetCycle()
        startGame()
        Log.i(TAG, "nextCycle ${campaign.level}/${campaign.maxLevel}")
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
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun update(dt: Float) {
        if (paused || state != State.PLAY) return
        val lastSecond = t.toInt()
        t += dt
        actT += dt
        if (lastSecond != t.toInt()) pushHud()
        if (hudMsg != null) {
            hudMsgT += dt
            if (hudMsgT >= 2.5f) { hudMsg = null; pushHud() }
        }
        if (act != Act.RESTING) hunger = (hunger + 1.5f * dt).coerceAtMost(100f)
        when (act) {
            Act.EATING -> if (actT >= 2.5f) { act = Act.WAITING; pushHud() }
            Act.PLAYING -> if (actT >= 2f) { act = Act.WAITING; pushHud() }
            Act.RESTING -> {
                energy = (energy + 6f * dt).coerceAtMost(100f)
                if (actT >= 12f && !cycleDone) {
                    cycleDone = true
                    act = Act.WAITING
                    state = State.CYCLE_DONE
                    pushEnd?.invoke(
                        if (campaign.advance())
                            campaign.levelOverlay("CYCLE COMPLETE!",
                                "pet fed, played and rested",
                                "TAP FOR CYCLE $campaign.level/${campaign.maxLevel}")
                        else campaign.doneOverlay("CAMPAIGN COMPLETE!",
                            "pet thrived through all ${campaign.maxLevel} cycles")
                    )
                    Log.i(TAG, "sleep animation complete - CYCLE COMPLETE (wake-to-sleep)")
                    pushHud()
                }
            }
            Act.WAITING -> {}
        }
    }

    fun saveNow() {
        ctx.getSharedPreferences("pet", Context.MODE_PRIVATE).edit()
            .putInt("cycle", campaign.level)
            .putBoolean("nextCycle", cycleDone)
            .putBoolean("finished", campaign.campaignDone)
            .putBoolean("fed", doneEat)
            .putBoolean("played", donePlay)
            .putInt("hunger", hunger.toInt())
            .putInt("energy", energy.toInt())
            .putString("act", act.name)
            .putFloat("actT", actT)
            .apply()
        Log.i(TAG, "saved on leave: hunger=%.0f energy=%.0f activity=%s actT=%.1f"
            .format(hunger, energy, act.name, actT))
    }

    fun restore() {
        val p = ctx.getSharedPreferences("pet", Context.MODE_PRIVATE)
        if (!p.contains("hunger")) {
            Log.i(TAG, "wake: hunger=40 energy=80 activity=WAITING (first cycle)")
            return
        }
        campaign.reset()
        if (p.getBoolean("finished", false)) {
            resetCycle()
            return
        }
        val cycle = p.getInt("cycle", 1).coerceIn(1, campaign.maxLevel)
        repeat(cycle - 1) { campaign.advance() }
        restoredFresh = true
        if (p.getBoolean("nextCycle", false)) {
            resetCycle()
            return
        }
        hunger = p.getInt("hunger", 40).toFloat()
        energy = p.getInt("energy", 80).toFloat()
        act = runCatching { Act.valueOf(p.getString("act", "WAITING")!!) }
            .getOrDefault(Act.WAITING)
        actT = p.getFloat("actT", 0f)
        doneEat = p.getBoolean("fed", act == Act.EATING || act == Act.RESTING)
        donePlay = p.getBoolean("played", act == Act.PLAYING || act == Act.RESTING)
        Log.i(TAG, "resume: hunger=%.0f energy=%.0f activity=%s actT=%.1f (same foreground moment)"
            .format(hunger, energy, act.name, actT))
        pushHud()
    }

    private fun pushHud() {
        val base = "Cycle ${campaign.level}/3   Hunger %.0f   Energy %.0f\n%s".format(hunger, energy, act.name.lowercase())
        onHud(hudMsg?.let { "$base\n$it" } ?: base)
    }

    /** Runtime sprite sheet: 6 rows (calm, hungry, tired, eat, play, rest) x 2 frames. */
    private fun buildSheet(): Bitmap {
        val bmp = Bitmap.createBitmap(192, 384, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun pet(cx: Float, cy: Float, row: Int, frame: Int) {
            // body
            p.color = Color.rgb(240, 160, 80)
            c.drawCircle(cx, cy + 8f, 22f, p)
            // ears
            c.drawCircle(cx - 14f, cy - 14f, 8f, p)
            c.drawCircle(cx + 14f, cy - 14f, 8f, p)
            val tired = row == 2
            val closed = row == 5 || (row == 0 && frame == 1)
            // eyes
            p.color = Color.BLACK
            if (closed) {
                p.strokeWidth = 3f
                c.drawLine(cx - 12f, cy, cx - 4f, cy, p)
                c.drawLine(cx + 4f, cy, cx + 12f, cy, p)
            } else {
                val r = if (tired) 2.5f else 4f
                c.drawCircle(cx - 8f, cy, r, p)
                c.drawCircle(cx + 8f, cy, r, p)
            }
            // mouth / accessory per row
            when (row) {
                1 -> { // hungry: open mouth + drool
                    p.color = Color.rgb(120, 40, 40)
                    c.drawCircle(cx, cy + 12f, 5f, p)
                    p.color = Color.rgb(90, 160, 240)
                    c.drawCircle(cx + 14f, cy + 14f, 3f, p)
                }
                2 -> { // tired: sweat drop + slumped mouth
                    p.color = Color.rgb(90, 160, 240)
                    c.drawCircle(cx - 18f, cy - 6f, 3f, p)
                    p.color = Color.BLACK
                    p.strokeWidth = 2.5f
                    c.drawLine(cx - 6f, cy + 12f, cx + 6f, cy + 12f, p)
                }
                3 -> { // eating: open mouth + pellet (frame 0) / crumbs (frame 1)
                    if (frame == 0) {
                        p.color = Color.rgb(120, 40, 40)
                        c.drawCircle(cx, cy + 12f, 6f, p)
                        p.color = Color.rgb(150, 100, 60)
                        c.drawCircle(cx, cy + 20f, 4f, p)
                    } else {
                        p.color = Color.rgb(150, 100, 60)
                        c.drawCircle(cx - 6f, cy + 18f, 2.5f, p)
                        c.drawCircle(cx + 6f, cy + 18f, 2.5f, p)
                    }
                }
                4 -> { // playing: open smile + motion marks
                    p.color = Color.rgb(120, 40, 40)
                    c.drawCircle(cx, cy + 11f, 4.5f, p)
                    p.color = Color.WHITE
                    p.strokeWidth = 2f
                    val yo = if (frame == 0) -4f else 0f
                    c.drawLine(cx - 26f, cy + yo, cx - 20f, cy + yo, p)
                    c.drawLine(cx + 20f, cy + yo, cx + 26f, cy + yo, p)
                }
                5 -> { // resting: Zzz bubble
                    p.color = Color.WHITE
                    val s = if (frame == 0) 8f else 11f
                    c.drawText("Z", cx + 18f, cy - 12f, Paint().apply {
                        color = Color.WHITE; textSize = s; isFakeBoldText = true
                    })
                }
                else -> { // calm smile
                    p.color = Color.BLACK
                    p.strokeWidth = 2.5f
                    c.drawArc(cx - 6f, cy + 6f, cx + 6f, cy + 16f, 0f, 180f, false, p)
                }
            }
        }
        for (row in 0 until 6) for (frame in 0 until 2) {
            pet(frame * 64f + 32f, row * 64f + 32f, row, frame)
        }
        p.color = Color.WHITE
        c.drawRect(128f, 0f, 192f, 384f, p)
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
    private val posV = ArrayList<Float>(2000)
    private val uvV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)
    private var atlasTex = 0

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.12f, 0.10f, 0.14f, 1f)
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
        val bmp = buildSheet()
        val px = IntArray(192 * 384)
        bmp.getPixels(px, 0, 192, 0, 0, 192, 384)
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
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 192, 384,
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
        update(dt)
        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            uvV.add(0.8333f); uvV.add(0.5f)
            colV.add(r); colV.add(g); colV.add(b); colV.add(1f)
        }
    }

    private fun sprite(cx: Float, cy: Float, size: Float, row: Int, frame: Int) {
        val u0 = frame * 0.33333f
        val v0 = row / 6f
        val u1 = u0 + 0.33333f
        val v1 = v0 + 1f / 6f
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
        // bed
        quad(0f, -1.15f, 0.7f, 0.22f, 0.45f, 0.28f, 0.4f)
        quad(0f, -1.0f, 0.62f, 0.12f, 0.6f, 0.4f, 0.55f)
        // meters: hunger (orange) and energy (green) bars top-left
        quad(-0.95f + 0.3f, 1.55f, 0.3f * (hunger / 100f), 0.035f, 0.9f, 0.55f, 0.2f)
        quad(-0.95f + 0.3f, 1.42f, 0.3f * (energy / 100f), 0.035f, 0.3f, 0.8f, 0.4f)
        // pet from the sprite sheet; resting pose sits in the bed
        val py = if (act == Act.RESTING) -0.95f else 0.15f
        val frame = ((t * 3f).toInt() % 2)
        sprite(0f, py, 0.5f, poseRow(), frame)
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
        const val TAG = "PocketPet"
        val MENU_TEXT = "POCKET PET\n\n" +
            "FEED when the pet is hungry\n" +
            "PLAY while it has energy\n" +
            "then BED for a full sleep\n" +
            "3 wake-to-sleep cycles to win\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
