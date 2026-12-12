package com.ksu.phonegames.keeper41

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread

/** The UI sends only committed tick edges. All device and focus calls run off the draw thread. */
@Suppress("DEPRECATION")
internal class Chimes(context: Context) : RoomClock.Listener {
    private val manager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val thread = HandlerThread("Harbor music").apply { start() }
    private val output = Handler(thread.looper)
    private val resources = intArrayOf(
        R.raw.note0, R.raw.note1, R.raw.note2, R.raw.note3,
        R.raw.tick, R.raw.clutch, R.raw.latch, R.raw.wheel, R.raw.rewind,
        R.raw.resolve, R.raw.harbor, R.raw.weather
    )
    private val samples = IntArray(resources.size)
    private val loaded = BooleanArray(resources.size)
    private val voices = IntArray(12)
    private var head = 0
    private var rainStream = 0
    private var pool: SoundPool? = null
    private var focusAsked = false
    private var focused = false
    @Volatile private var audible = false
    @Volatile private var cues = true
    @Volatile private var rain = true
    @Volatile private var closed = false
    @Volatile private var generation = 0

    private val focus = AudioManager.OnAudioFocusChangeListener { state ->
        if (!closed) output.post {
            if (focusAsked && !closed) {
                focused = state == AudioManager.AUDIOFOCUS_GAIN
                if (state == AudioManager.AUDIOFOCUS_LOSS) focusAsked = false
                if (!focused) quiet()
                weather()
            }
        }
    }

    init {
        val app = context.applicationContext
        output.post {
            if (!closed) {
                val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                val p = SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(10).build()
                pool = p
                p.setOnLoadCompleteListener { _, id, status ->
                    if (!closed && status == 0) output.post {
                        val n = samples.indexOf(id)
                        if (n >= 0) loaded[n] = true
                        if (n == 11) weather()
                    }
                }
                for (i in resources.indices) samples[i] = p.load(app, resources[i], 1)
            }
        }
    }

    private fun weather() {
        val p = pool ?: return
        if (!closed && focused && audible && rain && loaded[11]) {
            if (rainStream == 0) rainStream = p.play(samples[11], .21f, .21f, 8, -1, 1f)
        } else if (rainStream != 0) {
            p.stop(rainStream)
            rainStream = 0
        }
    }

    private fun quiet() {
        for (i in voices.indices) {
            if (voices[i] != 0) pool?.stop(voices[i])
            voices[i] = 0
        }
    }

    private fun sync() {
        if (!closed) output.post {
            val needs = !closed && audible && (cues || rain)
            if (needs && !focusAsked) {
                focusAsked = manager.requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                focused = focusAsked
            } else if (!needs && focusAsked) {
                manager.abandonAudioFocus(focus)
                focusAsked = false
                focused = false
            }
            if (!needs || !cues) quiet()
            weather()
        }
    }

    fun active(on: Boolean) {
        audible = on
        if (!on) generation++
        sync()
    }

    fun options(cues: Boolean, rain: Boolean) {
        this.cues = cues
        this.rain = rain
        if (!cues) generation++
        sync()
    }

    private fun play(id: Int, gain: Float, pitch: Float = 1f) {
        if (!audible || !cues || closed) return
        val token = generation
        output.post {
            if (audible && focused && cues && !closed && generation == token && loaded[id]) {
                val priority = if (id >= 8) 6 else if (id < 4) 4 else 1
                voices[head] = pool?.play(samples[id], gain, gain, priority, 0, pitch) ?: 0
                head = (head + 1) % voices.size
            }
        }
    }

    private var observed: Loop? = null
    private var tick = -1
    private var previous = 0
    private var holding = 0

    override fun afterTick(session: Session) {
        val world = session.world
        val fresh = observed !== world || tick + 1 != world.tick
        var power = 0
        var workers = 0
        var turning = false
        var shutter = false
        var latch = false
        var complete = false
        for (i in world.power.indices) {
            val bit = 1 shl i
            val n = session.room.nodes[i]
            if (world.power[i]) power = power or bit
            workers = workers or world.workers[i]
            if (n.kind == Room.WINCH && world.occupied[i]) turning = true
            if (fresh || world.power[i] == (previous and bit != 0)) continue
            when (n.kind) {
                Room.SHUTTER, Room.TIDE -> shutter = true
                Room.RELAY -> { latch = true; complete = true }
                Room.WINCH -> if (world.power[i] && n.duration > 1) latch = true
            }
        }
        if (!fresh) {
            for (i in 0..3) {
                val bit = 1 shl i
                if (workers and bit != 0 && holding and bit == 0) play(i, .7f)
                else if (workers and bit != 0 && world.tick % 60 == 12 * i) play(i, .26f)
            }
            if (shutter) play(5, .37f)
            if (latch) play(6, .42f)
            if (complete) play(9, .63f)
            if (turning && world.tick % 14 == 0) play(7, .21f)
            if (world.tick % 30 == 0) play(4, .29f, if (world.tick % 60 == 0) 1f else .85f)
            if (world.won) {
                play(9, .67f)
                if (session.room.nodes[session.room.at[session.room.exit]].kind == Room.BEACON)
                    play(10, .73f)
            }
        }
        tick = world.tick
        observed = world
        holding = workers
        previous = power
    }

    fun rewind() {
        observed = null
        generation++
        if (!closed) output.post { quiet() }
        play(8, .52f)
    }

    fun release() {
        if (closed) return
        closed = true
        audible = false
        observed = null
        output.post {
            if (focusAsked) manager.abandonAudioFocus(focus)
            pool?.setOnLoadCompleteListener(null)
            pool?.release()
            pool = null
            thread.quit()
        }
    }
}
