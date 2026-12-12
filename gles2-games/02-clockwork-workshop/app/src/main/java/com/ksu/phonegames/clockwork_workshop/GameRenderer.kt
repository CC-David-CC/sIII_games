package com.ksu.phonegames.clockwork_workshop

import com.ksu.phonegames.core.Session
import android.content.SharedPreferences
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 02 Clockwork Workshop: tap the workbench for gears, buy the automatic press
 * (5 gears, 1 gear/sec), deliver a 20-gear order. Balance + purchase are saved
 * together in SharedPreferences so reopening preserves them.
 */
class GameRenderer(
    private val prefs: SharedPreferences,
    private val onHud: (String) -> Unit,
) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec4 vColor;
        varying vec4 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec4 vColorVar;
        void main() {
            gl_FragColor = vColorVar;
        }
    """.trimIndent()

    // Game-coordinate zones
    private val benchRect = floatArrayOf(-0.65f, -0.79f, 0.65f, -1.5f)   // x0,y0,x1,y1
    private val pressRect = floatArrayOf(-0.6f, 0.55f, 0.6f, -0.35f)
    private val crateRect = floatArrayOf(-0.8f, 1.7f, 0.8f, 1.0f)

    private var balance = 0
    private var pressOwned = false
    private var pressTier = 1
    private var secondPart = false
    private val partRect = floatArrayOf(0.65f, 0.55f, 0.95f, -0.35f)
    private var order = 0
    private var shiftComplete = false
    private enum class State { MENU, PLAY, BETWEEN, CAMPAIGN_DONE }
    private var state = State.MENU
    private var paused = false
    var shift = 1
    val maxShift = 5
    val goal: Int get() = 12 + 6 * (shift - 1)
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var prodAccum = 0f
    private var lastNanos = 0L

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(6 * 2 * 32)
    private val colV = ArrayList<Float>(6 * 3 * 32)

    init {
        balance = prefs.getInt("balance", 0)
        pressOwned = prefs.getBoolean("press", false)
        pressTier = prefs.getInt("tier", 1).coerceIn(1, 3)
        secondPart = prefs.getBoolean("part", false)
        order = prefs.getInt("order", 0)
        shiftComplete = prefs.getBoolean("shift", false)
        shift = prefs.getInt("shiftN", 1).coerceIn(1, 5)
    }

    fun resetClock() {
        lastNanos = 0L
    }

    private fun save() {
        // balance and purchase saved together in one write
        prefs.edit()
            .putInt("balance", balance)
            .putBoolean("press", pressOwned)
            .putInt("tier", pressTier)
            .putBoolean("part", secondPart)
            .putInt("order", order)
            .putBoolean("shift", shiftComplete)
            .putInt("shiftN", shift)
            .apply()
    }

    fun tap(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> {
                if (shiftComplete && shift < maxShift) {
                    nextShift()
                } else {
                    if (shiftComplete) newCampaign()
                    startPlay()
                }
                return
            }
            State.BETWEEN -> { nextShift(); return }
            State.CAMPAIGN_DONE -> { newCampaign(); showMenu(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        when {
            inRect(gx, gy, benchRect) -> {
                val made = if (secondPart) 2 else 1
                balance += made
                Log.i(TAG, "craft -> gears=$balance made=$made")
            }
            inRect(gx, gy, partRect) -> {
                if (!secondPart && shift >= 3 && balance >= 12) {
                    balance -= 12
                    secondPart = true
                    Log.i(TAG, "second part bought, bench crafts 2, balance=$balance")
                }
            }
            inRect(gx, gy, pressRect) -> {
                if (!pressOwned && balance >= 5) {
                    balance -= 5
                    pressOwned = true
                    pressTier = 1
                    Log.i(TAG, "press bought, balance=$balance")
                } else if (pressOwned && shift >= 2 && pressTier < 3 && balance >= 8) {
                    balance -= 8
                    pressTier++
                    Log.i(TAG, "press upgraded to tier $pressTier, balance=$balance")
                }
            }
            inRect(gx, gy, crateRect) -> {
                val deliver = minOf(balance, goal - order)
                if (deliver > 0) {
                    order += deliver
                    balance -= deliver
                    if (order >= goal) {
                        shiftComplete = true
                        if (shift >= maxShift) {
                            state = State.CAMPAIGN_DONE
                            pushEnd?.invoke("ALL $maxShift SHIFTS COMPLETE!\n\n" +
                                "the workshop is built\nbalance $balance\n\nTAP FOR MENU")
                        } else {
                            state = State.BETWEEN
                            pushEnd?.invoke("SHIFT $shift/$maxShift COMPLETE!\n\n" +
                                "order of $goal gears filled\nbalance $balance\n\n" +
                                "TAP FOR SHIFT ${shift + 1}")
                        }
                    }
                    Log.i(TAG, "delivered=$deliver order=$order/$goal balance=$balance complete=$shiftComplete state=$state")
                }
            }
        }
        save()
        pushHud()
    }

    private fun startPlay() {
        pushHud()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startPlay shift=$shift/$maxShift goal=$goal")
    }

    private fun nextShift() {
        shift++
        order = 0
        shiftComplete = false
        prodAccum = 0f
        state = State.PLAY
        pushEnd?.invoke(null)
        save()
        pushHud()
        Log.i(TAG, "nextShift shift=$shift/$maxShift goal=$goal")
    }

    private fun newCampaign() {
        balance = 0
        shift = 1
        order = 0
        shiftComplete = false
        pressOwned = false
        pressTier = 1
        secondPart = false
        prodAccum = 0f
        save()
        Log.i(TAG, "newCampaign")
    }

    override fun showMenu() {
        state = State.MENU
        paused = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown shift=$shift order=$order")
    }

    override fun togglePause() {
        if (state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    private fun inRect(x: Float, y: Float, r: FloatArray) =
        x >= r[0] && x <= r[2] && y >= r[3] && y <= r[1]

    private fun pushHud() {
        val pressState = when {
            shiftComplete -> "done"
            pressOwned -> "running x$pressTier" +
                if (shift >= 2 && pressTier < 3) " (up 8)" else ""
            else -> "cost 5"
        }
        val partNote = if (secondPart) "  part:yes"
        else if (shift >= 3) "  part:12" else ""
        val tail = if (shiftComplete) "\nSHIFT $shift/$maxShift DONE!" else ""
        onHud("Shift: $shift/$maxShift  Gears: $balance\nPress: $pressState$partNote\nOrder: $order/$goal$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.08f, 0.06f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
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

        // Production runs on elapsed time, independent of the animation
        if (pressOwned && state == State.PLAY && !paused) {
            prodAccum += dt * pressTier
            var produced = 0
            while (prodAccum >= 1f) {
                prodAccum -= 1f
                balance++
                produced++
            }
            if (produced > 0) {
                Log.i(TAG, "press produced $produced, gears=$balance")
                save()
                pushHud()
            }
        }

        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        addQuad(
            cx - hw, cy - hh, cx + hw, cy - hh, cx + hw, cy + hh,
            cx - hw, cy - hh, cx + hw, cy + hh, cx - hw, cy + hh, r, g, b,
        )
    }

    private fun addQuad(
        x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float,
        x3: Float, y3: Float, x4: Float, y4: Float, x5: Float, y5: Float,
        r: Float, g: Float, b: Float,
    ) {
        for (i in 0 until 6) {
            val x = arrayOf(x0, x1, x2, x3, x4, x5)[i]
            val y = arrayOf(y0, y1, y2, y3, y4, y5)[i]
            posV.add(x); posV.add(y)
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun rotatedQuad(px: Float, py: Float, angle: Float, len: Float, hw: Float,
                              r: Float, g: Float, b: Float) {
        val cos = kotlin.math.cos(angle)
        val sin = kotlin.math.sin(angle)
        // local corners (0,0)-(0,-len) with half width hw, rotated about pivot (px,py)
        val pts = arrayOf(
            Pair(-hw, 0f), Pair(hw, 0f), Pair(hw, -len), Pair(-hw, -len),
        ).map { (lx, ly) ->
            Pair(px + lx * cos - ly * sin, py + lx * sin + ly * cos)
        }
        val p = pts
        fun v(i: Int) {
            posV.add(p[i].first); posV.add(p[i].second)
            colV.add(r); colV.add(g); colV.add(b)
        }
        v(0); v(1); v(2); v(0); v(2); v(3)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear()
        colV.clear()

        // Order crate body (tap to deliver) with the gauge inside it
        quad(0f, 1.35f, 0.85f, 0.32f, 0.42f, 0.30f, 0.20f)
        // Order gauge: outline + fill as a horizontally scaled rectangle
        quad(0f, 1.45f, 0.78f, 0.08f, 0.15f, 0.12f, 0.10f)          // gauge track
        val frac = order.toFloat() / goal
        if (frac > 0f) {
            val w = 1.56f * frac
            quad(-0.78f + w / 2f, 1.45f, w / 2f, 0.06f, 0.9f, 0.75f, 0.2f)  // scaled fill
        }

        // Press: base + rotating arm (arm swings each produced second)
        quad(0f, 0.45f, 0.10f, 0.10f, 0.5f, 0.5f, 0.55f)            // pivot housing
        val armAngle = if (pressOwned) -1.2f + 1.0f * prodAccum else -1.57f
        val armR = if (pressOwned) 0.8f else 0.35f
        rotatedQuad(0f, 0.45f, armAngle, 0.55f, 0.06f, armR, armR * 0.8f, armR * 0.5f)
        if (!pressOwned) {
            quad(0f, 0.05f, 0.5f, 0.28f, 0.25f, 0.20f, 0.15f)       // empty press slot
        } else {
            quad(0f, -0.15f, 0.5f, 0.12f, 0.45f, 0.40f, 0.35f)      // press base
        }

        // Second-part slot: visible only while it is a real decision
        if (shift >= 3 && !secondPart) {
            quad(0.8f, 0.1f, 0.14f, 0.42f, 0.85f, 0.75f, 0.25f)
            quad(0.8f, 0.1f, 0.08f, 0.2f, 0.2f, 0.15f, 0.1f)
        } else if (secondPart) {
            quad(0.8f, 0.1f, 0.14f, 0.42f, 0.3f, 0.6f, 0.3f)
        }

        // Workbench (tap to craft)
        quad(0f, -1.2f, 0.6f, 0.3f, 0.55f, 0.35f, 0.15f)
        quad(0f, -0.85f, 0.65f, 0.06f, 0.7f, 0.5f, 0.3f)            // bench top

        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size)
        for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size)
        for (i in col.indices) col[i] = colV[i]

        var pb = posBuffer
        if (pb == null || pb.capacity() < pos.size) {
            pb = ByteBuffer.allocateDirect(pos.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            posBuffer = pb
        }
        var cb = colBuffer
        if (cb == null || cb.capacity() < col.size) {
            cb = ByteBuffer.allocateDirect(col.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = cb
        }

        pb!!.position(0); pb.put(pos)
        cb!!.position(0); cb.put(col)
        pb.position(0); cb.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, pos.size / 2)
        val err = GLES20.glGetError()
        if (err != 0) Log.e(TAG, "GL error after draw: 0x" + Integer.toHexString(err))
    }

    private fun buildProgram(vsCode: String, fsCode: String): Int {
        val vs = loadShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("Program link failed: $log")
        }
        return prog
    }

    private fun loadShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }

    companion object {
        const val TAG = "Clockwork"
        val MENU_TEXT = "CLOCKWORK WORKSHOP\n\n" +
            "Bottom bench: craft a gear\n" +
            "Center press: buy for 5 gears\n" +
            "shift 2+: upgrade press (8)\n" +
            "for more gears per second\n" +
            "shift 3+: buy second part (12)\n" +
            "bench then crafts 2 per tap\n" +
            "Top crate: deliver gears\n\n" +
            "fill the order to finish a shift\n" +
            "5 shifts build the workshop\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
