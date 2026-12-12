package com.ksu.phonegames.beat_lanes

import com.ksu.phonegames.core.Session
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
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
import kotlin.math.exp
import kotlin.math.PI
import kotlin.math.sin

class GameRenderer(private val onHud: (String) -> Unit) : GLSurfaceView.Renderer, Session {

    private val vertexShaderCode = """
        uniform mat4 uMvp;
        attribute vec2 vPosition;
        attribute vec3 vColor;
        varying vec3 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMvp * vec4(vPosition, 0.0, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec3 vColorVar;
        void main() {
            gl_FragColor = vec4(vColorVar, 1.0);
        }
    """.trimIndent()

    private class Note(val t: Float, val lane: Int) {
        var judged = false
        var missed = false
        var drumLogged = false
    }

    private val chart = ArrayList<Note>()
    private var trackLen = 24f
    private val strikeY = -1.2f
    private val fallSpeed = 0.9f
    private var hitWindow = 0.30f
    private val laneX = floatArrayOf(-0.75f, -0.25f, 0.25f, 0.75f)
    private val laneCols = arrayOf(
        floatArrayOf(0.9f, 0.3f, 0.3f), floatArrayOf(0.3f, 0.8f, 0.4f),
        floatArrayOf(0.9f, 0.8f, 0.3f), floatArrayOf(0.4f, 0.5f, 0.95f),
    )
    private val laneFreq = floatArrayOf(261.6f, 329.6f, 392f, 523.3f)

    private var score = 0
    private var combo = 0
    private var maxCombo = 0
    private var perfects = 0
    private var greats = 0
    private var oks = 0
    private var misses = 0
    private var done = false
    private var flashLane = -1
    private var flashUntil = 0f
    private var lastJudge = ""
    override var pushEnd: ((String?) -> Unit)? = null

    override val isPlaying: Boolean get() = state == State.PLAY && playing
    override val isPaused: Boolean get() = state == State.PLAY && !playing
    override val inMenu: Boolean get() = state == State.MENU
    var pushJudge: ((String?) -> Unit)? = null
    var level = 1

    private var playing = false
    private var clockBase = 0f
    private var resumeNanos = 0L
    private var pausedNow = 0f
    private var track: AudioTrack? = null
    private var hitTrack: AudioTrack? = null
    private val toneTracks = arrayOfNulls<AudioTrack>(4)
    private var missTrack: AudioTrack? = null
    private var judgeHideN = 0L

    var seed = 1
    var musicOn = false
    var drillMode = false
    var calibMode = false
    var calibDone = false
    private var calibOffset = 0f
    private val calibSamples = ArrayList<Float>()
    private var passedLast = false
    var pushMode: ((String) -> Unit)? = null
    var drillActive = false

    enum class State { MENU, PLAY, ENDED, COMPLETE }
    var state = State.MENU
    var maxLevel = 8
    var campaignScore = 0

    private fun now(): Float {
        if (!playing) return pausedNow
        val tr = track
        if (tr != null) {
            val ph = tr.playbackHeadPosition
            if (ph > 0) return ph / 22050f
        }
        return clockBase + (System.nanoTime() - resumeNanos) / 1_000_000_000f
    }

    fun toggleMusic() {
        musicOn = !musicOn
        Log.i(TAG, "toggleMusic -> $musicOn (state=$state)")
        if (state == State.PLAY) restartTrack()
        else pushMode?.invoke(if (musicOn) "MUSIC: ON" else "MUSIC: OFF (tap = notes)")
    }

    override fun togglePause() {
        if (state != State.PLAY || done) return
        if (playing) {
            pausedNow = now()
            playing = false
            track?.pause()
            pushEnd?.invoke(PAUSE_TEXT)
            Log.i(TAG, "pause at beat %.2f".format(pausedNow))
        } else {
            clockBase = pausedNow
            resumeNanos = System.nanoTime()
            playing = true
            track?.play()
            pushEnd?.invoke(null)
            Log.i(TAG, "resume from beat %.2f".format(clockBase))
        }
    }

