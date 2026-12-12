package com.ksu.phonegames.memory_pairs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * One texture atlas containing the card back (cell 0) and eight silhouettes
 * (cells 1-8) in a 4x3 grid of 64px cells. Cards and backs are drawn from
 * UV rectangles into this single texture.
 */
object CardAtlas {
    const val COLS = 4
    const val ROWS = 3
    const val CELL = 64
    val WIDTH = COLS * CELL
    val HEIGHT = ROWS * CELL

    fun build(): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.WHITE
        }

        fun cell(i: Int): Pair<Float, Float> {
            return Pair((i % COLS) * CELL.toFloat(), (i / COLS) * CELL.toFloat())
        }

        // cell 0: card back
        run {
            val (x, y) = cell(0)
            fill.color = Color.rgb(30, 60, 130)
            c.drawRect(x, y, x + CELL, y + CELL, fill)
            stroke.color = Color.rgb(120, 170, 255)
            c.drawRect(x + 6, y + 6, x + CELL - 6, y + CELL - 6, stroke)
            c.drawLine(x + 6, y + 6, x + CELL - 6, y + CELL - 6, stroke)
            c.drawLine(x + CELL - 6, y + 6, x + 6, y + CELL - 6, stroke)
        }

        // cells 1-8: silhouettes (white on colored field)
        val bg = intArrayOf(
            Color.rgb(150, 40, 40), Color.rgb(40, 120, 60), Color.rgb(140, 110, 30),
            Color.rgb(90, 50, 130), Color.rgb(40, 110, 130), Color.rgb(130, 60, 100),
            Color.rgb(190, 70, 120), Color.rgb(70, 80, 170),
        )
        for (s in 1..8) {
            val (x, y) = cell(s)
            fill.color = bg[s - 1]
            c.drawRect(x, y, x + CELL, y + CELL, fill)
            fill.color = Color.WHITE
            stroke.color = Color.WHITE
            val cx = x + CELL / 2f
            val cy = y + CELL / 2f
            when (s) {
                1 -> c.drawCircle(cx, cy, 16f, fill)                       // circle
                2 -> c.drawRect(cx - 14, cy - 14, cx + 14, cy + 14, fill)  // square
                3 -> c.drawTrianglePath(cx, cy, fill)                      // triangle
                4 -> c.drawDiamond(cx, cy, fill)                           // diamond
                5 -> c.drawStar(cx, cy, fill)                              // star
                6 -> c.drawCross(cx, cy, fill)                             // cross
                7 -> c.drawHeart(cx, cy, fill)                             // heart
                8 -> c.drawRing(cx, cy, fill)                              // ring
            }
        }
        return bmp
    }

    private fun Canvas.drawTrianglePath(cx: Float, cy: Float, p: Paint) {
        val path = android.graphics.Path()
        path.moveTo(cx, cy - 18f)
        path.lineTo(cx + 18f, cy + 14f)
        path.lineTo(cx - 18f, cy + 14f)
        path.close()
        this.drawPath(path, p)
    }

    private fun Canvas.drawDiamond(cx: Float, cy: Float, p: Paint) {
        val path = android.graphics.Path()
        path.moveTo(cx, cy - 18f)
        path.lineTo(cx + 14f, cy)
        path.lineTo(cx, cy + 18f)
        path.lineTo(cx - 14f, cy)
        path.close()
        this.drawPath(path, p)
    }

    private fun Canvas.drawStar(cx: Float, cy: Float, p: Paint) {
        val path = android.graphics.Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 18f else 8f
            val a = Math.toRadians((i * 36 - 90).toDouble())
            val px = cx + (r * Math.cos(a)).toFloat()
            val py = cy + (r * Math.sin(a)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        this.drawPath(path, p)
    }

    private fun Canvas.drawHeart(cx: Float, cy: Float, p: Paint) {
        val path = android.graphics.Path()
        path.moveTo(cx, cy + 16f)
        path.cubicTo(cx - 24f, cy - 2f, cx - 12f, cy - 20f, cx, cy - 7f)
        path.cubicTo(cx + 12f, cy - 20f, cx + 24f, cy - 2f, cx, cy + 16f)
        path.close()
        this.drawPath(path, p)
    }

    private fun Canvas.drawRing(cx: Float, cy: Float, p: Paint) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG)
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = 9f
        ring.color = p.color
        this.drawCircle(cx, cy, 13f, ring)
    }

    private fun Canvas.drawCross(cx: Float, cy: Float, p: Paint) {
        this.drawRect(cx - 5, cy - 16, cx + 5, cy + 16, p)
        this.drawRect(cx - 16, cy - 5, cx + 16, cy + 5, p)
    }
}
