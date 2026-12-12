@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")

package com.ksu.phonegames.game42

import android.database.DatabaseUtils
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.test.InstrumentationTestCase
import android.util.Log

/** This test never opens the player's database, including when run against a non-tour build. */
class CityStoreTest : InstrumentationTestCase() {
    private val context get() = instrumentation.targetContext
    private val file = "test-ledger.db"

    override fun setUp() {
        super.setUp()
        context.deleteDatabase(file)
    }

    override fun tearDown() {
        context.deleteDatabase(file)
        super.tearDown()
    }

    private fun scalar(db: SQLiteDatabase, sql: String): String =
        DatabaseUtils.stringForQuery(db, sql, null)

    fun testUpgradeAndReview() {
        CityDb(context, file, 1).use { helper ->
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO city(save,snapshot) VALUES(1,x'01')")
            for (i in 1..28) db.execSQL("INSERT INTO person VALUES(1,?,'Kai','worker')", arrayOf(i))
            db.execSQL("INSERT INTO duty VALUES(1,3,'desk'),(1,1,'officer'),(1,26,'review'),(1,28,'clerk')")
            db.execSQL("INSERT INTO unit VALUES(1,1,1)")
            db.execSQL("INSERT INTO event VALUES(1,1,0,0,'SOURCE',1,4,3,'Bridge')")
        }
        CityDb(context, file).use { helper ->
            val db = helper.writableDatabase
            Log.i("CityStoreTest", "SQLite " + scalar(db, "SELECT sqlite_version()"))
            assertEquals(3, db.version)
            assertEquals("1", scalar(db, "PRAGMA foreign_keys"))
            assertEquals("01", scalar(db, "SELECT hex(snapshot) FROM city"))
            var seq = 1
            fun add(kind: String, actor: Int, subject: Int, id: Int = 1, text: String = "Quay") {
                db.execSQL("INSERT INTO event VALUES(1,?,60,0,?,?,?,?,?)",
                    arrayOf<Any>(++seq, kind, id, actor, subject, text))
            }
            fun reject(kind: String, actor: Int, subject: Int, id: Int = 1) {
                val count = scalar(db, "SELECT count(*) FROM event")
                try {
                    add(kind, actor, subject, id)
                    fail("Accepted $kind")
                } catch (_: SQLiteConstraintException) {
                    assertEquals(count, scalar(db, "SELECT count(*) FROM event"))
                }
            }
            add("SOURCE", 4, 3, 1, "Bridge")
            add("CALLER", 5, 3)
            add("CORRECT", 3, 5)
            assertEquals("2", scalar(db, "SELECT count(*) FROM caller"))
            add("ASSIGN", 3, 1)
            add("SOURCE", 6, 3, 2)
            reject("ASSIGN", 3, 1, 2)
            reject("ARRIVE", 1, 1)
            reject("CLOSE", 3, 0)
            add("ACK", 1, 1)
            add("ARRIVE", 1, 1)
            add("CLEAR", 1, 1)
            add("CLOSE", 3, 0)
            add("ASSIGN", 3, 1, 2)
            add("DRAFT", 1, 0)
            reject("PUBLISH", 28, 1)
            reject("SUBMIT", 2, 1)
            add("SUBMIT", 1, 1)
            reject("APPROVE", 26, 1)
            add("RETURN", 26, 2)
            add("SUBMIT", 1, 3)
            add("APPROVE", 26, 4)
            add("PUBLISH", 28, 5)
            add("SUPPLEMENT", 1, 5)
            assertEquals("5", scalar(db, "SELECT revision FROM bulletin"))
            assertEquals("ok", scalar(db, "PRAGMA integrity_check"))
            assertEquals(0, db.rawQuery("PRAGMA foreign_key_check", null).use { it.count })
        }
    }