    fun startGame() {
        level = 1
        campaignScore = 0
        hitWindow = 0.30f
        state = State.PLAY
        pushEnd?.invoke(null)
        restartTrack()
        Log.i(TAG, "startGame: track 1/$maxLevel")
    }

    private fun retryTrack() {
        state = State.PLAY
        pushEnd?.invoke(null)
        restartTrack()
        Log.i(TAG, "retryTrack: track $level replayed from results")
    }

    private fun nextLevel() {
        level++
        hitWindow = (0.30f - (level - 1) * 0.02f).coerceAtLeast(0.20f)
        state = State.PLAY
        pushEnd?.invoke(null)
        restartTrack()
        Log.i(TAG, "nextLevel: track $level/$maxLevel")
    }

    override fun showMenu() {
        state = State.MENU
        playing = false
        track?.let { it.stop(); it.release() }
        track = null
        pushMode?.invoke(if (musicOn) "MUSIC: ON" else "MUSIC: OFF (tap = notes)")
        pushEnd?.invoke(MENU_TEXT)
        pushHud()
        Log.i(TAG, "menu shown")
    }

    private fun showJudge(s: String) {
        lastJudge = s
        judgeHideN = System.nanoTime() + 550_000_000L
        pushJudge?.invoke(s)
    }

    private fun sfx(hit: Boolean) {
        val at = if (hit) hitTrack else missTrack
        at?.let { it.stop(); it.play() }
    }

    // Authored percussion phrases (beat offsets, lanes). Recognizable shapes:
    // steady quarters, eighth-note pairs, a syncopated call, an answer run and
    // two-lane chords (chords only appear from track 5 on, after multi-touch is
    // verified on the phone).
    private class Phr(val name: String, val hits: List<Pair<Float, IntArray>>)
    private val phrases = listOf(
        Phr("steady", listOf(0f to intArrayOf(0), 1f to intArrayOf(1),
            2f to intArrayOf(2), 3f to intArrayOf(3))),
        Phr("pairs", listOf(0f to intArrayOf(0), 0.5f to intArrayOf(1),
            1f to intArrayOf(2), 1.5f to intArrayOf(3), 2f to intArrayOf(0),
            2.5f to intArrayOf(1), 3f to intArrayOf(2), 3.5f to intArrayOf(3))),
        Phr("call", listOf(0f to intArrayOf(0), 0.75f to intArrayOf(1),
            1.5f to intArrayOf(2), 2f to intArrayOf(3), 2.75f to intArrayOf(0),
            3.5f to intArrayOf(1))),
        Phr("answer", listOf(0f to intArrayOf(3), 1f to intArrayOf(2),
            2f to intArrayOf(1), 2.5f to intArrayOf(0), 3f to intArrayOf(1),
            3.5f to intArrayOf(2))),
        Phr("chord", listOf(0f to intArrayOf(0, 2), 1f to intArrayOf(1, 3),
            2f to intArrayOf(0, 2), 3f to intArrayOf(1, 3))),
    )
    private val trackPlans = listOf(
        listOf("steady", "steady", "answer"),
        listOf("steady", "pairs", "answer"),
        listOf("pairs", "call", "steady", "pairs"),
        listOf("call", "answer", "pairs", "call"),
        listOf("steady", "pairs", "chord", "answer"),
        listOf("pairs", "chord", "call", "pairs"),
        listOf("call", "chord", "answer", "chord"),
        listOf("pairs", "call", "chord", "answer"),
    )

    private fun buildChart() {
        chart.clear()
        val beat = 0.55f
        val plan = trackPlans[(level - 1).coerceIn(0, trackPlans.size - 1)]
        var t = 2.0f
        val names = StringBuilder()
        for (pn in plan) {
            val ph = phrases.first { it.name == pn }
            names.append(pn).append(' ')
            for ((off, lanes) in ph.hits) {
                for (ln in lanes) chart.add(Note(t + off * beat, ln))
            }
            t += 4f * beat
        }
        trackLen = t + 1.5f
        Log.i(TAG, "chart authored track=$level phrases=[${names.toString().trim()}] " +
            "notes=${chart.size} len=%.1f beat=%.2f".format(trackLen, beat))
    }

