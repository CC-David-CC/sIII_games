package com.ksu.phonegames.sliding_picture

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

/** One picture (192x192) split into nine 64px regions; each tile keeps its own region UV. */
object PictureAtlas {
    const val SIZE = 192
    const val CELL = 64

    // three visually distinct pictures, one per level
    fun build(which: Int): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (which.coerceIn(0, 2)) {
            0 -> landscape(c, paint)
            1 -> night(c, paint)
            else -> sea(c, paint)
        }

        // region grid lines so tiles are visibly distinct
        paint.shader = null
        paint.color = Color.rgb(20, 20, 20)
        paint.strokeWidth = 2f
        paint.style = Paint.Style.STROKE
        for (i in 1..2) {
            c.drawLine(i * CELL.toFloat(), 0f, i * CELL.toFloat(), SIZE.toFloat(), paint)
            c.drawLine(0f, i * CELL.toFloat(), SIZE.toFloat(), i * CELL.toFloat(), paint)
        }
        return bmp
    }

    private fun landscape(c: Canvas, paint: Paint) {
        paint.shader = LinearGradient(0f, 0f, 0f, 128f,
            Color.rgb(70, 130, 220), Color.rgb(180, 220, 250), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, SIZE.toFloat(), 128f, paint)
        paint.shader = null
        paint.color = Color.rgb(255, 220, 80)
        c.drawCircle(150f, 42f, 22f, paint)
        paint.color = Color.rgb(90, 160, 90)
        c.drawCircle(40f, 150f, 60f, paint)
        paint.color = Color.rgb(60, 130, 70)
        c.drawCircle(150f, 160f, 70f, paint)
        paint.color = Color.rgb(120, 90, 60)
        c.drawRect(0f, 176f, SIZE.toFloat(), SIZE.toFloat(), paint)
    }

    private fun night(c: Canvas, paint: Paint) {
        paint.shader = LinearGradient(0f, 0f, 0f, SIZE.toFloat(),
            Color.rgb(10, 12, 40), Color.rgb(40, 45, 90), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), paint)
        paint.shader = null
        paint.color = Color.WHITE
        val stars = listOf(20f to 30f, 60f to 14f, 100f to 40f, 130f to 20f,
            170f to 50f, 40f to 70f, 90f to 80f, 150f to 95f)
        for ((x, y) in stars) c.drawCircle(x, y, 2.5f, paint)
        paint.color = Color.rgb(240, 240, 220)
        c.drawCircle(150f, 45f, 24f, paint)
        paint.color = Color.rgb(200, 200, 185)
        c.drawCircle(143f, 38f, 5f, paint)
        c.drawCircle(157f, 52f, 4f, paint)
        paint.color = Color.rgb(30, 60, 70)
        val m1 = android.graphics.Path()
        m1.moveTo(0f, SIZE.toFloat()); m1.lineTo(60f, 90f); m1.lineTo(120f, SIZE.toFloat()); m1.close()
        c.drawPath(m1, paint)
        paint.color = Color.rgb(20, 45, 60)
        val m2 = android.graphics.Path()
        m2.moveTo(70f, SIZE.toFloat()); m2.lineTo(140f, 80f); m2.lineTo(210f, SIZE.toFloat()); m2.close()
        c.drawPath(m2, paint)
    }

    private fun sea(c: Canvas, paint: Paint) {
        paint.shader = LinearGradient(0f, 0f, 0f, 96f,
            Color.rgb(250, 180, 120), Color.rgb(250, 220, 160), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, SIZE.toFloat(), 96f, paint)
        paint.shader = null
        paint.color = Color.rgb(255, 160, 60)
        c.drawCircle(96f, 78f, 18f, paint)
        paint.color = Color.rgb(40, 110, 160)
        c.drawRect(0f, 96f, SIZE.toFloat(), 150f, paint)
        paint.color = Color.rgb(255, 210, 120)
        c.drawRect(88f, 96f, 104f, 150f, paint)
        paint.color = Color.rgb(230, 200, 140)
        c.drawRect(0f, 150f, SIZE.toFloat(), SIZE.toFloat(), paint)
        paint.color = Color.WHITE
        val sail = android.graphics.Path()
        sail.moveTo(140f, 96f); sail.lineTo(140f, 68f); sail.lineTo(154f, 96f); sail.close()
        c.drawPath(sail, paint)
        paint.color = Color.rgb(90, 50, 30)
        c.drawRect(130f, 96f, 158f, 103f, paint)
    }
}