    fun testLiveShift() {
        fun bank() = PolicyBank.read(context.assets.open("city.nn").use { it.readBytes() })
        var city = City(bank())
        val first = CityStore(context, 1, file)
        try {
            repeat(1200) {
                city.step()
                if (city.ledger.pending() > 0 || city.tick % 300 == 0) first.save(city)
            }
        } finally {
            first.close()
        }
        assertNull(first.error)
        assertEquals(1200, first.durableTick)
        CityStore(context, 1, file).use { store ->
            city = City.restore(bank(), store.load()!!)
            assertEquals(1200, city.tick)
            repeat(4200) {
                city.step()
                if (city.ledger.pending() > 0 || city.tick % 300 == 0) store.save(city)
            }
            store.flush()
            assertNull(store.error)
            assertEquals(5400, store.durableTick)
            val entries = store.history(1).reversed()
            assertEquals(1, entries.count { it.kind == "SOURCE" })
            assertTrue(entries.any { it.kind == "CALLER" })
            assertEquals(1, entries.count { it.kind == "PUBLISH" })
            Log.i("CityStoreTest", entries.joinToString { "${it.tick} ${it.kind}" })
        }
        CityDb(context, file).use { helper ->
            val db = helper.readableDatabase
            assertEquals("ok", scalar(db, "PRAGMA integrity_check"))
            assertEquals(0, db.rawQuery("PRAGMA foreign_key_check", null).use { it.count })
            assertEquals("0", scalar(db, "SELECT count(*) FROM receipt WHERE sent IS NULL"))
            assertEquals("1", scalar(db, "SELECT count(*) FROM bulletin WHERE report=1"))
        }
    }

    fun testInterruptedInstall() {
        val directory = java.io.File(context.cacheDir, "checkpoint-policy-test")
        directory.deleteRecursively()
        check(directory.mkdirs())
        try {
            val apk = context.assets.open("city.nn").use { it.readBytes() }
            val old = PolicyBank.read(apk).generation()
            val lesson = apk.clone()
            java.nio.ByteBuffer.wrap(lesson).putInt(28, old + 1)
            PolicyBank.digest(lesson, lesson.size - 32).copyInto(lesson, lesson.size - 32)
            val update = java.io.File(directory, "update.nn")
            var policies = PolicyStore(directory, apk)
            CityStore(context, 1, file).use { store ->
                assertNull(store.load(policies))
                val city = City(policies.current())
                city.people[25].remember(0, "SAW", "Van")
                store.save(city)
                store.flush()
                assertNull(store.error)
                update.writeBytes(lesson)
                assertEquals(old + 1, policies.adopt().generation())
                // Simulate losing the process after the rename but before saving the new shift.
            }
            policies = PolicyStore(directory, apk)
            assertEquals(old + 1, policies.current().generation())
            CityStore(context, 1, file).use { store ->
                val snapshot = store.load(policies)!!
                assertEquals(old, policies.current().generation())
                update.writeBytes(lesson)
                val city = City.restore(policies.adopt(), snapshot)
                city.nextShift()
                store.save(city)
                store.flush()
                assertNull(store.error)
                assertEquals(old, policies.rollback().generation())
                // Interrupted rollback left the file at the old generation only.
            }
            policies = PolicyStore(directory, apk)
            CityStore(context, 1, file).use { store ->
                val snapshot = store.load(policies)!!
                assertEquals(old + 1, policies.current().generation())
                val city = City.restore(policies.current(), snapshot)
                assertEquals(1, city.shift)
                assertEquals(2, city.people[25].count)
                assertTrue(city.people[25].memories[0].contains("Van"))
                assertTrue(city.people[25].memory().contains("Parts overdue"))
                assertEquals(old, policies.rollback().generation())
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    fun testCheckpoint() {
        val city = City(PolicyBank())
        val store = CityStore(context, 1, file)
        try {
            assertNull(store.load())
            city.ledger.event(0, 0, "SOURCE", 1, 5, 3, "Bridge")
            store.save(city)
            city.tick = 5
            city.ledger.event(5, 0, "ASSIGN", 1, 3, 1, "Patrol")
            store.save(city)
            store.flush()
            assertNull(store.error)
            assertEquals(5, store.durableTick)
            assertEquals(listOf("ASSIGN", "SOURCE"), store.history(1).map { it.kind })
            // A denied operation rolls back every preceding event and the matching snapshot.
            city.tick = 9
            city.ledger.event(9, 0, "CORRECT", 1, 3, 5, "Quay")
            city.ledger.event(9, 0, "CLOSE", 1, 3, 0, "Still assigned")
            store.save(city)
            store.flush()
            assertNotNull(store.error)
            assertEquals(5, store.durableTick)
        } finally {
            store.close()
        }
        CityStore(context, 1, file).use { recovered ->
            assertEquals(5, City.restore(PolicyBank(), recovered.load()!!).tick)
            assertEquals(2, recovered.history().size)
        }
        CityStore(context, 2, file).use { isolated ->
            assertNull(isolated.load())
            assertEquals(0, isolated.history().size)
        }
    }
}