    /** Click-track calibration: ten one-second clicks, taps measure the offset. */
    private fun buildCalibChart() {
        chart.clear()
        for (i in 0 until 10) chart.add(Note(2.0f + i * 1.0f, i % 4))
        trackLen = 13.0f
    }

    /** On-phone check: jump straight to a track (chord tracks are 5+). */
    fun debugTrack(n: Int) {
        drillMode = true
        level = n.coerceIn(1, maxLevel)
        state = State.PLAY
        pushEnd?.invoke(null)
        restartTrack()
        Log.i(TAG, "drill: forced track $level")
    }

    fun startCalib() {
        drillMode = true
        calibMode = true
        calibDone = false
        calibSamples.clear()
        calibOffset = 0f
        level = 1
        state = State.PLAY
        pushEnd?.invoke(null)
        buildCalibChart()
        for (note in chart) { note.judged = false; note.missed = false; note.drumLogged = false }
        score = 0; combo = 0; done = false
        pausedNow = 0f
        clockBase = 0f
        resumeNanos = System.nanoTime()
        startAudio()
        pushHud()
        Log.i(TAG, "calibration: click track started (10 clicks at 1.0s)")
    }

    private fun restartTrack() {
        track?.let { it.stop(); it.release() }
        track = null
        buildChart()
        for (note in chart) { note.judged = false; note.missed = false; note.drumLogged = false }
        score = 0; combo = 0; maxCombo = 0; perfects = 0; greats = 0; oks = 0; misses = 0
        done = false
        pausedNow = 0f
        clockBase = 0f
        resumeNanos = System.nanoTime()
        startAudio()
        pushHud()
        Log.i(TAG, "restartTrack level=$level hitWindow=%.2f".format(hitWindow))
    }

    fun tapLane(lane: Int, delay: Float = 0f, gx: Float = 0f) {
        when (state) {
            State.MENU -> { startGame(); return }
            State.COMPLETE -> { showMenu(); return }
            State.ENDED -> {
                if (calibMode) { showMenu(); return }
                // passed results: left half retries, right half advances
                if (passedLast && gx > 0.5f) nextLevel() else retryTrack()
                return
            }
            State.PLAY -> if (!playing) { togglePause(); return }
        }
        // judge against the touch event time, not the processing time, so a
        // busy main thread cannot count against the player
        val n = now() - delay + calibOffset
        Log.i(TAG, "tapLane enter: lane=$lane state=$state playing=$playing calib=$calibMode " +
            "chart=${chart.size} n=%.2f delay=%.3f".format(n, delay))
        if (calibMode) {
            var best: Note? = null
            var bestDt = 99f
            for (note in chart) {
                if (note.judged) continue
                val dt = note.t - n
                if (Math.abs(dt) < Math.abs(bestDt)) { bestDt = dt; best = note }
            }
            if (best != null && Math.abs(bestDt) <= 0.35f) {
                best.judged = true
                calibSamples.add(bestDt)
                Log.i(TAG, "calib tap #${calibSamples.size} note t=%.2f offset=%+.3fs"
                    .format(best.t, bestDt))
            } else {
                Log.i(TAG, "calib tap: no click near (nearest %+.2f)".format(bestDt))
            }
            return
        }
        var best: Note? = null
        var bestDt = 99f
        for (note in chart) {
            if (note.judged || note.lane != lane) continue
            val dt = note.t - n
            if (Math.abs(dt) < Math.abs(bestDt)) { bestDt = dt; best = note }
        }
        if (best != null && Math.abs(bestDt) <= hitWindow) {
            best.judged = true
            val adt = Math.abs(bestDt)
            val (pts, tag) = when {
                adt < 0.08f -> { perfects++; score += 300; "PERFECT" to 300 }
                adt < 0.16f -> { greats++; score += 200; "GREAT" to 200 }
                else -> { oks++; score += 100; "OK" to 100 }
            }
            combo++
            maxCombo = Math.max(maxCombo, combo)
            flashLane = lane; flashUntil = now() + 0.18f
            toneTracks[lane]?.let { it.stop(); it.play() }
            sfx(true)
            if (combo > 0 && combo % 10 == 0) showJudge("COMBO x$combo!") else showJudge(pts)
            Log.i(TAG, "hit lane $lane note at t=%.2f dt=%+.2f (touch delay %.3fs) $pts +$tag (combo $combo)"
                .format(best.t, bestDt, delay))
        } else {
            combo = 0
            flashLane = lane; flashUntil = now() + 0.18f
            sfx(false)
            showJudge("WRONG LANE")
            Log.i(TAG, "wrong lane tap (lane $lane) - combo broken")
        }
        pushHud()
    }

