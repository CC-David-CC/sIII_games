package com.ksu.phonegames.core.mesh

import android.opengl.GLES20.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Colored triangles with interleaved positions and RGB at attribute locations 0 and 1. Forward is local -Z. */
data class V(val x: Double, val y: Double, val z: Double)

class Mesh internal constructor(private val data: FloatArray) {
    private var buffer = 0

    fun upload() {
        val buffers = IntArray(1)
        glGenBuffers(1, buffers, 0)
        buffer = buffers[0]
        glBindBuffer(GL_ARRAY_BUFFER, buffer)
        val source = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        source.put(data).rewind()
        glBufferData(GL_ARRAY_BUFFER, data.size * 4, source, GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER, 0)
    }

    fun draw() {
        glBindBuffer(GL_ARRAY_BUFFER, buffer)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
        glDrawArrays(GL_TRIANGLES, 0, data.size / 6)
    }

    fun dispose() {
        if (buffer != 0) glDeleteBuffers(1, intArrayOf(buffer), 0)
        buffer = 0
    }
}

class Model {
    private var vertices = FloatArray(16384)
    private var length = 0
    fun mesh() = Mesh(vertices.copyOf(length))

    private fun vertex(p: V, rgb: Int, light: Double) {
        if (length + 6 > vertices.size) vertices = vertices.copyOf(vertices.size * 2)
        vertices[length++] = p.x.toFloat()
        vertices[length++] = p.y.toFloat()
        vertices[length++] = p.z.toFloat()
        vertices[length++] = ((rgb shr 16 and 255) * light / 255).toFloat()
        vertices[length++] = ((rgb shr 8 and 255) * light / 255).toFloat()
        vertices[length++] = ((rgb and 255) * light / 255).toFloat()
    }

    fun tri(a: V, b: V, c: V, color: Int, light: Double = 1.0) {
        vertex(a, color, light)
        vertex(b, color, light)
        vertex(c, color, light)
    }

    fun quad(a: V, b: V, c: V, d: V, color: Int, light: Double = 1.0) {
        tri(a, b, c, color, light)
        tri(a, c, d, color, light)
    }

    /** A pair of elliptical rings forms body panels, trees and mountain ridges. */
    fun taper(x: Double, z: Double, y: Double, height: Double,
              rx: Double, rz: Double, top: Double, color: Int, sides: Int = 8) {
        fun ring(i: Int, scale: Double, h: Double): V {
            val a = (i + 0.5) * 2 * PI / sides
            return V(x + cos(a) * rx * scale, y + h, z + sin(a) * rz * scale)
        }
        for (i in 0 until sides) {
            val a = ring(i, 1.0, 0.0)
            val b = ring(i + 1, 1.0, 0.0)
            val c = ring(i + 1, top, height)
            val d = ring(i, top, height)
            val light = 0.78 + 0.18 * cos((i + 1) * 2 * PI / sides + 1)
            if (top == 0.0) tri(a, b, c, color, light)
            else {
                quad(a, b, c, d, color, light)
                tri(c, d, V(x, y + height, z), color)
            }
        }
    }

    fun box(x: Double, y: Double, z: Double, w: Double, h: Double, depth: Double, color: Int) {
        val base = arrayOf(V(x-w, y, z-depth), V(x+w, y, z-depth), V(x+w, y, z+depth), V(x-w, y, z+depth))
        val top = base.map { it.copy(y = y+h) }
        for (i in 0..3) {
            val j = (i+1)%4
            quad(base[i], base[j], top[j], top[i], color, 0.65 + 0.09 * i)
        }
        quad(top[0], top[1], top[2], top[3], color)
    }
}
