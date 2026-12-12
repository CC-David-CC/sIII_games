package com.ksu.phonegames.keeper41

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.util.concurrent.Executors

/** Coalesce equal-frame taps, snapshot on the UI thread and serialize writes. */
internal class Locker(context:Context){
    private val path=File(context.filesDir,"tower-1.bin")
    private val file=AtomicFile(path)
    private val options=context.getSharedPreferences("lantern1",Context.MODE_PRIVATE)
    private companion object {
        val writer=Executors.newSingleThreadExecutor()
        val lock=Any()
        var pending:ByteArray?=null
        var saving=false
    }
    fun read():Session?=synchronized(lock){
        try{Session.load(pending?:file.readFully())}catch(e:Exception){null}
    }
    fun record(s:Session){
        val bytes=s.save()
        synchronized(lock){
            pending=bytes
            if(saving)return
            saving=true
        }
        writer.execute{
            while(true){
                val value=synchronized(lock){pending}?:break
                try{
                    val out=file.startWrite()
                    try{out.write(value);file.finishWrite(out)}
                    catch(e:Exception){file.failWrite(out);throw e}
                }catch(e:Exception){Log.e("Beacon","Could not save",e)}
                synchronized(lock){
                    if(value===pending){pending=null;saving=false;return@execute}
                }
            }
        }
    }
    fun flag(id:String,initial:Boolean)=options.getBoolean(id,initial)
    fun set(id:String,value:Boolean){options.edit().putBoolean(id,value).apply()}
}