    /** Synthesized drum kit + per-lane melody baked into one static buffer. */
    private fun buildTrack(): ByteArray {
        val sr = 22050
        val len = (trackLen * sr).toInt()
        val buf = FloatArray(len)
        val rnd = Random(7)
        fun add(t0: Float, kind: Int) {
            val start = (t0 * sr).toInt()
            when (kind) {
                0 -> { // kick
                    val n = (0.12f * sr).toInt()
                    for (i in 0 until n) {
                        val idx = start + i; if (idx >= len) break
                        val tt = i.toFloat() / sr
                        // speaker-friendly: sweep + mid thock (subs vanish on phone speakers)
                        buf[idx] += sin(2f * PI.toFloat() * (150f * tt - 250f * tt * tt)).toFloat() * exp(-tt * 25).toFloat() * 0.7f
                        buf[idx] += sin(2f * PI.toFloat() * 240f * tt).toFloat() * exp(-tt * 28).toFloat() * 0.6f
                    }
                }
                1 -> { // snare
                    val n = (0.10f * sr).toInt()
                    for (i in 0 until n) {
                        val idx = start + i; if (idx >= len) break
                        val tt = i.toFloat() / sr
                        buf[idx] += (rnd.nextFloat() * 2 - 1).toFloat() * exp(-tt * 18).toFloat() * 0.7f
                        buf[idx] += sin(2f * PI.toFloat() * 180f * tt).toFloat() * exp(-tt * 25).toFloat() * 0.3f
                    }
                }
                2 -> { // hat on the off-beat
                    val n = (0.07f * sr).toInt()
                    for (i in 0 until n) {
                        val idx = start + i; if (idx >= len) break
                        val tt = i.toFloat() / sr
                        buf[idx] += (rnd.nextFloat() * 2 - 1).toFloat() * exp(-tt * 38).toFloat() * 0.75f
                    }
                }
                else -> { // melody tone, kind-3 = lane
                    val f = laneFreq[kind - 3]
                    val n = (0.22f * sr).toInt()
                    for (i in 0 until n) {
                        val idx = start + i; if (idx >= len) break
                        val tt = i.toFloat() / sr
                        buf[idx] += sin(2f * PI.toFloat() * f * tt).toFloat() * exp(-tt * 6).toFloat() * 0.45f
                        buf[idx] += sin(4f * PI.toFloat() * f * tt).toFloat() * exp(-tt * 10).toFloat() * 0.12f
                    }
                }
            }
        }
        fun addTone(t0: Float, f: Float, amp: Float, decay: Float) {
            val start = (t0 * sr).toInt()
            val n = (0.3f * sr).toInt()
            for (i in 0 until n) {
                val idx = start + i; if (idx >= len) break
                val tt = i.toFloat() / sr
                buf[idx] += sin(2f * PI.toFloat() * f * tt).toFloat() * exp(-tt * decay).toFloat() * amp
            }
        }
        // background bed: sustained pad chord + bouncing bass groove
        val roots = floatArrayOf(110f, 87.31f, 130.81f, 98f)
        var bar = 0
        while (bar * 4f < trackLen) {
            val root = roots[bar % roots.size]
            val padStart = (bar * 4f * sr).toInt()
            val padN = (4f * sr).toInt()
            for (i in 0 until padN) {
                val idx = padStart + i; if (idx >= len) break
                val tt = i.toFloat() / sr
                val env = Math.min(1f, tt * 2f) * Math.min(1f, (padN - i) / (sr * 0.5f))
                buf[idx] += (sin(2f * PI.toFloat() * root * 4f * tt) +
                    sin(2f * PI.toFloat() * root * 5f * tt) +
                    sin(2f * PI.toFloat() * root * 6f * tt)).toFloat() * 0.09f * env
            }
            var bb = 0
            while (bb < 4 && bar * 4f + bb < trackLen) {
                addTone(bar * 4f + bb, root * 2f, 0.35f, 5f)
                addTone(bar * 4f + bb + 0.5f, root * 4f, 0.20f, 7f)
                bb++
            }
            bar++
        }
        var b = 0
        while (b < trackLen) {
            if (b % 2 == 0) add(b.toFloat(), 0) else add(b.toFloat(), 1)
            add(b + 0.5f, 2)
            b++
        }
        for (note in chart) add(note.t, 3 + note.lane)
        val out = ByteArray(len * 2)
        for (i in 0 until len) {
            val v = kotlin.math.tanh(buf[i] * 0.55f)
            val s = (v * 32767f).toInt().coerceIn(-32768, 32767)
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun makeSfx(freq: Float, dur: Float, decay: Float): AudioTrack? {
        return try {
            val sr = 22050
            val len = (dur * sr).toInt()
            val pcm = ByteArray(len * 2)
            for (i in 0 until len) {
                val tt = i.toFloat() / sr
                var v = sin(2f * PI.toFloat() * freq * tt).toFloat() * exp(-tt * decay).toFloat()
                v += 0.4f * sin(4f * PI.toFloat() * freq * tt).toFloat() * exp(-tt * decay * 1.4f).toFloat()
                val s = (v * 20000f).toInt().coerceIn(-32768, 32767)
                pcm[i * 2] = (s and 0xFF).toByte()
                pcm[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
            }
            val fa = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sr)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val aa = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            AudioTrack.Builder()
                .setAudioAttributes(aa)
                .setAudioFormat(fa)
                .setBufferSizeInBytes(pcm.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .apply { write(pcm, 0, pcm.size) }
        } catch (e: Throwable) {
            Log.i(TAG, "sfx track unavailable ($e)")
            null
        }
    }

    private fun startAudio() {
        if (!musicOn) {
            track = null
            playing = true
            resumeNanos = System.nanoTime()
            pushMode?.invoke("MUSIC: OFF (tap = notes)")
            Log.i(TAG, "music off - tap-driven mode, no song buffer")
            return
        }
        pushMode?.invoke("MUSIC: ON")
        val pcm = buildTrack()
        val at = try {
            val fa = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(22050)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val aa = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            AudioTrack.Builder()
                .setAudioAttributes(aa)
                .setAudioFormat(fa)
                .setBufferSizeInBytes(pcm.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (e: Throwable) {
            Log.i(TAG, "low-latency track unavailable ($e) - legacy track")
            AudioTrack(AudioManager.STREAM_MUSIC, 22050,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                pcm.size, AudioTrack.MODE_STATIC)
        }
        at.write(pcm, 0, pcm.size)
        at.play()
        track = at
        playing = true
        resumeNanos = System.nanoTime()
        Log.i(TAG, "drum loop playing: trackLen=%.1fs notes=%d".format(trackLen, chart.size))
    }

    private fun drillTick(n: Float) {
        for (note in chart) {
            if (!note.judged && !note.missed && n >= note.t - 0.02f) tapLane(note.lane, 0f)
        }
    }

    private fun update() {
        if (done) return
        if (judgeHideN != 0L && System.nanoTime() > judgeHideN) {
            judgeHideN = 0L
            pushJudge?.invoke(null)
        }
        if (!playing) return
        val n = now()
        if (drillActive) drillTick(n)
        for (note in chart) {
            if (!note.drumLogged && n >= note.t) {
                note.drumLogged = true
                if (calibMode) toneTracks[note.lane]?.let { it.stop(); it.play() }
            }
            if (calibMode) continue
            if (!note.judged && n > note.t + hitWindow) {
                note.judged = true
                note.missed = true
                misses++
                combo = 0
                if (musicOn) {
                    sfx(false)
                    Log.i(TAG, "miss note lane ${note.lane} - combo broken")
                } else {
                    // Tap-driven mode: missed notes stay silent so sound only
                    // ever comes from the player's own presses.
                    Log.i(TAG, "miss note lane ${note.lane} silent (tap mode)")
                }
                pushHud()
            }
        }
        if (n >= trackLen) {
            done = true
            val total = chart.size
            val acc = if (total == 0) 0 else (perfects * 100 + greats * 70 + oks * 40) * 100 / (total * 100)
            val grade = when {
                misses == 0 && perfects == total -> "S"
                acc >= 90 -> "A"
                acc >= 75 -> "B"
                acc >= 55 -> "C"
                else -> "D"
            }
            Log.i(TAG, "end: track $level/$maxLevel grade=$grade score=$score maxCombo=$maxCombo perfect=$perfects great=$greats ok=$oks miss=$misses acc=$acc campaign=$campaignScore")
            onHud("Score $score  combo x$maxCombo  - tap to continue")
            if (calibMode) {
                val mean = if (calibSamples.isEmpty()) 0f
                else calibSamples.sum() / calibSamples.size
                calibOffset = mean
                calibMode = false
                calibDone = true
                state = State.ENDED
                Log.i(TAG, "calibration done: samples=${calibSamples.size} meanOffset=%+.3fs applied to judging"
                    .format(mean))
                pushEnd?.invoke("CALIBRATION COMPLETE\n\nmean offset %+.3fs\nnow applied to judging\n\nTAP FOR MENU"
                    .format(mean))
                return
            }
            // a track only advances when the run was actually played well
            val passed = acc >= 70
            passedLast = passed
            if (passed) campaignScore += score
            val title = if (misses == 0) "FULL COMBO!" else "TRACK COMPLETE!"
            if (level >= maxLevel) {
                state = State.COMPLETE
                pushEnd?.invoke("CAMPAIGN COMPLETE!\n\nall $maxLevel tracks cleared\n" +
                    "total score $campaignScore\n\nTAP FOR MENU")
            } else if (!passed) {
                state = State.ENDED
                Log.i(TAG, "track $level not passed (acc=$acc < 70) - retry required")
                pushEnd?.invoke("$title  grade $grade\ntrack $level/$maxLevel\n" +
                    "score=$score  max combo x$maxCombo\n" +
                    "perfect=$perfects great=$greats ok=$oks miss=$misses\n" +
                    "NOT CLEARED YET (need 70%%)\n\nTAP TO RETRY TRACK $level")
            } else {
                state = State.ENDED
                pushEnd?.invoke("$title  grade $grade\ntrack $level/$maxLevel\n" +
                    "score=$score  max combo x$maxCombo\n" +
                    "perfect=$perfects great=$greats ok=$oks miss=$misses\n\n" +
                    "TAP LEFT: RETRY TRACK\nTAP RIGHT: TRACK ${level + 1}")
            }
        }
    }

    private fun pushHud() {
        if (state == State.MENU) { onHud("BEAT LANES"); return }
        val n = now()
        val prog = (n / trackLen * 100f).toInt().coerceIn(0, 100)
        onHud("round=$level  $prog%  Score $score  combo x$combo" +
            if (lastJudge.isNotEmpty()) "  last: $lastJudge" else "")
    }

    private var lastNanos = 0L
    private var program = 0
    private var uMvp = 0
    private var aPos = 0
    private var aCol = 0
    private val projectionM = FloatArray(16)
    private var posBuffer: FloatBuffer? = null
    private var colBuffer: FloatBuffer? = null
    private val posV = ArrayList<Float>(2000)
    private val colV = ArrayList<Float>(3000)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.06f, 0.06f, 0.12f, 1f)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        aCol = GLES20.glGetAttribLocation(program, "vColor")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aCol)
        hitTrack = makeSfx(880f, 0.09f, 40f)
        missTrack = makeSfx(130f, 0.14f, 30f)
        for (i in 0 until 4) toneTracks[i] = makeSfx(laneFreq[i], 0.3f, 5f)
        if (!drillMode) {
            buildChart()
            showMenu()
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val h = height.toFloat() / width.toFloat()
        Matrix.orthoM(projectionM, 0, -1f, 1f, -h, h, -5f, 5f)
    }

    override fun onDrawFrame(gl: GL10?) {
        update()
        draw()
    }

    private fun quad(cx: Float, cy: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float) {
        val xs = floatArrayOf(cx - hw, cx + hw, cx + hw, cx - hw, cx + hw, cx - hw)
        val ys = floatArrayOf(cy - hh, cy - hh, cy + hh, cy - hh, cy + hh, cy + hh)
        for (i in 0 until 6) {
            posV.add(xs[i]); posV.add(ys[i])
            colV.add(r); colV.add(g); colV.add(b)
        }
    }

    private fun draw() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        posV.clear(); colV.clear()
        val n = now()
        val beat = n - kotlin.math.floor(n)
        val pulse = Math.max(0f, 1f - beat * 3f)
        // background beat pulse
        val br = 0.05f + 0.05f * pulse
        quad(0f, 0f, 1f, 1.78f, br, br, br * 1.3f)
        // lanes + receptors (receptors pulse on the beat)
        for (i in 0 until 4) {
            quad(laneX[i], 0f, 0.22f, 1.78f, 0.10f, 0.10f, 0.18f)
            val c = laneCols[i]
            val pw = 0.22f + 0.03f * pulse
            val ph = 0.05f + 0.035f * pulse
            quad(laneX[i], strikeY, pw, ph,
                c[0] + (1f - c[0]) * 0.5f * pulse, c[1] + (1f - c[1]) * 0.5f * pulse,
                c[2] + (1f - c[2]) * 0.5f * pulse)
        }
        quad(0f, strikeY, 1f, 0.012f, 0.9f, 0.9f, 0.9f)
        // notes with halo
        for (note in chart) {
            if (note.judged && !note.missed) continue
            val y = strikeY + (note.t - n) * fallSpeed
            if (y < -1.9f || y > 1.9f) continue
            val c = laneCols[note.lane]
            val dim = if (note.missed) 0.35f else 1f
            quad(laneX[note.lane], y, 0.24f, 0.10f, c[0] * dim * 0.35f, c[1] * dim * 0.35f, c[2] * dim * 0.35f)
            quad(laneX[note.lane], y, 0.20f, 0.07f, c[0] * dim, c[1] * dim, c[2] * dim)
        }
        if (flashLane >= 0 && n < flashUntil) {
            quad(laneX[flashLane], strikeY, 0.22f, 0.35f, 0.95f, 0.95f, 0.75f)
        }
        // progress bar
        val w = (n / trackLen).coerceIn(0f, 1f) * 2f
        if (w > 0.01f) quad(-1f + w / 2f, -1.7f, w / 2f, 0.018f, 0.35f, 0.75f, 0.85f)
        uploadAndDraw()
    }

    private fun uploadAndDraw() {
        val pos = FloatArray(posV.size); for (i in pos.indices) pos[i] = posV[i]
        val col = FloatArray(colV.size); for (i in col.indices) col[i] = colV[i]
        if (posBuffer == null || posBuffer!!.capacity() < pos.size) {
            posBuffer = ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            colBuffer = ByteBuffer.allocateDirect(col.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val pb = posBuffer!!; val cb = colBuffer!!
        pb.clear(); pb.put(pos); pb.position(0)
        cb.clear(); cb.put(col); cb.position(0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, projectionM, 0)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, posV.size / 2)
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = loadShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
        return p
    }

    private fun loadShader(type: Int, code: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, code)
        GLES20.glCompileShader(s)
        return s
    }

    fun resetClock() { lastNanos = 0L }

    companion object {
        const val TAG = "BeatLanes"
        val MENU_TEXT = "BEAT LANES\n\n" +
            "notes fall down 4 lanes\n" +
            "tap a lane when a note\nreaches the white line\n\n" +
            "8 tracks, faster each time\n\n" +
            "music off: sound only on your taps\n\n" +
            "TAP TO START"
        val PAUSE_TEXT = "PAUSED\n\ntap or BACK to resume"
    }
}
