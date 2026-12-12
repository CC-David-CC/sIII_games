package com.ksu.phonegames.word_trail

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
 * 10 Word Trail: 4x4 letter board. Continuous drags become an ordered list of
 * cells (8-neighbor adjacency, each cell once, repeated samples in the same
 * cell ignored); a connected highlight runs through the centers. The path is
 * checked on release; found words count once; the highlight clears each try.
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

    private val n = 4
    // ACE on the main diagonal, DOG across row 0, TOP across row 3
    private val board = arrayOf(
        charArrayOf('A', 'D', 'O', 'G'),
        charArrayOf('K', 'C', 'M', 'S'),
        charArrayOf('B', 'L', 'E', 'Q'),
        charArrayOf('T', 'O', 'P', 'Z'),
    )
    // each round has its own board and target list; words verified offline
    // with an adjacent-cell search (every round contains a bending path)
    private val wordSets = listOf(
        listOf("ACE", "DOG", "BAT"),
        listOf("BEAN", "TOP", "ANT"),
        listOf("STAR", "SUN", "RAN"),
        listOf("GATE", "GONE", "ORE"),
    )

    private fun targetWords() = wordSets[(level - 1).coerceIn(0, wordSets.size - 1)]
    private val found = ArrayList<String>()
    override var pushEnd: ((String?) -> Unit)? = null
    var level = 1
    private var endKind = 0
    private var menu = true
    private var paused = false
    val maxLevel = 4
    override val isPlaying: Boolean get() = !menu && endKind == 0 && !paused
    override val isPaused: Boolean get() = !menu && endKind == 0 && paused
    override val inMenu: Boolean get() = menu
    private val boards = arrayOf(
        arrayOf(charArrayOf('A', 'C', 'E', 'T'), charArrayOf('D', 'O', 'G', 'S'),
            charArrayOf('K', 'B', 'A', 'N'), charArrayOf('O', 'P', 'T', 'Z')),
        arrayOf(charArrayOf('B', 'E', 'A', 'T'), charArrayOf('O', 'T', 'N', 'E'),
            charArrayOf('P', 'D', 'T', 'G'), charArrayOf('Z', 'Q', 'M', 'K')),
        arrayOf(charArrayOf('S', 'T', 'A', 'R'), charArrayOf('U', 'D', 'N', 'E'),
            charArrayOf('N', 'P', 'G', 'S'), charArrayOf('D', 'K', 'Q', 'T')),
        arrayOf(charArrayOf('G', 'A', 'T', 'E'), charArrayOf('O', 'N', 'D', 'S'),
            charArrayOf('R', 'E', 'P', 'Y'), charArrayOf('W', 'H', 'M', 'B')),
    )

    private fun applyBoard(idx: Int) {
        val src = boards[idx.coerceIn(0, boards.size - 1)]
        for (r in 0 until n) for (c in 0 until n) board[r][c] = src[r][c]
    }

    private val cs = 2f / n
    private val gridTop = 0.9f

    private val path = ArrayList<IntArray>()   // ordered [row, col]
    private var dragging = false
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

    private fun cellCenter(r: Int, c: Int): Pair<Float, Float> {
        return Pair(-1f + (c + 0.5f) * cs, gridTop - (r + 0.5f) * cs)
    }

    private fun cellAt(gx: Float, gy: Float): IntArray? {
        // rectangle check BEFORE converting: a tap above or beside the board
        // must not truncate toward zero into row/column 0
        if (gx < -1f || gx > 1f || gy > gridTop || gy < gridTop - n * cs) return null
        val c = ((gx + 1f) / cs).toInt().coerceIn(0, n - 1)
        val r = ((gridTop - gy) / cs).toInt().coerceIn(0, n - 1)
        return intArrayOf(r, c)
    }

    fun resetClock() { lastNanos = 0L }

    // drill hooks: start a specific round and trace words programmatically
    var drillMode = false

    fun debugRound(nlv: Int) {
        level = nlv.coerceIn(1, maxLevel)
        endKind = 0
        menu = false
        paused = false
        applyBoard(level - 1)
        found.clear()
        path.clear()
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "debug round=$level words=${targetWords()}")
    }

    fun debugTrace(spec: String) {
        for (w in spec.split(",")) {
            val word = w.trim().uppercase()
            val p = findPath(word)
            if (p == null) {
                Log.w(TAG, "debugTrace: no adjacent path for $word")
                continue
            }
            val (x0, y0) = cellCenter(p[0][0], p[0][1])
            touchDown(x0, y0)
            for (i in 1 until p.size) {
                val (x, y) = cellCenter(p[i][0], p[i][1])
                touchMove(x, y)
            }
            val (xe, ye) = cellCenter(p.last()[0], p.last()[1])
            touchUp(xe, ye)
        }
    }

    // adjacent-cell search used to prove a word is traceable on this board
    private fun findPath(word: String): List<IntArray>? {
        fun dfs(r: Int, c: Int, i: Int, seen: Set<Int>): List<IntArray>? {
            if (board[r][c] != word[i]) return null
            if (i == word.length - 1) return listOf(intArrayOf(r, c))
            for (dr in -1..1) for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr; val nc = c + dc
                if (nr !in 0 until n || nc !in 0 until n) continue
                val key = nr * n + nc
                if (key in seen) continue
                val p = dfs(nr, nc, i + 1, seen + key)
                if (p != null) return listOf(intArrayOf(r, c)) + p
            }
            return null
        }
        for (r in 0 until n) for (c in 0 until n) {
            val p = dfs(r, c, 0, emptySet())
            if (p != null) return p
        }
        return null
    }

    private fun startGame() {
        menu = false
        paused = false
        level = 1
        endKind = 0
        applyBoard(level - 1)
        found.clear()
        path.clear()
        pushEnd?.invoke(null)
        pushHud()
        Log.i(TAG, "startGame")
    }

    override fun togglePause() {
        if (menu || endKind != 0) return
        cancelTrace()
        paused = !paused
        pushEnd?.invoke(if (paused) PAUSE_TEXT else null)
        Log.i(TAG, if (paused) "pause" else "resume")
    }

    override fun showMenu() {
        menu = true
        paused = false
        level = 1
        endKind = 0
        applyBoard(0)
        found.clear()
        path.clear()
        pushEnd?.invoke(MENU_TEXT)
        pushHud()
        Log.i(TAG, "menu shown")
    }

    fun cancelTrace() {
        dragging = false
        path.clear()
    }

    fun touchDown(gx: Float, gy: Float) {
        if (menu) { startGame(); return }
        if (paused) {
            paused = false
            pushEnd?.invoke(null)
            Log.i(TAG, "resume")
            return
        }
        if (endKind != 0) {
            if (endKind == 1) {
                if (level >= maxLevel) { showMenu(); return }
                level++
            }
            endKind = 0
            applyBoard(level - 1)
            found.clear()
            path.clear()
            pushEnd?.invoke(null)
            pushHud()
            Log.i(TAG, "next round level=$level")
            return
        }
        val cell = cellAt(gx, gy)
        if (cell == null) {
            Log.i(TAG, "touch start ignored: outside grid")
            return
        }
        dragging = true
        path.clear()
        path.add(cell)
        Log.i(TAG, "drag start at (${cell[0]},${cell[1]}) '${board[cell[0]][cell[1]]}'")
    }

    fun touchMove(gx: Float, gy: Float) {
        if (!dragging || paused) return
        val cell = cellAt(gx, gy) ?: return
        val last = path.last()
        if (last[0] == cell[0] && last[1] == cell[1]) return   // repeated sample in same cell
        if (path.any { it[0] == cell[0] && it[1] == cell[1] }) return
        val dr = cell[0] - last[0]
        val dc = cell[1] - last[1]
        if (Math.abs(dr) > 1 || Math.abs(dc) > 1) {
            Log.i(TAG, "jump ignored: (${last[0]},${last[1]}) -> (${cell[0]},${cell[1]})")
            return
        }
        path.add(cell)
        Log.i(TAG, "path append (${cell[0]},${cell[1]}) '${board[cell[0]][cell[1]]}' len=${path.size}")
    }

    fun touchUp(gx: Float, gy: Float) {
        if (!dragging || paused) return
        touchMove(gx, gy)
        dragging = false
        val letters = StringBuilder()
        for (cell in path) letters.append(board[cell[0]][cell[1]])
        val word = letters.toString()
        if (targetWords().contains(word)) {
            if (found.contains(word)) {
                Log.i(TAG, "word $word already found, counts once")
            } else {
                found.add(word)
                Log.i(TAG, "word found: $word  (${found.size}/${targetWords().size})")
            }
        } else {
            Log.i(TAG, "path '$word' is not a listed word")
        }
        path.clear()   // clear highlight for the next attempt
        pushHud()
        if (endKind == 0 && found.size == targetWords().size) {
            endKind = 1
            Log.i(TAG, "ROUND $level COMPLETE words=${found.size}")
            pushEnd?.invoke(if (level >= maxLevel)
                "TRAIL COMPLETE!\n\nall $maxLevel rounds done\n\nTAP FOR MENU"
                else "ROUND $level COMPLETE!\nwords: ${found.joinToString(" ")}" +
                "\n\nTAP FOR ROUND ${level + 1}")
        }
    }

    private fun pushHud() {
        val remaining = targetWords().filterNot { it in found }
        val hint = if (remaining.isEmpty()) "All words found!" else "Find   " + remaining.joinToString("   ")
        onHud("Round $level/4   Found ${found.size}/${targetWords().size}\n$hint")
    }

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        GLES20.glClearColor(0.07f, 0.09f, 0.07f, 1f)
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
        uploadTexture(letterAtlas())
        Log.i(TAG, "board words: ${targetWords()}")
        pushHud()
    }

    /** A-Z glyphs in one atlas image (6x5 cells of 64px). */
    private fun letterAtlas(): Bitmap {
        val cell = 64
        val bmp = Bitmap.createBitmap(cell * 6, cell * 5, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 40f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        for (i in 0 until 26) {
            val x = (i % 6) * cell + cell / 2f
            val y = (i / 6) * cell + cell / 2f + 14f
            c.drawText(('A' + i).toString(), x, y, paint)
        }
        val solid = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        c.drawRect(5 * cell.toFloat(), 4 * cell.toFloat(), 6 * cell.toFloat(), 5 * cell.toFloat(), solid)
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
        Log.i(TAG, "letter atlas uploaded ${bmp.width}x${bmp.height}")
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

    private val atlasCols = 6
    private val atlasRows = 5

    private fun uvLetter(ch: Char): FloatArray {
        val i = ch - 'A'
        return floatArrayOf((i % atlasCols).toFloat() / atlasCols, (i / atlasCols).toFloat() / atlasRows,
            1f / atlasCols, 1f / atlasRows)
    }

    private val uvSolid = floatArrayOf(5f / atlasCols, 4f / atlasRows, 1f / atlasCols, 1f / atlasRows)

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

    private fun linkQuad(x0: Float, y0: Float, x1: Float, y1: Float, thick: Float,
                         r: Float, g: Float, b: Float) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (len < 0.001f) return
        val nx = -dy / len * thick
        val ny = dx / len * thick
        vtx(x0 - nx, y0 - ny, uvSolid[0], uvSolid[1], r, g, b, 1f)
        vtx(x1 - nx, y1 - ny, uvSolid[0] + uvSolid[2], uvSolid[1], r, g, b, 1f)
        vtx(x1 + nx, y1 + ny, uvSolid[0] + uvSolid[2], uvSolid[1] + uvSolid[3], r, g, b, 1f)
        vtx(x0 - nx, y0 - ny, uvSolid[0], uvSolid[1], r, g, b, 1f)
        vtx(x1 + nx, y1 + ny, uvSolid[0] + uvSolid[2], uvSolid[1] + uvSolid[3], r, g, b, 1f)
        vtx(x0 + nx, y0 + ny, uvSolid[0], uvSolid[1] + uvSolid[3], r, g, b, 1f)
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); uvV.clear(); colV.clear()
        val snap = ArrayList(path)

        // board cells + letters
        for (r in 0 until n) for (c in 0 until n) {
            val (x, y) = cellCenter(r, c)
            quadUV(x, y, cs / 2f - 0.015f, cs / 2f - 0.015f, uvSolid, 0.16f, 0.20f, 0.18f, 1f)
            val foundHere = snap.any { it[0] == r && it[1] == c }
            quadUV(x, y, cs * 0.30f, cs * 0.30f, uvLetter(board[r][c]),
                if (foundHere) 1f else 0.9f, if (foundHere) 0.95f else 0.9f, 0.6f, 1f)
        }

        // connected highlight through path centers
        for (i in 0 until snap.size - 1) {
            val (x0, y0) = cellCenter(snap[i][0], snap[i][1])
            val (x1, y1) = cellCenter(snap[i + 1][0], snap[i + 1][1])
            linkQuad(x0, y0, x1, y1, 0.035f, 0.95f, 0.75f, 0.25f)
        }
        for (cell in snap) {
            val (x, y) = cellCenter(cell[0], cell[1])
            quadUV(x, y, 0.09f, 0.09f, uvSolid, 0.95f, 0.75f, 0.25f, 0.55f)
        }

        uploadAndDraw()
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
        const val TAG = "WordTrail"
        val MENU_TEXT = "WORD TRAIL\n\n" +
            "drag through neighboring letters\n" +
            "to spell each listed word\n" +
            "4 rounds of boards\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
