package com.ksu.phonegames.game42

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors

internal class CityDb(
    private val context: Context,
    name: String,
    private val version: Int = 3
) : SQLiteOpenHelper(context, name, null, version), java.io.Closeable {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) = onUpgrade(db, 0, version)

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        for (v in old + 1..new) {
            val script = context.assets.open("city/$v.sql").bufferedReader().use { it.readText() }
            for (statement in script.trim().split("\n\n")) db.execSQL(statement)
        }
    }
}

/**
 * Only the sim thread captures frames. The worker owns SQLite writes. At most one pending
 * snapshot waits behind the active one. Coalescing keeps all intervening facts in order.
 * On failure keep the batch for retry, never acknowledge the attempted tick.
 */
internal class CityStore(
    context: Context, private val slot: Int = 1, name: String = "harbor.db"
) : AutoCloseable {
    private val helper = CityDb(context.applicationContext, name)
    private val executor = Executors.newSingleThreadExecutor()
    private var pending: Frame? = null
    private var policies: PolicyStore? = null
    private var captured: PolicyBank? = null
    private var writing = false
    private var closed = false

    val queueDepth: Int @Synchronized get() =
        (if (writing) 1 else 0) + (if (pending != null) 1 else 0)
    @Volatile var lastMillis = 0L
        private set
    @Volatile var durableTick = -1
        private set
    @Volatile var error: String? = null
        private set

    private data class Frame(
        val tick: Int, val shift: Int, val generation: Int, val data: ByteArray,
        val seats: IntArray, val names: Array<String>, val jobs: Array<String>,
        val events: MutableList<Ledger.Change>, var bundle: ByteArray?
    )

    data class Entry(
        val seq: Long, val tick: Int, val shift: Int, val kind: String,
        val incident: Int, val actor: Int, val subject: Int, val detail: String
    )

    @JvmOverloads fun load(models: PolicyStore? = null): ByteArray? {
        flush()
        policies = models
        captured = null
        return helper.readableDatabase.rawQuery(
            "SELECT c.tick,c.snapshot,c.generation,p.bundle FROM city c " +
                "LEFT JOIN policy_pair p ON p.save=c.save WHERE c.save=?", arrayOf(slot.toString())
        ).use {
            if (it.moveToFirst()) {
                if (models != null) {
                    val bytes = if (it.isNull(3)) null else it.getBlob(3)
                    models.resume(it.getInt(2), bytes)
                    if (bytes != null) captured = models.current()
                }
                durableTick = it.getInt(0)
                it.getBlob(1)
            } else null
        }
    }

    fun history(incident: Int = -1, before: Long = Long.MAX_VALUE): List<Entry> {
        val args = mutableListOf(slot.toString(), before.toString())
        val filter = if (incident < 0) "" else {
            args.add(incident.toString())
            " AND incident=?"
        }
        return helper.readableDatabase.rawQuery(
            "SELECT seq,tick,shift,kind,incident,actor,subject,detail FROM event " +
                "WHERE save=? AND seq<?$filter ORDER BY seq DESC LIMIT 64", args.toTypedArray()
        ).use {
            val result = ArrayList<Entry>()
            while (it.moveToNext()) result.add(Entry(it.getLong(0), it.getInt(1), it.getInt(2),
                it.getString(3), it.getInt(4), it.getInt(5), it.getInt(6), it.getString(7)))
            result
        }
    }

    @Synchronized fun save(city: City) {
        check(!closed)
        val events = pending?.events ?: ArrayList()
        var bundle = pending?.bundle
        policies?.let {
            check(it.current() === city.policies)
            if (captured !== city.policies) bundle = it.checkpoint()
        }
        val next = Frame(city.tick, city.shift, city.policies.generation(), city.save(),
            city.driver + city.passenger, Array(city.people.size) { city.people[it].name },
            Array(city.people.size) { city.people[it].job }, events, bundle)
        captured = city.policies
        events.addAll(city.ledger.drain())
        pending = next
        if (!writing) {
            writing = true
            executor.execute { runWriter() }
        }
    }

    private fun runWriter() {
        while (true) {
            val frame = synchronized(this) {
                val current = pending
                if (current == null) {
                    writing = false
                    return
                }
                pending = null
                current
            }
            val start = SystemClock.elapsedRealtime()
            try {
                commit(helper.writableDatabase, frame)
                durableTick = frame.tick
                lastMillis = SystemClock.elapsedRealtime() - start
                error = null
            } catch (e: Exception) {
                synchronized(this) {
                    val newer = pending
                    if (newer == null) pending = frame else {
                        newer.events.addAll(0, frame.events)
                        if (newer.bundle == null) newer.bundle = frame.bundle
                    }
                    error = e.message ?: "Save failed"
                    writing = false
                }
                Log.e("CityStore", "Keeping previous checkpoint", e)
                return
            }
        }
    }

    private fun roster(db: SQLiteDatabase, f: Frame) {
        db.execSQL("INSERT INTO city(save) VALUES(?)", arrayOf(slot))
        for (i in f.names.indices) db.execSQL("INSERT INTO person VALUES(?,?,?,?)",
            arrayOf<Any>(slot, i, f.names[i], f.jobs[i]))
        for (v in 0 until f.seats.size / 2)
            db.execSQL("INSERT INTO vehicle VALUES(?,?)", arrayOf(slot,v))
        for (i in 1..2) {
            db.execSQL("INSERT INTO duty VALUES(?,?,'officer')", arrayOf(slot,i))
            db.execSQL("INSERT INTO unit VALUES(?,?,?)", arrayOf(slot,i,i))
        }
        db.execSQL("INSERT INTO duty VALUES(?,3,'desk')", arrayOf(slot))
        db.execSQL("INSERT INTO duty VALUES(?,26,'review')", arrayOf(slot))
        db.execSQL("INSERT INTO duty VALUES(?,28,'clerk')", arrayOf(slot))
    }

    private fun commit(db: SQLiteDatabase, f: Frame) {
        db.beginTransaction()
        try {
            val exists = db.rawQuery("SELECT 1 FROM city WHERE save=?", arrayOf(slot.toString()))
                .use { it.moveToFirst() }
            if (!exists) roster(db, f)
            db.execSQL("DELETE FROM occupancy WHERE save=?", arrayOf(slot))
            if (f.events.isNotEmpty()) {
                var seq = db.rawQuery("SELECT max(seq) FROM event WHERE save=?", arrayOf(slot.toString()))
                    .use { it.moveToFirst(); it.getLong(0) }
                for (e in f.events) db.execSQL("INSERT INTO event VALUES(?,?,?,?,?,?,?,?,?)",
                    arrayOf<Any>(slot, ++seq, e.tick, e.shift, e.kind, e.incident, e.actor, e.subject, e.detail))
            }
            val cars = f.seats.size / 2
            for ((i, occupant) in f.seats.withIndex()) if (occupant >= 0)
                db.execSQL("INSERT INTO occupancy VALUES(?,?,?,?)", arrayOf(slot, i % cars, i / cars, occupant))
            db.execSQL("UPDATE city SET tick=?,shift=?,snapshot=?,generation=? WHERE save=?",
                arrayOf<Any>(f.tick, f.shift, f.data, f.generation, slot))
            f.bundle?.let {
                db.execSQL("INSERT OR REPLACE INTO policy_pair VALUES(?,?,?)",
                    arrayOf<Any>(slot, f.generation, it))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Lifecycle barrier. Check error before displaying a success message. */
    fun flush() {
        executor.submit(Runnable {}).get()
    }

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
        }
        flush()
        executor.shutdown()
        helper.close()
    }
}
