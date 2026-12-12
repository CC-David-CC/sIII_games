package com.ksu.phonegames.paddle_duel

import com.ksu.phonegames.core.Session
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
 * 03 Paddle Duel: drag the bottom paddle, CPU paddle chases at limited speed.
 * Court is defined in width-relative units (x in [-1,1], y in [-HC, HC]) so it
 * keeps the same proportions on any surface size. Impact point on a paddle
 * steers the rebound; hits and goals resolve once per frame.
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec3 vColor;
        varying vec3 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vColorVar;
        void main() {
            gl_FragColor = vec4(vColorVar, 1.0);
        }
    """.trimIndent()

    private val hc = 1.5f                 // court half-height (width-relative)
    private val wallX = 1.0f              // sidelines
    private val padHalf = 0.28f
    private val padThick = 0.08f
    private val playerY = -1.35f
    private val cpuY = 1.35f
    private val ballR = 0.06f
    private val ballSpeed = 1.5f
    private val maxVx = 1.1f
    private val cpuSpeed = 0.85f
    private val winScore = 5

    private enum class State { MENU, SERVE, PLAY, OVER }

    private var state = State.MENU
    private var serveTimer = 0.7f
    private var playerX = 0f
    private var cpuX = 0f
    private var ballX = 0f
    private var ballY = 0f
    private var ballVx = 0f
    private var ballVy = -ballSpeed
    private var playerScore = 0
    private var cpuScore = 0
    private var serveDir = 0f
    private var cpuTarget = 0f
    private var cpuReactT = 0f
    private var matchNo = 0
    private var style = 0
    private val rand = java.util.Random()
    private var lastNanos = 0L
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    var wins = 0
    var losses = 0
    private val seriesWins = intArrayOf(0, 0)
    private var seriesOver = false
    var onSaveRecord: ((Int, Int) -> Unit)? = null
    override val isPlaying: Boolean get() = (state == State.SERVE || state == State.PLAY) && !paused
    override val isPaused: Boolean get() = (state == State.SERVE || state == State.PLAY) && paused
    override val inMenu: Boolean get() = state == State.MENU

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(600)
    private val colV = ArrayList<Float>(900)

    fun resetClock() { lastNanos = 0L }

    fun drag(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.OVER -> {
                if (seriesOver) showMenu() else startMatch()
                return
            }
            State.SERVE, State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        playerX = gx.coerceIn(-wallX + padHalf, wallX - padHalf)
    }

    private fun startSeries() {
        seriesWins[0] = 0
        seriesWins[1] = 0
        seriesOver = false
        startMatch()
    }

    private fun startMatch() {
        playerScore = 0
        cpuScore = 0
        paused = false
        state = State.SERVE
        serveTimer = 0.8f
        ballX = 0f; ballY = 0f; ballVx = 0f; ballVy = -ballSpeed
        matchNo++
        style = matchNo % 2
        serveDir = (rand.nextFloat() * 2f - 1f) * 0.6f
        cpuTarget = 0f
        cpuReactT = 0f
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "startMatch style=$style (match $matchNo)")
    }

    override fun togglePause() {
        if (state != State.SERVE && state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        seriesOver = false
        state = State.MENU
        paused = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown record=$wins-$losses")
    }

    private fun pushHud() {
        val tail = when (state) {
            State.MENU -> ""
            State.OVER -> if (playerScore > cpuScore) "\nYOU WIN! tap to reset" else "\nCPU WINS! tap to reset"
            State.SERVE -> "\nserving..."
            State.PLAY -> ""
        }
        onHud("You: $playerScore   ${if (style == 0) "ROOKIE" else "VETERAN"}: $cpuScore$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.04f, 0.10f, 0.08f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        showMenu()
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

    private fun update(dt: Float) {
        if (paused) return
        when (state) {
            State.MENU, State.OVER -> return
            State.SERVE -> {
                serveTimer -= dt
                if (serveTimer <= 0f) {
                    state = State.PLAY
                    ballX = 0f; ballY = 0f
                    ballVx = serveDir * maxVx * 0.5f
                    ballVy = -ballSpeed   // served at the announced angle
                    pushHud()
                }
            }
            State.PLAY -> {
                // Opponent styles: the rookie samples late and moves quick, so
                // sharp angles slip past during its blind window; the veteran
                // predicts the landing point but misreads fast sideways shots.
                cpuReactT -= dt
                if (cpuReactT <= 0f) {
                    cpuReactT = if (style == 0) 0.30f else 0.12f
                    cpuTarget = if (style == 0) ballX
                    else predictLandingX() + 0.10f * ballVx
                }
                val diff = cpuTarget - cpuX
                val sp = if (style == 0) 0.95f else 0.75f
                cpuX += diff.coerceIn(-sp * dt, sp * dt)
                cpuX = cpuX.coerceIn(-wallX + padHalf, wallX - padHalf)

                // advance ball once
                ballX += ballVx * dt
                ballY += ballVy * dt

                // sideline bounce, resolved once
                if (ballX - ballR < -wallX) { ballX = -wallX + ballR; ballVx = -ballVx }
                if (ballX + ballR > wallX) { ballX = wallX - ballR; ballVx = -ballVx }

                // player paddle hit (ball moving down), resolved once
                if (ballVy < 0f &&
                    ballY - ballR <= playerY + padThick / 2 &&
                    ballY - ballR >= playerY - padThick &&
                    Math.abs(ballX - playerX) <= padHalf + ballR
                ) {
                    val offset = ((ballX - playerX) / padHalf).coerceIn(-1f, 1f)
                    ballVy = ballVy * -1f
                    ballVx = offset * maxVx
                    Log.i(TAG, "player hit offset=%.2f vx=%.2f".format(offset, ballVx))
                }
                // cpu paddle hit (ball moving up), resolved once
                if (ballVy > 0f &&
                    ballY + ballR >= cpuY - padThick / 2 &&
                    ballY + ballR <= cpuY + padThick &&
                    Math.abs(ballX - cpuX) <= padHalf + ballR
                ) {
                    val offset = ((ballX - cpuX) / padHalf).coerceIn(-1f, 1f)
                    ballVy = ballVy * -1f
                    ballVx = offset * maxVx
                    Log.i(TAG, "cpu hit offset=%.2f vx=%.2f".format(offset, ballVx))
                }

                // goals, resolved once
                if (ballY < -hc - 0.2f) {
                    cpuScore++
                    Log.i(TAG, "goal: cpu, score you=$playerScore cpu=$cpuScore")
                    afterPoint()
                } else if (ballY > hc + 0.2f) {
                    playerScore++
                    Log.i(TAG, "goal: player, score you=$playerScore cpu=$cpuScore")
                    afterPoint()
                }
            }
        }
    }

    private fun predictLandingX(): Float {
        if (ballVy <= 0f) return ballX
        val t = (cpuY - ballY) / ballVy
        val lo = -wallX + ballR; val hi = wallX - ballR
        val span = hi - lo
        val period = 2 * span
        var u = (ballX + ballVx * t - lo) % period
        if (u < 0) u += period
        val x = if (u <= span) lo + u else lo + (period - u)
        return x.coerceIn(lo, hi)
    }

    private fun afterPoint() {
        if (playerScore >= winScore || cpuScore >= winScore) {
            state = State.OVER
            val won = playerScore > cpuScore
            if (won) wins++ else losses++
            seriesWins[if (won) 0 else 1]++
            seriesOver = seriesWins[0] >= 2 || seriesWins[1] >= 2
            onSaveRecord?.invoke(wins, losses)
            pushEnd?.invoke(if (seriesOver)
                (if (won) "YOU WIN THE MATCH!" else "CPU WINS THE MATCH!") +
                "\n\nseries ${seriesWins[0]}-${seriesWins[1]}\n" +
                "record $wins W - $losses L\n\nTAP FOR MENU"
                else (if (won) "YOU WIN!" else "CPU WINS!") +
                "\n\n$playerScore - $cpuScore\n" +
                "series ${seriesWins[0]}-${seriesWins[1]}\n\nTAP FOR NEXT MATCH")
            Log.i(TAG, "match over won=$won score=$playerScore-$cpuScore record=$wins-$losses")
        } else {
            state = State.SERVE
            serveTimer = 0.8f
            ballX = 0f; ballY = 0f; ballVx = 0f; ballVy = -ballSpeed
            serveDir = (rand.nextFloat() * 2f - 1f) * 0.6f
        }
        pushHud()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()

        // court borders (same proportions on any surface)
        quad(-wallX, 0f, 0.02f, hc, 0.8f, 0.8f, 0.8f)
        quad(wallX, 0f, 0.02f, hc, 0.8f, 0.8f, 0.8f)

        // serve indicator: dots along the angle the ball will leave at
        if (state == State.SERVE) {
            val dl = Math.sqrt((serveDir * serveDir + 1f).toDouble()).toFloat()
            val ux = serveDir / dl.toFloat()
            val uy = -1f / dl.toFloat()
            for (i in 1..4) {
                quad(ux * 0.35f * i, uy * 0.35f * i, 0.035f, 0.035f, 0.9f, 0.9f, 0.4f)
            }
        }
        quad(0f, hc, wallX, 0.02f, 0.8f, 0.8f, 0.8f)
        quad(0f, -hc, wallX, 0.02f, 0.8f, 0.8f, 0.8f)
        // center line dashes
        var dx = -0.9f
        while (dx < 0.9f) {
            quad(dx, 0f, 0.06f, 0.01f, 0.5f, 0.5f, 0.5f)
            dx += 0.2f
        }

        quad(playerX, playerY, padHalf, padThick / 2, 0.3f, 0.7f, 1f)
        quad(cpuX, cpuY, padHalf, padThick / 2, 1f, 0.4f, 0.3f)
        quad(ballX, ballY, ballR, ballR, 1f, 0.95f, 0.4f)

        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        var pb = posBuffer
        if (pb == null || pb.capacity() < pos.size) {
            pb = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            posBuffer = pb
        }
        var cb = colBuffer
        if (cb == null || cb.capacity() < col.size) {
            cb = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = cb
        }
        pb!!.position(0); pb.put(pos); pb.position(0)
        cb!!.position(0); cb.put(col); cb.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, pos.size / 2)
        val err = GLES20.glGetError()
        if (err != 0) Log.e(TAG, "GL error: 0x" + Integer.toHexString(err))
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
        const val TAG = "PaddleDuel"
        val MENU_TEXT = "PADDLE DUEL\n\n" +
            "drag anywhere to move\nyour paddle\n" +
            "first to 5 points wins\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
