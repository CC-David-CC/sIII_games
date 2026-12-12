package com.ksu.phonegames.pocket_nonogram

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

/**
 * 09 Pocket Nonogram: row/column clues derived from the stored picture.
 * Clue space is reserved around a grid rectangle used for both drawing and
 * touch. Filled squares are solid; crossed squares are X-shaped. Completion
 * is checked from filled cells only, so marking empties is optional.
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

    // Pictures verified unique offline by enumerating clue-compatible row
    // patterns and checking column runs. Pic 1 works a full-run example,
    // pic 2 mixes run lengths, pic 3 needs several alternating row/column
    // deductions (4 propagation rounds vs 2-3 for the others).
    private val pictures = arrayOf(
        arrayOf(
            intArrayOf(0, 1, 0, 1, 0),
            intArrayOf(1, 1, 1, 1, 1),
            intArrayOf(1, 1, 1, 1, 1),
            intArrayOf(0, 1, 1, 1, 0),
            intArrayOf(0, 0, 1, 0, 0),
        ),
        arrayOf(
            intArrayOf(1, 0, 1, 1, 0),
            intArrayOf(0, 1, 1, 0, 1),
            intArrayOf(1, 1, 0, 1, 1),
            intArrayOf(0, 1, 1, 0, 1),
            intArrayOf(1, 0, 1, 1, 0),
        ),
        arrayOf(
            intArrayOf(1, 1, 0, 0, 1),
            intArrayOf(1, 0, 1, 0, 1),
            intArrayOf(0, 1, 1, 1, 0),
            intArrayOf(0, 1, 0, 1, 0),
            intArrayOf(1, 0, 0, 0, 1),
        ),
    )
    private var pic = 0
    private val picture: Array<IntArray> get() = pictures[pic]
    private val n = 5
    private lateinit var rowClues: Array<IntArray>
    private lateinit var colClues: Array<IntArray>
    private enum class State { MENU, PLAY, SOLVED, ALLDONE }
    private var state = State.MENU
    private var paused = false
    override var pushEnd: ((String?) -> Unit)? = null
    override val isPlaying: Boolean get() = state == State.PLAY && !paused
    override val isPaused: Boolean get() = state == State.PLAY && paused
    override val inMenu: Boolean get() = state == State.MENU

    // layout: reserved clue space + grid rectangle (shared by draw and touch)
    private val s = 2f / 7f            // cell size
    private val gridX0 = -1f + 1.5f * s
    private val gridY0 = 0.9f
    private val gridRect = floatArrayOf(gridX0, gridY0, gridX0 + n * s, gridY0 - n * s)
    private val modeBar = floatArrayOf(-0.45f, -1.13f, 0.45f, -1.37f)

    private val filled = Array(n) { BooleanArray(n) }
    private val marked = Array(n) { BooleanArray(n) }
    private var markMode = false
    private var solved = false
    private var lastNanos = 0L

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
    private val posV = ArrayList<Float>(900)
    private val uvV = ArrayList<Float>(900)
    private val colV = ArrayList<Float>(1200)
    private val textureIds = IntArray(1)

    init {
        loadPic(0)
        Log.i(TAG, "rowClues=${rowClues.map { it.joinToString() }} colClues=${colClues.map { it.joinToString() }}")
    }

    private fun loadPic(p: Int) {
        pic = p
        rowClues = Array(n) { r -> runsOf(Array(n) { c -> picture[r][c] }) }
        colClues = Array(n) { c -> runsOf(Array(n) { r -> picture[r][c] }) }
        for (r in 0 until n) { filled[r].fill(false); marked[r].fill(false) }
        solved = false
        markMode = false
        pushHud()
    }

    private fun startGame() {
        loadPic(0)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "startGame")
    }

    private fun nextPic() {
        loadPic(pic + 1)
        state = State.PLAY
        pushEnd?.invoke(null)
        Log.i(TAG, "nextPic ${pic + 1}/${pictures.size}")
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
        loadPic(0)
        pushEnd?.invoke(MENU_TEXT)
        Log.i(TAG, "menu shown")
    }

    private fun runsOf(line: Array<Int>): IntArray {
        val out = ArrayList<Int>()
        var c = 0
        for (v in line) {
            if (v == 1) c++ else { if (c > 0) out.add(c); c = 0 }
        }
        if (c > 0) out.add(c)
        return if (out.isEmpty()) intArrayOf(0) else out.toIntArray()
    }

    fun resetClock() { lastNanos = 0L }

    fun tapAt(gx: Float, gy: Float) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.SOLVED -> { nextPic(); return }
            State.ALLDONE -> { showMenu(); return }
            State.PLAY -> if (paused) {
                paused = false
                pushEnd?.invoke(null)
                Log.i(TAG, "resume")
                return
            }
        }
        if (solved) return
        // mode toggle bar
        val mb = modeBar
        if (gx >= mb[0] && gx <= mb[2] && gy >= mb[3] && gy <= mb[1]) {
            markMode = !markMode
            Log.i(TAG, "mode -> ${if (markMode) "MARK" else "FILL"}")
            pushHud()
            return
        }
        // grid rectangle selects exactly one cell
        val g = gridRect
        if (gx < g[0] || gx > g[2] || gy < g[3] || gy > g[1]) return
        val c = (((gx - g[0]) / (g[2] - g[0])) * n).toInt().coerceIn(0, n - 1)
        val r = (((g[1] - gy) / (g[1] - g[3])) * n).toInt().coerceIn(0, n - 1)
        if (markMode) {
            marked[r][c] = !marked[r][c]
            if (marked[r][c]) filled[r][c] = false
            Log.i(TAG, "tap ($r,$c) mark=${marked[r][c]}")
        } else {
            filled[r][c] = !filled[r][c]
            if (filled[r][c]) marked[r][c] = false
            Log.i(TAG, "tap ($r,$c) fill=${filled[r][c]}")
        }
        recomputeSolved()
        pushHud()
    }

    private fun recomputeSolved() {
        solved = (0 until n).all { r -> (0 until n).all { c -> filled[r][c] == (picture[r][c] == 1) } }
        if (solved && state == State.PLAY) {
            state = if (pic >= pictures.size - 1) State.ALLDONE else State.SOLVED
            pushEnd?.invoke(if (state == State.ALLDONE)
                "ALL ${pictures.size} PICTURES SOLVED!\n\nthe gallery is complete\n\nTAP FOR MENU"
                else "PICTURE SOLVED!\n\npicture ${pic + 1}/${pictures.size}\n\nTAP FOR NEXT PICTURE")
            Log.i(TAG, "picture solved pic=$pic state=$state")
        }
    }

    private fun pushHud() {
        val tail = if (solved) "\nPICTURE SOLVED" else ""
        onHud("Picture ${pic + 1}/${pictures.size}  Mode: ${if (markMode) "MARK" else "FILL"}$tail")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.10f, 0.13f, 1f)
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
        uploadTexture(digitAtlas())
        pushHud()
    }

    /** Digits 0-9 in a 4x3 atlas, one image for all clue text. */
    private fun digitAtlas(): Bitmap {
        val cell = 64
        val bmp = Bitmap.createBitmap(cell * 5, cell * 3, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        for (d in 0..9) {
            val x = (d % 4) * cell + cell / 2f
            val y = (d / 4) * cell + cell / 2f + 15f
            c.drawText(d.toString(), x, y, paint)
        }
        // solid opaque white cell (col 4, row 0) for filled squares / marks / bars
        val solid = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        c.drawRect(4 * cell.toFloat(), 0f, 5 * cell.toFloat(), cell.toFloat(), solid)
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
        Log.i(TAG, "digit atlas uploaded ${bmp.width}x${bmp.height}")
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
        draw()
    }

    private fun uvDigit(d: Int): FloatArray {
        val cx = d % 4
        val cy = d / 4
        return floatArrayOf(cx / 5f, cy / 3f, 1f / 5f, 1f / 3f)
    }

    private val uvSolid = floatArrayOf(4f / 5f, 0f, 1f / 5f, 1f / 3f)

    private fun digitQuad(d: Int, cx: Float, cy: Float, size: Float, done: Boolean = false) {
        // completed clues turn green so progress is visible at a glance
        if (done) quadUV(cx, cy, size / 2f, size / 2f, uvDigit(d), 0.45f, 1f, 0.55f, 1f)
        else quadUV(cx, cy, size / 2f, size / 2f, uvDigit(d), 1f, 1f, 1f, 1f)
    }

    private fun quadUV(cx: Float, cy: Float, hw: Float, hh: Float,
                       uv: FloatArray, r: Float, g: Float, b: Float, a: Float) {
        val x0 = cx - hw; val x1 = cx + hw; val y0 = cy - hh; val y1 = cy + hh
        // screen top edge samples the cell's top (v), bottom edge v+vh
        vtx(x0, y1, uv[0], uv[1], r, g, b, a)
        vtx(x1, y1, uv[0] + uv[2], uv[1], r, g, b, a)
        vtx(x1, y0, uv[0] + uv[2], uv[1] + uv[3], r, g, b, a)
        vtx(x0, y1, uv[0], uv[1], r, g, b, a)
        vtx(x1, y0, uv[0] + uv[2], uv[1] + uv[3], r, g, b, a)
        vtx(x0, y0, uv[0], uv[1] + uv[3], r, g, b, a)
    }

    private fun vtx(x: Float, y: Float, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float) {
        posV.add(x); posV.add(y)
        uvV.add(u); uvV.add(v)
        colV.add(r); colV.add(g); colV.add(b); colV.add(a)
    }

    private fun xQuad(cx: Float, cy: Float, len: Float, thick: Float) {
        // X shape: two thin rotated quads -> distinct from the solid square
        val uv = uvSolid
        for (a in floatArrayOf(0.7853982f, -0.7853982f)) {
            val cos = kotlin.math.cos(a)
            val sin = kotlin.math.sin(a)
            val pts = arrayOf(
                Pair(-thick, -len), Pair(thick, -len), Pair(thick, len), Pair(-thick, len),
            ).map { (lx, ly) ->
                Pair(cx + lx * cos - ly * sin, cy + lx * sin + ly * cos)
            }
            val p = pts
            fun v(i: Int, u: Float, w: Float) { posV.add(p[i].first); posV.add(p[i].second); uvV.add(u); uvV.add(w); colV.add(1f); colV.add(0.6f); colV.add(0.2f); colV.add(1f) }
            v(0, uv[0], uv[1]); v(1, uv[0] + uv[2], uv[1]); v(2, uv[0] + uv[2], uv[1] + uv[3])
            v(0, uv[0], uv[1]); v(2, uv[0] + uv[2], uv[1] + uv[3]); v(3, uv[0], uv[1] + uv[3])
        }
    }

    private fun cellCenter(r: Int, c: Int): Pair<Float, Float> {
        return Pair(gridRect[0] + (c + 0.5f) * s, gridRect[1] - (r + 0.5f) * s)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear(); colV.clear()

        // grid background + lines
        val g = gridRect
        solidQuadBg((g[0] + g[2]) / 2f, (g[1] + g[3]) / 2f, (g[2] - g[0]) / 2f, (g[1] - g[3]) / 2f)
        for (i in 0..n) {
            val x = g[0] + i * s
            solidTinted(x, (g[1] + g[3]) / 2f, 0.006f, (g[1] - g[3]) / 2f, 0.42f, 0.45f, 0.54f)
            val y = g[1] - i * s
            solidTinted((g[0] + g[2]) / 2f, y, (g[2] - g[0]) / 2f, 0.006f, 0.42f, 0.45f, 0.54f)
        }

        // cells: filled = solid square, marked = X shape
        for (r in 0 until n) for (c in 0 until n) {
            val (x, y) = cellCenter(r, c)
            if (filled[r][c]) solidQuadFill(x, y, s * 0.40f, s * 0.40f)
            else if (marked[r][c]) xQuad(x, y, s * 0.34f, s * 0.06f)
        }

        // a clue counts as completed when the filled cells already satisfy it
        val rowDone = BooleanArray(n) { r ->
            runsOf(Array(n) { c -> if (filled[r][c]) 1 else 0 }).contentEquals(rowClues[r])
        }
        val colDone = BooleanArray(n) { c ->
            runsOf(Array(n) { r -> if (filled[r][c]) 1 else 0 }).contentEquals(colClues[c])
        }

        // row clues (reserved left band), right-aligned per row
        for (r in 0 until n) {
            val (_, y) = cellCenter(r, 0)
            val clue = rowClues[r]
            for (i in clue.indices.reversed()) {
                val x = g[0] - 0.09f - (clue.lastIndex - i) * 0.13f
                digitQuad(clue[i], x, y, 0.15f, rowDone[r])
            }
        }
        // column clues (reserved top band), bottom-aligned per column
        for (c in 0 until n) {
            val (x, _) = cellCenter(0, c)
            val clue = colClues[c]
            for (i in clue.indices.reversed()) {
                val y = g[1] + 0.12f + (clue.lastIndex - i) * 0.17f
                digitQuad(clue[i], x, y, 0.15f, colDone[c])
            }
        }

        // mode toggle bar
        solidQuadModeBar()

        uploadAndDraw()
    }

    private fun solidTinted(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        quadUV(cx, cy, hw, hh, uvSolid, r, g, b, 1f)
    }

    private fun solidQuadBg(cx: Float, cy: Float, hw: Float, hh: Float) = solidTinted(cx, cy, hw, hh, 0.16f, 0.16f, 0.20f)
    private fun solidQuadFill(cx: Float, cy: Float, hw: Float, hh: Float) = solidTinted(cx, cy, hw, hh, 0.35f, 0.75f, 0.45f)
    private fun solidQuadModeBar() {
        val mb = modeBar
        val r = if (markMode) 0.8f else 0.3f
        val g = if (markMode) 0.5f else 0.6f
        val b = if (markMode) 0.2f else 0.8f
        solidTinted(0f, (mb[1] + mb[3]) / 2f, (mb[2] - mb[0]) / 2f, (mb[1] - mb[3]) / 2f, r, g, b)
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
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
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
        const val TAG = "PocketNonogram"
        val MENU_TEXT = "POCKET NONOGRAM\n\n" +
            "tap a square to fill it\n" +
            "Tap the bar to switch modes\n" +
            "clues show runs per row and column\n" +
            "3 pictures to reveal\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
