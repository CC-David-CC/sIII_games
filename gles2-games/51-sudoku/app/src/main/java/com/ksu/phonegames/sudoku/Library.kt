package com.ksu.phonegames.sudoku

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

/** Each puzzle owns a bookmark and independent assisted and unassisted records. */
internal class Library(context: Context, private val prefs: SharedPreferences) {
    private val book = context.resources.openRawResource(R.raw.puzzles).bufferedReader().use { it.readLines() }
    val active get() = prefs.getInt("active",-1).takeIf { it in book.indices }
    var level: Int
        get() = prefs.getInt("level",0).coerceIn(0,2)
        set(value) { prefs.edit().putInt("level",value).apply() }
    fun current(base: Int) = prefs.getInt("pick$base",base).coerceIn(base,base+29)
    fun best(id: Int, helped: Boolean) = prefs.getLong("best$id-$helped",0L)
    fun done(id: Int) = best(id,false)>0 || best(id,true)>0
    fun saved(id: Int) = prefs.contains("game$id")
    fun lastSolved(id:Int) = prefs.getBoolean("finished$id",false)
    fun total(base:Int, count:Int) = (base until base+count).count(::done)
    fun next(id:Int):Int {
        val base = id-id%30
        return (1..30).map { base+(id+it)%30 }.firstOrNull { !done(it) } ?: -1
    }
    fun load(id: Int, fresh: Boolean=false): Board {
        val puzzle = Puzzle(id,book[id])
        if(!fresh) for(key in listOf("game$id","backup$id")) {
            val text = prefs.getString(key,null) ?: continue
            if (text.length>3000) continue
            val data = try { Base64.decode(text,Base64.NO_WRAP) } catch(_:IllegalArgumentException){continue}
            Board.restore(puzzle,data)?.let { return it }
        }
        return Board(puzzle)
    }
    fun save(board: Board, active: Boolean = true) {
        val id=board.puzzle.id
        val editor=prefs.edit().putInt("active",if(active)id else -1)
            .putBoolean("finished$id",board.solved())
            .putInt("pick${id-id%30}",id)
        val encoded=Base64.encodeToString(board.encode(),Base64.NO_WRAP)
        val old=prefs.getString("game$id",null)
        if(old!=encoded){
            if(old!=null)editor.putString("backup$id",old)
            editor.putString("game$id",encoded)
        }
        if(board.solved()){
            val assisted=board.assists()>0
            val time=board.elapsedMs.coerceAtLeast(1L)
            val prior=best(id,assisted)
            if(prior==0L || prior>time)editor.putLong("best$id-$assisted",time)
        }
        editor.apply()
    }
}
