package com.ksu.phonegames.kart_time

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

internal class RaceHud(
    context: Context, private val game: GameRenderer, private val sound: Soundtrack,
    private val prefs: SharedPreferences
) : View(context) {
    private val ink = 0xff0b1830.toInt()
    private val panel = 0xeb0b1830.toInt()
    private val yellow = 0xffffd442.toInt()
    private val mint = 0xff57f4db.toInt()
    private val white = Color.WHITE
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val italic = Typeface.create("sans-serif-black", Typeface.ITALIC)
    private enum class Action { PREV, NEXT, RACE, SCHOOL, MENU, PAUSE, RESUME, RESET, RECOVER, FX, MUSIC }
    private val bounds = Action.values().associateWith { RectF() }
    private var painted: Screen? = null
    private var pressed: Action? = null
    private var finger = -1
    private val courses = game.circuits.map { track ->
        val path = Path()
        for ((i, p) in track.points.withIndex()) {
            if (i == 0) path.moveTo(p.x.toFloat(), p.z.toFloat())
            else path.lineTo(p.x.toFloat(), p.z.toFloat())
        }
        path.close()
        val box = RectF()
        path.computeBounds(box, true)
        val matrix = Matrix()
        matrix.setRectToRect(box, RectF(0f,0f,64f,76f), Matrix.ScaleToFit.CENTER)
        path.transform(matrix)
        path to matrix
    }
    private val dot = FloatArray(2)
    private val hints = arrayOf("Left", "Straight", "Right", "Left brake", "Straight brake", "Right brake")
    private val clock = StringBuilder(12)
    private val speeds = Array(46) { "$it km/h" }
    private val laps = Array(4) { "LAP   $it / 3" }
    private val flags = Array(4) { "GATES   $it / 3" }

    private fun Canvas.box(x: Int, y: Int, w: Int, h: Int, color: Int, radius: Float = 9f) {
        paint.color = color
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),radius,radius,paint)
    }

    private fun Canvas.label(s: CharSequence, x: Int, y: Int, size: Int, color: Int = white,
                             left: Boolean = false, slant: Boolean = false) {
        paint.color = color
        paint.typeface = if (slant) italic else bold
        paint.textSize = size.toFloat()
        paint.textAlign = if (left) Paint.Align.LEFT else Paint.Align.CENTER
        drawText(s,0,s.length,x.toFloat(),y.toFloat(),paint)
    }

    private fun Canvas.button(id: Action, title: String, x: Int, y: Int, w: Int, h: Int,
                              color: Int = panel, size: Int = 17) {
        bounds.getValue(id).set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        val bg = if (pressed == id) white else color
        box(x,y,w,h,bg)
        label(title,x+w/2,y+h/2+size/3,size,if (bg == panel || bg == ink) white else ink)
    }

    private fun Canvas.map(x: Int, y: Int, live: Boolean) {
        val (path, matrix) = courses[game.level]
        save()
        translate(x.toFloat(), y.toFloat())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = mint
        drawPath(path,paint)
        paint.style = Paint.Style.FILL
        val r = game.race
        for ((index,gate) in r.track.gates.withIndex()){
            dot[0]=gate.x.toFloat()
            dot[1]=gate.z.toFloat()
            matrix.mapPoints(dot)
            val target=live && index==r.nextGate % Circuit.GATES
            paint.color=ink
            drawCircle(dot[0],dot[1],if(target)5f else 3.2f,paint)
            paint.color=if(target)white else if(index==0)yellow else mint
            drawCircle(dot[0],dot[1],if(target)3.9f else 2f,paint)
            if(target){
                paint.color=ink
                drawCircle(dot[0],dot[1],1.6f,paint)
            }
        }
        dot[0] = if (live) r.x.toFloat() else 0f
        dot[1] = if (live) r.z.toFloat() else 0f
        matrix.mapPoints(dot)
        paint.color = ink
        drawCircle(dot[0],dot[1],6f,paint)
        paint.color = yellow
        drawCircle(dot[0],dot[1],4f,paint)
        restore()
    }

    private fun best() = prefs.getFloat("tour2_best_${game.level}", 0f).toDouble()

    private fun medal(t: Double): String {
        val gold = game.race.track.goldSeconds
        return when {
            t <= 0 -> "NO RECORD"
            t <= gold -> "GOLD"
            t <= gold * 1.18 -> "SILVER"
            else -> "BRONZE"
        }
    }

    private fun Canvas.settings() {
        button(Action.FX, if (sound.effects) "SOUND   ON" else "SOUND   OFF", 16,580,159,46,panel,14)
        button(Action.MUSIC, if (sound.music) "MUSIC   ON" else "MUSIC   OFF",185,580,159,46,panel,14)
    }

    private fun Canvas.garage() {
        box(0,0,360,105,ink,0f)
        label("KART",18,56,48,yellow,true,true)
        label("TIME TRIAL",162,54,28,white,true,true)
        label("CIRCUIT   0${game.level+1}   /   03",20,87,14,mint,true)
        for (i in game.circuits.indices) {
            val time = prefs.getFloat("tour2_best_$i",0f)
            val gold = game.circuits[i].goldSeconds
            val badge = when {
                time<=0f -> 0xff304566.toInt()
                time<=gold -> yellow
                time<=gold*1.18 -> 0xffcedef2.toInt()
                else -> 0xffdf906a.toInt()
            }
            box(202+i*48,75,41,10,badge,2f)
            if (game.level == i) box(202+i*48,89,41,3,mint,1f)
        }
        button(Action.PREV,"‹",12,142,52,62,panel,34)
        button(Action.NEXT,"›",296,142,52,62,panel,34)
        val track = game.race.track
        box(69,142,222,62,panel)
        label(track.name,180,170,23,white,false,true)
        label("${track.length.roundToInt()} m    /    GOLD   ${track.goldSeconds}.00 s",180,191,14,yellow)
        box(16,350,328,108,panel)
        map(25,365,false)
        val t = best()
        label(if (t>0) "%.2f s   •   %s".format(t,medal(t)) else "SET YOUR FIRST TIME",101,379,17,yellow,true)
        label("Auto throttle  •  Hold arrows to steer",101,405,14,white,true)
        label(if(game.level==1) "Hairpin   •   Brake to 27 km/h." else "Aim for the white ring on the map.",101,426,14,white,true)
        label("Mint bars suggest which keys to hold.",101,445,14,mint,true)
        button(Action.RACE,"RACE    /    3 LAPS",16,468,328,52,yellow,20)
        button(Action.SCHOOL,"PRACTICE    /    1 LAP WITH STEERING HELP",16,528,328,44,panel,14)
        settings()
    }

    private fun Canvas.pauseMenu() {
        drawColor(0x88081729.toInt())
        box(16,90,328,387,panel)
        label("PIT STOP",180,142,32,yellow,false,true)
        label(game.race.track.name,180,171,18)
        button(Action.RESUME,"RESUME",32,197,296,54,yellow)
        button(Action.RESET,"RESTART",32,260,296,52,mint)
        button(Action.RECOVER,"RETURN TO LAST GATE    +2 s",32,321,296,52,white)
        label("Recovery voids this lap’s record.",180,394,14)
        button(Action.MENU,"GARAGE",32,410,296,50,ink)
        settings()
    }

    private fun Canvas.results() {
        val r = game.race
        box(16,28,328,196,panel)
        label(if (r.assisted) "PRACTICE" else "FINISH",180,74,32,yellow,false,true)
        label(r.track.name,180,102,18)
        for ((i,t) in r.times.withIndex()) {
            label("LAP ${i+1}       %.2f s".format(t),180,133+i*29,18,if (t==r.times.minOrNull()) mint else white)
        }
        if (r.assisted) label("Steering help on   •   Unranked",180,181,16,mint)
        box(16,368,328,78,panel)
        label(if (best()>0) "BEST   %.2f s    /    %s".format(best(),medal(best())) else "GOLD TARGET    ${r.track.goldSeconds}.00 s",180,401,19,yellow)
        label("Rail contacts   ${r.hits}     •     ${if (r.hits>0) "Try a cleaner line" else "Clean run"}",180,427,15)
        button(Action.RACE,if (r.assisted) "TRY A RACE" else "RACE AGAIN",16,462,328,54,yellow)
        button(Action.NEXT,"NEXT CIRCUIT",16,526,328,46,mint)
        button(Action.MENU,"GARAGE",16,580,328,46)
    }

    private fun Canvas.drive() {
        val r = game.race
        if (r.impact > .05) {
            paint.color = 0xff5522
            paint.alpha = (r.impact*200).toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 25f
            drawRect(0f,0f,360f,640f,paint)
            paint.style = Paint.Style.FILL
        }
        box(10,10,92,94,panel)
        map(24,19,true)
        box(108,10,178,94,panel)
        label(if (r.assisted) "GUIDED" else laps[(r.laps+1).coerceAtMost(3)],153,34,15,mint)
        label(flags[r.nextGate-1],238,34,14)
        val ticks = (r.elapsed*100).toInt()
        clock.setLength(0)
        clock.append(ticks/100).append('.').append(ticks/10%10).append(ticks%10).append(" s")
        label(clock,197,72,31,yellow,false,true)
        label(speeds[(r.speed*3.6).roundToInt()],197,94,15)
        button(Action.PAUSE,"Ⅱ",292,10,58,58,panel,22)
        val turn = r.upcomingTurn()
        val advice = when {
            r.escapeDirection == 1 -> "HOLD RIGHT TO REJOIN   ›"
            r.escapeDirection == -1 -> "‹   HOLD LEFT TO REJOIN"
            r.invalid -> "MISSED GATE    •    Pause to recover"
            r.wrongWay -> "WRONG WAY    •    Pause to recover"
            r.suggestedBrake() && game.level==1 && abs(turn)>1.65 ->
                if(turn>0) "BRAKE   •   27 km/h   ›" else "‹   BRAKE   •   27 km/h"
            r.suggestedBrake() -> if(turn>0) "BRAKE • RIGHT BEND AHEAD" else "BRAKE • LEFT BEND AHEAD"
            abs(turn)>.38 -> if(turn>0) "RIGHT BEND AHEAD" else "LEFT BEND AHEAD"
            r.grass -> "BACK TO TARMAC"
            else -> ""
        }
        if (advice.isNotEmpty()) {
            box(52,114,256,36,yellow)
            label(advice,180,138,16,ink)
        }
        if (game.screen == Screen.COUNTDOWN) {
            box(133,198,94,88,panel)
            label(ceil(game.countdown).toInt().toString(),180,262,56,yellow,false,true)
            box(19,310,322,38,panel)
            label(if (r.assisted) "Follow the guide   •   Steer to change lanes" else "Pass all 3 gates   •   Follow the mint bars",180,335,15)
        } else if (game.message.isNotEmpty()) {
            box(65,159,230,38,panel)
            label(game.message,180,184,17,mint)
        }
        val hint = r.suggestedSteer()
        val slow = r.suggestedBrake()
        val description = if (r.assisted) "Practice" else hints[hint+1+if(slow) 3 else 0]
        if (contentDescription != description) contentDescription = description
        for (i in 0..2) {
            val down = when(i) { 0 -> game.steer<0; 1 -> game.steer>0; else -> game.brake }
            val x = 8+i*116
            box(x,521,108,106,if (down) yellow else panel,17f)
            if (!r.assisted && (i==0 && hint<0 || i==1 && hint>0 || i==2 && slow)) {
                box(x+9,511,90,7,mint)
            }
            val color = if (down) ink else if (i==2) yellow else white
            if (i==2) label("BRAKE",x+54,582,21,color)
            else {
                val sign = if (i==0) -1 else 1
                paint.color = color
                paint.strokeWidth = 8f
                paint.strokeCap = Paint.Cap.ROUND
                drawLine(x+54f+sign*11,574f,x+54f-sign*11,553f,paint)
                drawLine(x+54f+sign*11,574f,x+54f-sign*11,595f,paint)
                paint.strokeCap = Paint.Cap.BUTT
            }
        }
    }

    override fun onDraw(canvas: Canvas) = synchronized(game) {
        canvas.scale(width/360f,height/640f)
        bounds.values.forEach { it.setEmpty() }
        painted = game.screen
        if (game.screen != Screen.DRIVE && game.screen != Screen.COUNTDOWN) {
            contentDescription = game.screen.name
        }
        when(game.screen) {
            Screen.GARAGE -> canvas.garage()
            Screen.PAUSE -> canvas.pauseMenu()
            Screen.RESULTS -> canvas.results()
            else -> {
                canvas.drive()
                postInvalidateOnAnimation()
            }
        }
    }

    private fun select(delta: Int) {
        game.garage((game.level+delta+3)%3)
        prefs.edit().putInt("tour2_course",game.level).apply()
    }

    private fun activate(action: Action) {
        when(action) {
            Action.PREV -> select(-1)
            Action.NEXT -> select(1)
            Action.RACE -> game.start(false,best())
            Action.SCHOOL -> game.start(true,best())
            Action.MENU -> select(0)
            Action.PAUSE -> game.pause()
            Action.RESUME -> game.resume()
            Action.RESET -> game.start(game.race.assisted,best())
            Action.RECOVER -> game.recover()
            Action.FX -> sound.effects = !sound.effects
            Action.MUSIC -> sound.music = !sound.music
        }
        sound.play(Cue.SELECT)
    }

    fun suspendRace() = synchronized(game) {
        game.pause()
        pressed = null
        finger = -1
        invalidate()
    }

    fun back() = synchronized(game) {
        when (game.screen) {
            Screen.GARAGE -> return@synchronized false
            Screen.PAUSE, Screen.RESULTS -> select(0)
            else -> suspendRace()
        }
        invalidate()
        true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = synchronized(game) {
        val action = event.actionMasked
        val idx = event.actionIndex
        val up = action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_UP
        if (action == MotionEvent.ACTION_CANCEL) {
            game.clearInput()
            pressed = null
            finger = -1
        } else {
            val x = event.getX(idx)*360/width
            val y = event.getY(idx)*640/height
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                if (painted == game.screen && pressed == null) {
                    pressed = bounds.entries.firstOrNull { it.value.contains(x,y) }?.key
                    if (pressed != null) finger = event.getPointerId(idx)
                }
            }
            if (up && event.getPointerId(idx)==finger) {
                val button = pressed
                pressed = null
                finger = -1
                if (button != null && painted == game.screen && bounds.getValue(button).contains(x,y)) activate(button)
            }
            game.clearInput()
            if (game.screen == Screen.DRIVE || game.screen == Screen.COUNTDOWN) {
                for (i in 0 until event.pointerCount) {
                    if ((up && i==idx) || event.getY(i)*640/height < 505) continue
                    val px = event.getX(i)*360/width
                    when {
                        px<120 -> game.steer = -1.0
                        px<240 -> game.steer = 1.0
                        else -> game.brake = true
                    }
                }
            }
        }
        invalidate()
        true
    }
}
