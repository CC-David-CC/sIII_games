package com.ksu.phonegames.kart_time

import android.opengl.GLES20.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Colored triangles baked once per circuit, in meters. Forward is local -Z. */
private data class V(val x: Double, val y: Double, val z: Double)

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

private class Model {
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

    fun tire(x: Double, z: Double) {
        val side = sign(x)
        fun rim(i: Int, dx: Double, r: Double): V {
            val a = i * PI / 6
            return V(x + dx * side, 0.15 + cos(a) * r, z + sin(a) * r)
        }
        for (i in 0 until 12) {
            quad(rim(i, -0.085, 0.15), rim(i+1, -0.085, 0.15), rim(i+1, 0.085, 0.15),
                rim(i, 0.085, 0.15), if (i % 2 == 0) 0x222539 else 0x15182a)
            quad(rim(i, 0.085, 0.15), rim(i+1, 0.085, 0.15), rim(i+1, 0.085, 0.085),
                rim(i, 0.085, 0.085), 0x121628)
            tri(rim(i, 0.085, 0.085), rim(i+1, 0.085, 0.085), rim(i, 0.086, 0.0), 0xf1b43e)
        }
    }
}

internal fun kartMesh(): Mesh = Model().apply {
    val red = 0xf93937
    val dark = 0x191e32
    taper(0.0, 0.0, 0.016, 0.001, 0.48, 0.6, 1.0, 0x242636, 16)
    box(0.0, 0.10, 0.0, 0.25, 0.12, 0.44, dark)
    taper(0.0, -0.13, 0.16, 0.15, 0.34, 0.40, 0.74, red)
    box(0.0, 0.22, 0.07, 0.18, 0.18, 0.16, 0x164880)
    for (side in listOf(-1.0, 1.0)) {
        for (z in listOf(-0.29, 0.29)) tire(side * 0.32, z)
        box(side * 0.28, 0.14, 0.0, 0.1, 0.13, 0.13, red)
        box(side * 0.2, 0.19, 0.36, 0.024, 0.23, 0.026, dark)
        box(side * 0.18, 0.145, 0.444, 0.054, 0.052, 0.012, 0xff7142)
    }
    box(0.0, 0.4, 0.362, 0.38, 0.05, 0.074, red)
    box(0.0, 0.398, 0.362, 0.055, 0.054, 0.078, 0xfff3cc)
    taper(0.0, 0.03, 0.39, 0.15, 0.15, 0.16, 1.22, 0xffc12b, 12)
    taper(0.0, 0.03, 0.54, 0.067, 0.184, 0.2, 1.0, dark, 12)
    taper(0.0, 0.03, 0.607, 0.09, 0.184, 0.2, 0.65, 0xffdb43, 12)
    taper(0.0, 0.03, 0.697, 0.016, 0.12, 0.13, 0.45, 0xffeb85, 12)
}.mesh()

private fun Circuit.Point.at(offset: Double, y: Double) = V(edgeX(offset), y, edgeZ(offset))

internal fun landscape(track: Circuit, level: Int): Mesh = Model().apply {
    val grass = intArrayOf(0x48ad85, 0xe19962, 0x70a55d)[level]
    val rock = intArrayOf(0x4a7890, 0xcd6445, 0x407578)[level]
    val water = intArrayOf(0x30a9c2, 0xd6905d, 0x489a91)[level]
    val white = 0xfff4d9
    val red = 0xf14943
    quad(V(-110.0,-0.1,-110.0),V(110.0,-0.1,-110.0),V(110.0,-0.1,110.0),V(-110.0,-0.1,110.0),water)
    for (i in 0 until 32) {
        val a = i * PI / 16
        val height = 8.0 + 11 * (0.5 + 0.5*sin(31.7*i))
        taper(73*cos(a), 73*sin(a), -0.3, height, 16.0, 17.0, if (level == 1) 0.5 else 0.02, rock, 6)
    }
    for (i in track.points.indices) {
        val a = track.points[i]
        val b = track.points[(i+1) % track.points.size]
        fun strip(left: Double, right: Double, y: Double, color: Int) {
            quad(a.at(left,y), b.at(left,y), b.at(right,y), a.at(right,y), color)
        }
        strip(-Circuit.ROAD, Circuit.ROAD, 0.0, if (i%8 < 4) 0x55596a else 0x535767)
        if (i%7 < 3) strip(-0.035, 0.035, 0.009, 0xc3c4c5)
        for (side in listOf(-1.0, 1.0)) {
            val wall = Circuit.RAIL * side
            val band = if (i%6 < 3) red else white
            strip(2.1*side, Circuit.ROAD*side, 0.009, white)
            strip(Circuit.ROAD*side, Circuit.CURB*side, 0.0, band)
            strip(Circuit.CURB*side, wall, 0.0, grass)
            strip(wall, 4.1*side, -0.015, grass)
            quad(a.at(wall,0.0), b.at(wall,0.0), b.at(wall,0.47), a.at(wall,0.47),
                if (i%12 < 6) 0x26354c else 0x394c66)
            quad(a.at(wall,0.47), b.at(wall,0.47), b.at(wall+side*0.13,0.47),
                a.at(wall+side*0.13,0.47), band)
            if (i%9 == 0) {
                val p = a.at((5.1 + sin(i * 2.7))*side, 0.0)
                val near = track.points[track.nearest(p.x,p.z)]
                if (hypot(near.x-p.x,near.z-p.z) < 4.0) continue
                val h = 1.5 + 0.7*cos(i * 4.2)
                when (level) {
                    0 -> {
                        taper(p.x,p.z,-0.12,h,0.12,0.12,0.8,0x354765)
                        val tip = p.copy(y = h)
                        tri(tip, tip.copy(y=h-0.8), V(p.x+0.78,h-0.22,p.z+0.4),
                            if (i%2==0) 0xff844c else 0xffe569)
                    }
                    1 -> taper(p.x,p.z,-0.15,h*1.7,0.85,0.95,0.6,rock,6)
                    2 -> {
                        taper(p.x,p.z,-0.11,0.96,0.18,0.18,1.0,0x694938)
                        taper(p.x,p.z,0.65,h*1.6,0.98,0.98,0.0,0x145f54,7)
                        taper(p.x,p.z,1.4,h*1.4,0.74,0.74,0.0,0x268263,7)
                    }
                }
            }
        }
    }
    for ((index, gate) in track.gates.withIndex()) {
        val paint = if (index == 0) white else 0xffca48
        for (side in listOf(-1.0, 1.0)) {
            val p = gate.at(3.18 * side, 0.0)
            box(p.x,0.0,p.z,0.085,2.4,0.085,paint)
        }
        for (tile in 0 until 16) {
            val x = (tile - 8)*0.275
            for (row in 0..1) {
                val z = row*0.275
                fun corner(dx: Double, dz: Double) = V(gate.edgeX(x+dx)+gate.forwardX*(z+dz),
                    0.012, gate.edgeZ(x+dx)+gate.forwardZ*(z+dz))
                quad(corner(0.0,0.0), corner(0.275,0.0), corner(0.275,0.275), corner(0.0,0.275),
                    if ((tile+row)%2 == 0) paint else 0x222738)
            }
        }
    }
}.mesh()
