package com.ksu.phonegames.golf_solitaire

import com.ksu.phonegames.core.Campaign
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
import java.util.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * 11 Golf Solitaire: stock, discard and seven columns are ordered piles.
 * Columns draw overlapping back to front; only the exposed end card's bounds
 * accept a tap. A move plays the exposed card onto the discard when its rank
 * is +/-1 of the top discard (aces low, kings high, no wrap).
 */
class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec2 vTexCoord;
        attribute vec4 vColor;
        varying vec2 vUV;
        varying vec4 vColorVar;
        void main() {
            vUV = vTexCoord;
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec2 vUV;
        varying vec4 vColorVar;
        uniform sampler2D uTex;
        void main() {
            gl_FragColor = texture2D(uTex, vUV) * vColorVar;
        }
    """.trimIndent()

    // ranks 1..13 (A low .. K high)
    private val columns = ArrayList<ArrayList<Int>>()
    private val stock = ArrayList<Int>()
    private val discard = ArrayList<Int>()

    private val colCount = 7
    private val colW = 2f / colCount
    private val cardHW = colW * 0.42f
    private val cardHH = 0.21f
    private val cardTop = 0.62f
    private val overlap = 0.16f
    private val stockRect = floatArrayOf(-0.88f, 1.46f, -0.62f, 1.04f)
    private val discardRect = floatArrayOf(-0.48f, 1.46f, -0.22f, 1.04f)

    private var lastNanos = 0L
    private val random = Random()

    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aUv = 0
    private var aCol = 0
    private var uTex = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var uvBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val uvV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(2600)
    private val textureIds = IntArray(1)

    init {
        randomDeal()
    }

    // Curated campaign deals, each solver-verified solvable offline (DFS over
    // play/draw moves). Deal 1 teaches cascade runs, deal 2 teaches clearing
    // short columns first, deal 3 forces interleaved draws.
    private val deals = arrayOf(
        listOf(listOf(4, 5, 6, 7), listOf(3, 4, 5, 6), listOf(2, 3, 4, 5),
            listOf(9, 10, 11, 12), listOf(8, 9, 10, 11), listOf(7, 8, 9, 10),
            listOf(13, 12, 11, 10)),
        listOf(listOf(4), listOf(6), listOf(7, 8), listOf(5, 4, 3, 2, 1),
            listOf(13, 12, 11, 10, 9), listOf(13, 11, 9, 7, 5),
            listOf(12, 10, 8, 6, 4)),
        listOf(listOf(6, 7), listOf(8, 9), listOf(5, 6), listOf(10, 11, 12, 13),
            listOf(4, 5, 6, 7), listOf(9, 10, 11, 12), listOf(3, 4, 5, 6)),
    )

    private fun loadCurated(level: Int) {
        columns.clear(); stock.clear(); discard.clear()
        val cols = deals[(level - 1).coerceIn(0, deals.size - 1)]
        for (c in cols) columns.add(ArrayList(c))
        val cnt = IntArray(14)
        cnt[5]++
        for (c in cols) for (r in c) cnt[r]++
        for (r in 13 downTo 1) for (i in 0 until 4 - cnt[r]) stock.add(r)
        discard.add(5)
        Log.i(TAG, "curated deal level=$level stock=${stock.size} discard=5")
    }

    private fun randomDeal() {
        val deck = ArrayList<Int>()
        for (r in 1..13) for (s in 0 until 4) deck.add(r)
        for (i in deck.size - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val t = deck[i]; deck[i] = deck[j]; deck[j] = t
        }
        columns.clear(); stock.clear(); discard.clear()
        var k = 0
        repeat(colCount) { c ->
            val col = ArrayList<Int>()
            val len = 3 + (c % 3)   // 3..5 cards
            repeat(len) { col.add(deck[k++]) }
            columns.add(col)
        }
        repeat(24 - colCount * 3 + 6) { }   // (kept simple below)
        while (k < deck.size && stock.size < 24) stock.add(deck[k++])
        // seed the discard from the stock so the deal stays 52 cards
        val seedIdx = stock.indexOf(5)
        val seed = if (seedIdx >= 0) stock.removeAt(seedIdx) else stock.removeAt(stock.size - 1)
        discard.add(seed)
        Log.i(TAG, "random deal: stock=${stock.size} discard=${discard.last()}")
        pushHud()
    }

    /** Practice layout for the on-phone check: six exposed, five on discard top,
     *  one-card stock (an ace), a king column and a two column. */
    fun practiceDeal() {
        columns.clear(); stock.clear(); discard.clear()
        columns.add(arrayListOf(9, 6))      // exposed 6, playable on discard 5
        columns.add(arrayListOf(4, 13))     // exposed K (stays put on A)
        columns.add(arrayListOf(8, 2))      // exposed 2 (last legal play, empty stock)
        columns.add(arrayListOf(11, 9))
        columns.add(arrayListOf(3, 11))
        columns.add(arrayListOf(12, 7))
        columns.add(arrayListOf(13, 12))
        stock.add(1)                        // single ace -> drawing empties stock
        discard.add(5)
        Log.i(TAG, "practice deal: exposed six on top of discard five")
        pushHud()
    }

    private enum class State { MENU, PLAY, WON, STUCK }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    private val campaign = Campaign(3)

    fun resetClock() { lastNanos = 0L }

    private fun startGame() {
        loadCurated(campaign.level)
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "startGame round ${campaign.level}/${campaign.maxLevel}")
    }

    private fun startSeries() {
        campaign.reset()
        startGame()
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
        randomDeal()
        pushEnd?.invoke(MENU_TEXT)
        pushHud()
        Log.i(TAG, "menu shown")
    }

    private fun colCenterX(c: Int) = -1f + (c + 0.5f) * colW
    private fun cardY(index: Int) = cardTop - index * overlap
    private fun exposedRect(c: Int): FloatArray {
        val col = columns[c]
        val y = cardY(col.size - 1)
        val x = colCenterX(c)
        return floatArrayOf(x - cardHW, y + cardHH, x + cardHW, y - cardHH)
    }

    private fun inRect(gx: Float, gy: Float, r: FloatArray) =
        gx >= r[0] && gx <= r[2] && gy >= r[3] && gy <= r[1]

    private fun rankName(r: Int) = when (r) {
        1 -> "A"; 10 -> "T"; 11 -> "J"; 12 -> "Q"; 13 -> "K"; else -> r.toString()
    }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startSeries(); return }
            State.WON -> { if (campaign.campaignDone) showMenu() else startGame(); return }
            State.STUCK -> { startGame(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (inRect(gx, gy, stockRect)) {
            if (stock.isEmpty()) {
                Log.i(TAG, "stock empty")
                return
            }
            drawStock()
            pushHud()
            return
        }
        for (c in 0 until colCount) {
            if (columns[c].isEmpty()) continue
            // only the exposed end card's bounds are selectable
            if (!inRect(gx, gy, exposedRect(c))) continue
            if (!playColumn(c)) {
                val card = columns[c].last()
                val top = discard.last()
                Log.i(TAG, "illegal: $card on $top (not +/-1, no wrap) - card stays")
            }
            pushHud()
            return
        }
    }

    /** Flip the stock top onto the discard; false when the stock is empty. */
    private fun drawStock(): Boolean {
        if (stock.isEmpty()) return false
        val card = stock.removeAt(stock.size - 1)
        discard.add(card)
        Log.i(TAG, "draw $card -> discard top, stock=${stock.size}")
        return true
    }

    /** Play column c's exposed card when it is +/-1 of the discard top. */
    private fun playColumn(c: Int): Boolean {
        val col = columns[c]
        if (col.isEmpty()) return false
        val card = col.last()
        val top = discard.last()
        if (Math.abs(card - top) != 1) return false
        col.removeAt(col.size - 1)
        discard.add(card)
        Log.i(TAG, "played $card onto discard $top; column $c now exposed=${if (col.isEmpty()) "-" else rankName(col.last())}, stock=${stock.size}")
        if (col.isEmpty()) Log.i(TAG, "column $c cleared")
        if (columns.all { it.isEmpty() }) Log.i(TAG, "all columns cleared - win")
        return true
    }

    // drill hooks: jump to a campaign deal and replay a solver line
    var drillMode = false

    fun debugDeal(n: Int) {
        campaign.reset()
        repeat(n - 1) { campaign.advance() }
        startGame()
    }

    fun debugReplay(spec: String) {
        for (tok in spec.split(",")) {
            val t = tok.trim()
            if (t.isEmpty()) continue
            if (t == "d") drawStock()
            else if (t.startsWith("p")) playColumn(t.drop(1).toInt())
            if (state != State.PLAY) break
        }
        pushHud()
    }

    fun debugPractice() {
        practiceDeal()
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "practice deal started")
    }

    fun debugRandom() {
        randomDeal()
        state = State.PLAY
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "random replay deal started")
    }

    private fun pushHud() {
        val left = columns.sumOf { it.size }
        val tail = if (left == 0) "\nALL COLUMNS CLEAR" else ""
        onHud("Discard: ${discard.last()}  Stock: ${stock.size}  Cards left: $left$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.05f, 0.14f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aUv = GLES20.glGetAttribLocation(program, "vTexCoord")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glEnableVertexAttribArray(aCol)
        uploadTexture(glyphAtlas())
        if (!drillMode) showMenu()
        pushHud()
    }

    /** Glyph atlas: rank labels A,2..9,T,J,Q,K plus a solid cell (4x3 of 64px). */
    private val glyphs = charArrayOf('A', '2', '3', '4', '5', '6', '7', '8', '9', 'T', 'J', 'Q', 'K')

    private fun glyphAtlas(): Bitmap {
        val cell = 64
        val bmp = Bitmap.createBitmap(cell * 4, cell * 4, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        for (i in glyphs.indices) {
            val x = (i % 4) * cell + cell / 2f
            val y = (i / 4) * cell + cell / 2f + 14f
            c.drawText(glyphs[i].toString(), x, y, paint)
        }
        val solid = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        c.drawRect(3 * cell.toFloat(), 3 * cell.toFloat(), 4 * cell.toFloat(), 4 * cell.toFloat(), solid)
        return bmp
    }

    private fun uploadTexture(bmp: Bitmap) {
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val rgba = ByteArray(pixels.size * 4)
        for (i in pixels.indices) {
            val p = pixels[i]
            rgba[i * 4] = ((p shr 16) and 0xFF).toByte()
            rgba[i * 4 + 1] = ((p shr 8) and 0xFF).toByte()
            rgba[i * 4 + 2] = (p and 0xFF).toByte()
            rgba[i * 4 + 3] = ((p shr 24) and 0xFF).toByte()
        }
        val buf = ByteBuffer.allocateDirect(rgba.size).order(ByteOrder.nativeOrder())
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
        Log.i(TAG, "glyph atlas uploaded ${bmp.width}x${bmp.height}")
    }

    override fun onSurfaceChanged(gl: GL10, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = height.toFloat() / width.toFloat()
        Matrix.orthoM(projectionM, 0, -1f, 1f, -h, h, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (state == State.PLAY && !paused && columns.any { it.isNotEmpty() } &&
            stock.isEmpty() && columns.none { it.isNotEmpty() && Math.abs(it.last() - discard.last()) == 1 }) {
            state = State.STUCK
            val left = columns.sumOf { it.size }
            pushEnd?.invoke("NO MOVES LEFT\n\n$left cards stranded, stock empty\n\nTAP TO RETRY DEAL")
            Log.i(TAG, "no moves left: $left stranded")
        }
        if (state == State.PLAY && !paused && columns.all { it.isEmpty() }) {
            state = State.WON
            pushEnd?.invoke(
                if (campaign.advance())
                    campaign.levelOverlay("ROUND ${campaign.level - 1} CLEAR!",
                        "all columns cleared", "TAP FOR ROUND $campaign.level/${campaign.maxLevel}")
                else
                    campaign.doneOverlay("CAMPAIGN COMPLETE!",
                        "all ${campaign.maxLevel} rounds cleared")
            )
            Log.i(TAG, "columns cleared - win round ${campaign.level}")
            pushHud()
        }
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else minOf((now - lastNanos) / 1_000_000_000f, 0.05f)
        lastNanos = now
        draw()
    }

    private val atlasCols = 4
    private val atlasRows = 4

    private fun uvGlyph(g: Char): FloatArray {
        val i = glyphs.indexOf(g)
        return floatArrayOf((i % atlasCols).toFloat() / atlasCols, (i / atlasCols).toFloat() / atlasRows,
            1f / atlasCols, 1f / atlasRows)
    }

    private val uvSolid = floatArrayOf(3f / atlasCols, 3f / atlasRows, 1f / atlasCols, 1f / atlasRows)

    private fun vtx(x: Float, y: Float, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float) {
        posV.add(x); posV.add(y)
        uvV.add(u); uvV.add(v)
        colV.add(r); colV.add(g); colV.add(b); colV.add(a)
    }

    private fun quadUV(cx: Float, cy: Float, hw: Float, hh: Float, uv: FloatArray,
                       r: Float, g: Float, b: Float, a: Float) {
        val x0 = cx - hw; val x1 = cx + hw; val y0 = cy - hh; val y1 = cy + hh
        vtx(x0, y1, uv[0], uv[1], r, g, b, a)
        vtx(x1, y1, uv[0] + uv[2], uv[1], r, g, b, a)
        vtx(x1, y0, uv[0] + uv[2], uv[1] + uv[3], r, g, b, a)
        vtx(x0, y1, uv[0], uv[1], r, g, b, a)
        vtx(x1, y0, uv[0] + uv[2], uv[1] + uv[3], r, g, b, a)
        vtx(x0, y0, uv[0], uv[1] + uv[3], r, g, b, a)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear(); colV.clear()

        // stock and discard
        quadUV((stockRect[0] + stockRect[2]) / 2, (stockRect[1] + stockRect[3]) / 2,
            cardHW, cardHH, uvSolid, 0.25f, 0.35f, 0.55f, 1f)
        quadUV((discardRect[0] + discardRect[2]) / 2, (discardRect[1] + discardRect[3]) / 2,
            cardHW, cardHH, uvSolid, 0.55f, 0.55f, 0.55f, 1f)
        if (discard.isNotEmpty()) {
            quadUV((discardRect[0] + discardRect[2]) / 2, (discardRect[1] + discardRect[3]) / 2,
                cardHW * 0.8f, cardHH * 0.8f, uvGlyph(rankChar(discard.last())),
                0.1f, 0.1f, 0.1f, 1f)
        }

        // columns: back to front so later cards overlap earlier ones
        for (c in 0 until colCount) {
            val col = columns[c]
            val x = colCenterX(c)
            for (i in col.indices) {
                val y = cardY(i)
                val exposed = i == col.size - 1
                quadUV(x, y, cardHW, cardHH, uvSolid,
                    if (exposed) 0.92f else 0.75f, if (exposed) 0.90f else 0.73f, 0.82f, 1f)
                if (exposed) {
                    quadUV(x, y, cardHW * 0.75f, cardHH * 0.75f,
                        uvGlyph(rankChar(col[i])), 0.1f, 0.1f, 0.1f, 1f)
                }
            }
        }

        uploadAndDraw()
    }

    private fun rankChar(r: Int): Char = when (r) {
        1 -> 'A'; 10 -> 'T'; 11 -> 'J'; 12 -> 'Q'; 13 -> 'K'; else -> ('0' + r)
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val uv = FloatArray(uvV.size); for (i in uv.indices) uv[i] = uvV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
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
        var cb = colBuffer
        if (cb == null || cb.capacity() < col.size) {
            cb = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = cb
        }
        pb!!.position(0); pb.put(pos); pb.position(0)
        ub!!.position(0); ub.put(uv); ub.position(0)
        cb!!.position(0); cb.put(col); cb.position(0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
        GLES20.glUniform1i(uTex, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, ub)
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 0, cb)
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
        const val TAG = "GolfSolitaire"
        val MENU_TEXT = "GOLF SOLITAIRE\n\n" +
            "tap an exposed card to discard it\n" +
            "when it is one above or below\n" +
            "the discard top\n" +
            "3 curated deals, then replay\n" +
            "with the random button\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
