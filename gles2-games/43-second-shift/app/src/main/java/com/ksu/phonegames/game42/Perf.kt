package com.ksu.phonegames.game42

import android.opengl.GLES20
import android.os.Debug
import android.util.Log
import kotlin.math.roundToInt

/**
 * Same telemetry in both APKs. The GL thread reports CPU work up to submission.
 * Android's SurfaceFlinger provides display timing, independently, over ADB.
 */
internal class Perf {
    private val tag = "G43Perf"
    private val batch = StringBuilder(3200)
    private val digits = CharArray(20)
    private var surfaceInfo = ""
    private var serial = 0L
    private var nextSample = 0L

    @Synchronized fun surface(width: Int, height: Int) {
        val vendor = GLES20.glGetString(GLES20.GL_VENDOR)
        val renderer = GLES20.glGetString(GLES20.GL_RENDERER)
        val version = GLES20.glGetString(GLES20.GL_VERSION)
        surfaceInfo = "GL ${System.nanoTime()} $width $height $vendor | $renderer | $version"
        Log.i(tag, surfaceInfo)
    }

    @Synchronized fun event(text: String) {
        Log.i(tag, "E ${System.nanoTime()} $text")
    }

    @Synchronized fun start() {
        flush()
        Log.i(tag, "START ${System.nanoTime()}")
    }

    @Synchronized fun end() {
        val ns = System.nanoTime()
        flush()
        Log.i(tag, "END $ns")
    }

    // Avoid temporary strings on older ART versions. Values in our telemetry
    // are bounded physical measurements or counters, never Long.MIN_VALUE.
    private fun number(value: Long) {
        batch.append(' ')
        if (value < 0) batch.append('-')
        var n = if (value < 0) -value else value
        var i = digits.size
        do {
            digits[--i] = ('0'.code + (n % 10).toInt()).toChar()
            n /= 10
        } while (n > 0)
        batch.append(digits, i, digits.size - i)
    }

    @Synchronized fun frame(tick: Long, simUs: Long, drawUs: Long, dropNs: Long,
                            mode: String, traffic: Int, x: Double, y: Double,
                            z: Double, speed: Double, objects: Int, triangles: Int,
                            calls: Int, deck: Int = 0, flags: Int = 0,
                            blend: Double = -1.0) {
        val now = System.nanoTime()
        if (batch.isNotEmpty()) batch.append('\n')
        batch.append('F')
        number(now)
        number(tick)
        number(++serial)
        number(simUs)
        number(drawUs)
        number(dropNs)
        batch.append(' ').append(mode)
        number(traffic.toLong())
        number((x * 100).roundToInt().toLong())
        number((y * 100).roundToInt().toLong())
        number((z * 100).roundToInt().toLong())
        number((speed * 100).roundToInt().toLong())
        number(objects.toLong())
        number(triangles.toLong())
        number(calls.toLong())
        number(deck.toLong())
        number(flags.toLong())
        number((blend * 1_000_000).roundToInt().toLong())
        if (batch.length >= 2000 || serial % 10 == 0L) flush()
        if (now >= nextSample) {
            nextSample = now + 10_000_000_000L
            Log.i(tag, surfaceInfo)
            val bytes = Debug.getRuntimeStat("art.gc.bytes-allocated")
            val gc = Debug.getRuntimeStat("art.gc.gc-count")
            val gcMs = Debug.getRuntimeStat("art.gc.gc-time")
            val heap = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
            Log.i(tag, "ART $now $bytes $gc $gcMs $heap")
        }
    }

    @Synchronized fun flush() {
        if (batch.isNotEmpty()) {
            Log.i(tag, batch.toString())
            batch.setLength(0)
        }
    }
}
