package com.ksu.phonegames.sliding_picture

import com.ksu.phonegames.core.Campaign
import com.ksu.phonegames.core.Session
import android.graphics.Bitmap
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
 * 07 Sliding Picture: 3x3 tray, one empty space. Each tile draws a different
 * region of one picture; its texture coordinates stay attached to the tile
 * identity while its position changes. Scrambled with legal slides from the
 * solved board; a move counts when its slide is accepted.
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec2 vTexCoord;
        varying vec2 vUV;
        void main() {
            vUV = vTexCoord;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec2 vUV;
        uniform sampler2D uTex;
        void main() {
            gl_FragColor = texture2D(uTex, vUV);
        }
    """.trimIndent()

    private val gapId = 8
    private var board = IntArray(9) { it }   // board[position] = tile id
    private var moves = 0
    private var solved = false
    private enum class State { MENU, PLAY, SOLVED }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    var bestMoves = 0
    private val campaign = Campaign(3)
    private var totalMoves = 0
    var onSaveBest: ((Int) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var lastNanos = 0L
    private var solvedPar = 0
    private var preview = false
    private var currentPicture = 0
    // picture swap requested by startGame; applied on the GL thread in onDrawFrame
    private var pendingPicture = -1

    // tile layout rectangles (position -> screen-game rect), shared by draw and touch
    private val rects = Array(9) { FloatArray(4) }

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aUv = 0
    private var uTex = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var uvBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(300)
    private val uvV = ArrayList<Float>(300)
    private val textureIds = IntArray(1)

    init {
        val cell = 2f / 3f
        for (p in 0 until 9) {
            val c = p % 3
            val r = p / 3
            val cx = -1f + cell / 2f + c * cell
            val cy = 1f - cell / 2f - r * cell
            rects[p][0] = cx - cell / 2f + 0.01f
            rects[p][1] = cy + cell / 2f - 0.01f
            rects[p][2] = cx + cell / 2f - 0.01f
            rects[p][3] = cy - cell / 2f + 0.01f
        }
        pushHud()
    }

    private fun neighborsOf(p: Int): List<Int> {
        val c = p % 3
        val r = p / 3
        val out = ArrayList<Int>(4)
        if (c > 0) out.add(p - 1)
        if (c < 2) out.add(p + 1)
        if (r > 0) out.add(p - 3)
        if (r < 2) out.add(p + 3)
        return out
    }

    private fun isSolved(): Boolean = board.indices.all { board[it] == it }

    fun resetClock() { lastNanos = 0L }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.SOLVED -> {
                if (campaign.campaignDone) showMenu() else startGame()
                return
            }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        val pos = rects.indexOfFirst { r ->
            gx >= r[0] && gx <= r[2] && gy >= r[3] && gy <= r[1]
        }
        if (pos < 0) return
        if (board[pos] == gapId) return
        val gapPos = board.indexOf(gapId)
        val adjacent = neighborsOf(gapPos).contains(pos)
        if (!adjacent) {
            Log.i(TAG, "tap pos=$pos tile=${board[pos]} ignored: not adjacent to gap at $gapPos")
            return
        }
        // slide accepted: count the move now
        board[gapPos] = board[pos]
        board[pos] = gapId
        moves++
        Log.i(TAG, "slide accepted: tile ${board[gapPos]} -> pos=$gapPos, moves=$moves")
        if (isSolved()) {
            solved = true
            solvedPar = PAR[(campaign.level - 1).coerceIn(0, 2)]
            state = State.SOLVED
            totalMoves += moves
            if (bestMoves == 0 || moves < bestMoves) {
                bestMoves = moves
                onSaveBest?.invoke(bestMoves)
            }
            val doneLevel = campaign.level
            if (campaign.advance()) {
                pushEnd?.invoke(campaign.levelOverlay("LEVEL $doneLevel/3 SOLVED!",
                    "$moves moves (par ${PAR[doneLevel - 1]}), best $bestMoves",
                    "TAP FOR LEVEL ${campaign.level}"))
            } else {
                pushEnd?.invoke(campaign.doneOverlay("ALL LEVELS SOLVED!",
                    "total $totalMoves moves (pars ${PAR.joinToString("/")}), best $bestMoves"))
            }
            Log.i(TAG, "picture restored in $moves moves level=$doneLevel best=$bestMoves")
        }
        pushHud()
    }

    private fun startSeries() {
        campaign.reset()
        totalMoves = 0
        startGame()
    }

    private fun startGame() {
        val lvl = campaign.level.coerceIn(1, 3)
        board = SCRAMBLES[lvl - 1].copyOf()
        if (currentPicture != lvl - 1) {
            pendingPicture = lvl - 1
        }
        moves = 0
        solved = false
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame level=$lvl par=${PAR[lvl - 1]} board=" +
            board.joinToString(","))
    }

    override fun togglePause() {
        if (state != State.PLAY) return
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        campaign.reset()
        state = State.MENU
        paused = false
        board = SCRAMBLES[0].copyOf()
        moves = 0
        solved = false
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun pushHud() {
        val tail = if (solved) "\nSOLVED in $moves moves - tap to restart" else ""
        val par = if (solved) solvedPar else PAR[(campaign.level - 1).coerceIn(0, 2)]
        onHud("Moves: $moves  Par: $par$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.08f, 0.06f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aUv = GLES20.glGetAttribLocation(program, "vTexCoord")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aUv)
        currentPicture = 0
        uploadPicture(PictureAtlas.build(0))
        showMenu()
        pushHud()
    }

    private fun uploadPicture(bmp: Bitmap) {
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val rgba = ByteArray(pixels.size * 4)
        for (i in pixels.indices) {
            val p = pixels[i]
            rgba[i * 4] = ((p shr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((p shr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (p and 0xFF).toByte()
            rgba[i * 4 + 3] = 0xFF.toByte()
        }
        val buf = ByteBuffer.allocateDirect(rgba.size).order(ByteOrder.nativeOrder())
        buf.put(rgba)
        buf.position(0)
        if (textureIds[0] == 0) GLES20.glGenTextures(1, textureIds, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            bmp.width, bmp.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf,
        )
        Log.i(TAG, "picture uploaded ${bmp.width}x${bmp.height}")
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
        // texture uploads must happen on the GL thread
        if (pendingPicture >= 0) {
            val pic = pendingPicture
            pendingPicture = -1
            currentPicture = pic
            uploadPicture(PictureAtlas.build(pic))
            Log.i(TAG, "picture $pic uploaded on GL thread")
        }
        draw()
    }

    /** UV region attached to the tile identity, not its position. */
    private fun uvForTile(id: Int): FloatArray {
        val c = id % 3
        val r = id / 3
        val u0 = c.toFloat() / 3f
        val v0 = r.toFloat() / 3f          // bitmap row r == texture v r/3
        return floatArrayOf(u0, v0, u0 + 1f / 3f, v0 + 1f / 3f)
    }

    // hold-to-preview: draw the restored picture without touching the board
    fun setPreview(on: Boolean) {
        if (preview == on) return
        preview = on
        Log.i(TAG, if (on) "preview on (solved picture shown)" else "preview off")
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear()
        for (pos in 0 until 9) {
            val id = if (preview) pos else board[pos]
            if (id == gapId) continue   // empty space
            val r = rects[pos]
            val uv = uvForTile(id)
            // two triangles; screen top edge samples v0, bottom edge v0+1/3
            tri(r[0], r[1], uv[0], uv[1])
            tri(r[2], r[1], uv[2], uv[1])
            tri(r[2], r[3], uv[2], uv[3])
            tri(r[0], r[1], uv[0], uv[1])
            tri(r[2], r[3], uv[2], uv[3])
            tri(r[0], r[3], uv[0], uv[3])
        }
        uploadAndDraw()
    }

    private fun tri(x: Float, y: Float, u: Float, v: Float) {
        posV.add(x); posV.add(y)
        uvV.add(u); uvV.add(v)
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val uv = FloatArray(uvV.size); for (i in uv.indices) uv[i] = uvV[i]
        var pb = posBuffer
        if (pb == null || pb.capacity() < pos.size) {
            pb = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            posBuffer = pb
        }
        var ub = uvBuffer
        if (ub == null || ub.capacity() < uv.size) {
            ub = ByteBuffer.allocateDirect(uv.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            uvBuffer = ub
        }
        pb!!.position(0); pb.put(pos); pb.position(0)
        ub!!.position(0); ub.put(uv); ub.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
        GLES20.glUniform1i(uTex, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, ub)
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
        const val TAG = "SlidingPicture"

        // Authored scrambles; optimal solution lengths verified offline with a
        // BFS solver over all 181440 reachable 8-puzzle states, rising 10/18/26.
        val SCRAMBLES = arrayOf(
            intArrayOf(3, 2, 5, 1, 8, 0, 6, 4, 7),
            intArrayOf(3, 2, 8, 1, 5, 4, 0, 7, 6),
            intArrayOf(8, 7, 4, 5, 1, 3, 0, 2, 6),
        )
        val PAR = intArrayOf(10, 18, 26)
        val MENU_TEXT = "SLIDING PICTURE\n\n" +
            "tap a tile next to the gap\n" +
            "to slide it\n" +
            "3 pictures, par rises\n" +
            "hold PREVIEW to peek\n" +
            "fewest moves wins\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
