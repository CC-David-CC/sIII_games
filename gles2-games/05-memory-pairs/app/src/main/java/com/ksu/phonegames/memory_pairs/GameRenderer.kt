package com.ksu.phonegames.memory_pairs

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
import java.util.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 05 Memory Pairs: twelve cards, six silhouette pairs from one texture atlas.
 * Layout rectangles drive both drawing and touch selection. First/second pick
 * and reveal delay tracked; matched cards ignore taps; extra picks are held
 * until the current pair resolves.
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

    private val cols = 4
    private var rows = 2
    private var cardCount = 8
    private val cardW = 0.44f
    private val cardH = 0.52f
    private val cellW = 0.5f
    private val cellH = 0.56f
    private val topY = 0.84f
    private val revealSeconds = 2.0f

    // symbols 1..6, two of each
    private val symbols = ArrayList<Int>()
    private val faceUp = BooleanArray(16)
    private val matched = BooleanArray(16)
    private enum class State { MENU, PLAY, WON }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    // best turns tracked per board size (index 1..3)
    val bestByLevel = IntArray(4)
    private val campaign = Campaign(3)
    private var totalTurns = 0
    var onSaveBest: ((Int, Int) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU
    private var firstPick = -1
    private var secondPick = -1
    private var revealTimer = 0f
    private var turns = 0
    private var pairs = 0
    private var won = false
    private var lastNanos = 0L

    // layout rects used for BOTH drawing and touch selection
    private val rects = Array(16) { FloatArray(4) }

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aUv = 0
    private var uTex = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var uvBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(600)
    private val uvV = ArrayList<Float>(600)

    init {
        reset()
    }

    // board 1 = 4-pair practice, board 2 = 6-pair standard, board 3 = 8-pair final
    private fun pairsFor(level: Int) = 2 + level * 2

    private fun buildLayout() {
        cardCount = pairsFor(campaign.level) * 2
        rows = cardCount / cols
        for (i in 0 until cardCount) {
            val c = i % cols
            val r = i / cols
            val cx = -1f + cellW / 2f + c * cellW
            val cy = topY - cellH / 2f - r * cellH
            rects[i][0] = cx - cardW / 2f
            rects[i][1] = cy + cardH / 2f
            rects[i][2] = cx + cardW / 2f
            rects[i][3] = cy - cardH / 2f
        }
        Log.i(TAG, "board level=${campaign.level} pairs=${pairsFor(campaign.level)} cards=$cardCount")
    }

    private fun reset() {
        buildLayout()
        val rnd = Random()
        symbols.clear()
        for (s in 1..pairsFor(campaign.level)) { symbols.add(s); symbols.add(s) }
        // Fisher-Yates
        for (i in symbols.size - 1 downTo 1) {
            val j = rnd.nextInt(i + 1)
            val t = symbols[i]; symbols[i] = symbols[j]; symbols[j] = t
        }
        for (i in 0 until cardCount) { faceUp[i] = false; matched[i] = false }
        firstPick = -1; secondPick = -1; revealTimer = 0f; turns = 0; pairs = 0; won = false
        Log.i(TAG, "layout=" + symbols.joinToString(",") + " (card index -> symbol)")
        pushHud()
    }

    fun resetClock() { lastNanos = 0L }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.WON -> {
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
        var idx = -1
        for (i in 0 until cardCount) {
            val r = rects[i]
            if (gx >= r[0] && gx <= r[2] && gy >= r[3] && gy <= r[1]) { idx = i; break }
        }
        if (idx < 0) return
        if (matched[idx]) { Log.i(TAG, "tap card=$idx ignored: matched"); return }
        if (faceUp[idx]) { Log.i(TAG, "tap card=$idx ignored: already face up"); return }
        if (revealTimer > 0f) {
            Log.i(TAG, "tap card=$idx ignored: reveal pending (turn held)")
            return
        }
        if (firstPick < 0) {
            firstPick = idx
            faceUp[idx] = true
            Log.i(TAG, "first pick card=$idx sym=${symbols[idx]}")
            pushHud()
            return
        }
        secondPick = idx
        faceUp[idx] = true
        turns++
        Log.i(TAG, "second pick card=$idx sym=${symbols[idx]} turns=$turns")
        if (symbols[firstPick] == symbols[idx]) {
            matched[firstPick] = true
            matched[idx] = true
            pairs++
            Log.i(TAG, "match sym=${symbols[idx]} pairs=$pairs")
            firstPick = -1; secondPick = -1
            if (pairs >= pairsFor(campaign.level)) {
                won = true
                state = State.WON
                totalTurns += turns
                val lvl = campaign.level
                if (bestByLevel[lvl] == 0 || turns < bestByLevel[lvl]) {
                    bestByLevel[lvl] = turns
                    onSaveBest?.invoke(lvl, turns)
                    Log.i(TAG, "new best board $lvl: $turns turns")
                }
                val doneLevel = campaign.level
                if (campaign.advance()) {
                    pushEnd?.invoke(campaign.levelOverlay("BOARD $doneLevel/3 CLEAR!",
                        "$turns turns, best ${bestByLevel[doneLevel]}",
                        "TAP FOR BOARD ${campaign.level}"))
                } else {
                    val bests = (1..3).joinToString("  ") {
                        "B$it:" + if (bestByLevel[it] == 0) "-" else bestByLevel[it].toString()
                    }
                    pushEnd?.invoke(campaign.doneOverlay("ALL BOARDS CLEAR!",
                        "total $totalTurns turns\nbests $bests"))
                }
                Log.i(TAG, "board cleared turns=$turns level=$doneLevel best=${bestByLevel[doneLevel]}")
            }
        } else {
            revealTimer = revealSeconds
            Log.i(TAG, "mismatch: both face up for ${revealSeconds}s")
        }
        pushHud()
    }

    private fun startSeries() {
        campaign.reset()
        totalTurns = 0
        startGame()
    }

    private fun startGame() {
        reset()
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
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
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun pushHud() {
        val tail = if (won) "\nALL PAIRS CLEAR - tap to restart" else ""
        onHud("Turns: $turns  Pairs: $pairs/${pairsFor(campaign.level)}$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.08f, 0.08f, 0.12f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aUv = GLES20.glGetAttribLocation(program, "vTexCoord")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aUv)
        uploadAtlas(CardAtlas.build())
        showMenu()
        pushHud()
    }

    private fun uploadAtlas(bmp: Bitmap) {
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        // bitmap is ARGB in memory; GL_RGBA expects R,G,B,A byte order
        val rgba = ByteArray(pixels.size * 4)
        for (i in pixels.indices) {
            val p = pixels[i]
            rgba[i * 4] = ((p shr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((p shr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (p and 0xFF).toByte()
            rgba[i * 4 + 3] = 0xFF.toByte()
        }
        val buf = ByteBuffer.allocateDirect(rgba.size)
            .order(ByteOrder.nativeOrder())
        buf.put(rgba)
        buf.position(0)
        GLES20.glGenTextures(1, textureIds, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            bmp.width, bmp.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf,
        )
        Log.i(TAG, "atlas uploaded ${bmp.width}x${bmp.height}")
    }

    private val textureIds = IntArray(1)

    override fun onSurfaceChanged(gl: GL10, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = height.toFloat() / width.toFloat()
        Matrix.orthoM(projectionM, 0, -1f, 1f, -h, h, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else minOf((now - lastNanos) / 1_000_000_000f, 0.05f)
        lastNanos = now

        if (revealTimer > 0f && !paused) {
            revealTimer -= dt
            if (revealTimer <= 0f) {
                revealTimer = 0f
                if (firstPick >= 0) faceUp[firstPick] = false
                if (secondPick >= 0) faceUp[secondPick] = false
                Log.i(TAG, "reveal delay over, cards turned back")
                firstPick = -1; secondPick = -1
                pushHud()
            }
        }
        draw()
    }

    private fun uvFor(symbol: Int): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        // atlas cell: symbol 0 = back, 1..6 silhouettes, 4 cells across
        val cell = symbol
        val cx = cell % CardAtlas.COLS
        val cy = cell / CardAtlas.COLS
        val u0 = cx.toFloat() / CardAtlas.COLS
        val v0 = cy.toFloat() / CardAtlas.ROWS
        val uw = 1f / CardAtlas.COLS
        val vh = 1f / CardAtlas.ROWS
        return Pair(u0, v0) to Pair(uw, vh)
    }

    private fun cardQuad(i: Int, symbol: Int) {
        val r = rects[i]
        val (pos, uv) = uvFor(symbol)
        val x0 = r[0]; val x1 = r[2]; val y0 = r[3]; val y1 = r[1]
        val u0 = pos.first; val v0 = pos.second; val uw = uv.first; val vh = uv.second
        // two triangles: (x0,y0),(x1,y0),(x1,y1) / (x0,y0),(x1,y1),(x0,y1)
        quadTri(x0, y0, u0, v0); quadTri(x1, y0, u0 + uw, v0)
        quadTri(x1, y1, u0 + uw, v0 + vh)
        quadTri(x0, y0, u0, v0); quadTri(x1, y1, u0 + uw, v0 + vh)
        quadTri(x0, y1, u0, v0 + vh)
    }

    private fun quadTri(x: Float, y: Float, u: Float, v: Float) {
        posV.add(x); posV.add(y)
        uvV.add(u); uvV.add(v)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear()
        for (i in 0 until cardCount) {
            val show = faceUp[i] || matched[i]
            val sym = if (show) symbols[i] else 0
            cardQuad(i, sym)
        }
        uploadAndDraw()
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
        const val TAG = "MemoryPairs"
        val MENU_TEXT = "MEMORY PAIRS\n\n" +
            "board 1: 4 pairs, practice\n" +
            "board 2: 6 pairs, standard\n" +
            "board 3: 8 pairs, final\n" +
            "fewest turns wins per board\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
