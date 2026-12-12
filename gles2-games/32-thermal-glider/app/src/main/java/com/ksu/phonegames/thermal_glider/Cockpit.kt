package com.ksu.phonegames.thermal_glider

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.ksu.phonegames.core.GameAudio
import kotlin.math.*

internal class Cockpit(context: Context, private val game: GameRenderer,
                       private val audio: GameAudio<Cue>, private val prefs: SharedPreferences): View(context) {
    private val ink=0xff102f44.toInt()
    private val paper=0xfffff8e6.toInt()
    private val sun=0xffffaf42.toInt()
    private val aqua=0xff55f4d2.toInt()
    private val glass=0xe5102f44.toInt()
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    private val heavy=Typeface.create("sans-serif-black",Typeface.NORMAL)
    private val body=Typeface.create("sans-serif-condensed",Typeface.BOLD)
    private enum class Button { LEFT, RIGHT, START, BACK, MUSIC, SOUND, PAUSE, RESUME, NEXT }
    private val buttons=Button.values().associateWith { RectF() }
    private var painted: Screen?=null
    private var press: Button?=null
    private var pointer=-1
    private var pilot=-1
    private val hints=Array(169) { "Stick ${it%13-6} ${it/13-6}" }
    private val heights=Array(320) { "${it/10}.${it%10} m" }
    private val speeds=Array(81) { "%.1f m/s".format((it-40)/10f) }
    private val ranges=Array(400) { "$it m" }
    private val ringLabels=Array(6) { "HOOP  ${it+1}" }
    private val open get()=prefs.getInt("open",0)
    private val record get()=prefs.getInt("best${game.level}",0)

    private fun Canvas.plate(x:Int,y:Int,w:Int,h:Int,c:Int=glass,r:Float=12f) {
        brush.color=c
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r,r,brush)
    }

    private fun Canvas.text(label:String,x:Int,y:Int,size:Int,c:Int=paper,bold:Boolean=false,maxWidth:Int=350) {
        brush.color=c
        brush.typeface=if(bold) heavy else body
        brush.textSize=size.toFloat()
        val width=brush.measureText(label)
        if(width>maxWidth) brush.textSize*=maxWidth/width
        brush.textAlign=Paint.Align.CENTER
        drawText(label,x.toFloat(),y.toFloat(),brush)
    }

    private fun Canvas.circle(x:Float,y:Float,r:Float,c:Int) {
        brush.color=c
        drawCircle(x,y,r,brush)
    }

    private fun Canvas.button(id:Button,label:String,x:Int,y:Int,w:Int,h:Int,c:Int=ink,size:Int=17) {
        buttons.getValue(id).set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        val bg=if(press==id) aqua else c
        plate(x,y,w,h,bg)
        text(label,x+w/2,y+h/2+size/3,size,if(bg==ink)paper else ink,true,w-8)
    }

    private fun Canvas.settings() {
        button(Button.SOUND,if(audio.effects)"SOUND ON" else "SOUND OFF",15,576,160,49,ink,14)
        button(Button.MUSIC,if(audio.music)"MUSIC ON" else "MUSIC OFF",185,576,160,49,ink,14)
    }

    private fun Canvas.hangar() {
        val r=game.flight.route()
        plate(0,0,360,111,ink,0f)
        text("THERMAL",180,52,41,paper,true)
        text("G  L  I  D  E  R",180,89,23,sun,true)
        plate(22,79,63,3,sun)
        plate(275,79,63,3,sun)
        button(Button.LEFT,"‹",12,132,50,58,ink,31)
        button(Button.RIGHT,"›",298,132,50,58,ink,31)
        plate(69,132,222,58,paper)
        text("FLIGHT  0${game.level+1}   /   06",180,152,13,ink)
        text(r.title,180,178,21,ink,true)
        plate(15,372,330,119,glass)
        for (i in Route.ALL.indices) {
            val x=62+i*47
            circle(x.toFloat(),393f,6f,if(i<=open) aqua else 0xff557482.toInt())
            if(i==game.level) circle(x.toFloat(),393f,3f,ink)
        }
        text(if(record==0) "FLIGHT BRIEF" else "PERSONAL BEST    $record  /  1000",180,424,15,sun,true)
        text(r.brief,180,450,16,paper,false,310)
        text("Drag the stick toward the orange dot.",180,475,15,aqua)
        if(game.level<=open) button(Button.START,"TAKE OFF",15,504,330,59,sun,21)
        else button(Button.BACK,"RETURN TO FLIGHT  0${open+1}",15,504,330,59,paper,16)
        settings()
    }

    private fun Canvas.pauseMenu() {
        drawColor(0x66112f43)
        plate(18,121,324,344,glass)
        text("ON HOLD",180,174,30,sun,true)
        text(game.flight.route().title,180,207,19)
        button(Button.RESUME,"RESUME",34,237,292,56,sun)
        button(Button.START,"RESTART",34,305,292,56,paper)
        button(Button.BACK,"HANGAR",34,373,292,56,aqua)
        settings()
    }

    private fun Canvas.result() {
        val f=game.flight
        plate(15,62,330,173,glass)
        text(if(f.won) "FLIGHT COMPLETE" else "FLIGHT ENDED",180,108,26,if(f.won)aqua else sun,true)
        text(f.route().title,180,143,20)
        if(f.won) {
            text("${f.score}  /  1000",180,187,32,sun,true)
            text("BEST   $record     •     %.1f s".format(f.elapsed),180,215,15)
        } else {
            text(f.failure,180,178,17,paper,false,308)
            text(if(f.returning||f.missTime>0)"Circle back until the amber dot is ahead."
                else "Match the stick to the amber dot.",180,208,15,aqua)
        }
        if (f.won) {
            plate(16,252,328,49)
            text(when {
                f.route().climb -> "Faster climbs earn more points."
                f.route().bank -> "Fly through the center for a higher score."
                else -> "Score for hoop accuracy, landing line and time."
            },180,281,15,aqua,false,309)
        }
        if(f.won && game.level<Route.ALL.lastIndex) button(Button.NEXT,"NEXT FLIGHT",16,414,328,56,sun)
        button(Button.START,if(f.won)"FLY AGAIN" else "RETRY",16,482,328,56,if(f.won)paper else sun)
        button(Button.BACK,"HANGAR",16,550,328,56,ink)
    }

    // The orange point is the actual bearing to the aim point, including
    // off-screen targets. The white glider always points along our heading.
    private fun Canvas.bearing(f:Flight){
        val accent=if(f.lift && f.route().climb)aqua else sun
        circle(313f,173f,32f,glass)
        save()
        translate(313f,173f)
        brush.strokeWidth=2f
        brush.color=paper
        for(i in 0..3){
            drawLine(0f,-28f,0f,-25f,brush)
            rotate(90f)
        }
        brush.strokeWidth=3f
        drawLine(-10f,2f,0f,-3f,brush)
        drawLine(10f,2f,0f,-3f,brush)
        drawLine(-4f,8f,4f,8f,brush)
        drawLine(0f,-8f,0f,10f,brush)
        rotate(Math.toDegrees(f.bearing).toFloat())
        circle(0f,-20f,4.7f,accent)
        restore()
    }

    private fun Canvas.flight() {
        val f=game.flight
        val route=f.route()
        val landing=f.passed==route.gates.size && route.landing
        val reading=hints[(f.hintY+6)*13+f.hintX+6]
        if(contentDescription!=reading) contentDescription=reading
        plate(10,12,116,75)
        text(if(f.lift)"IN LIFT" else "ALTITUDE",68,32,13,aqua,true)
        text(heights[(f.y*10).roundToInt().coerceIn(0,319)],68,59,23,paper,true)
        text(speeds[(40+10*f.vertical).roundToInt().coerceIn(0,80)],68,78,14)
        plate(132,12,148,75)
        text(when {
            route.climb -> "CLIMB TO 16 m"
            landing -> "RUNWAY"
            f.returning -> "CIRCLE BACK"
            else -> ringLabels[f.passed]
        },206,35,15,sun,true)
        text(ranges[f.distance.roundToInt().coerceIn(0,399)],206,61,21,paper,true)
        text(if(landing)"Wings level" else if(route.climb)"Stay in lift" else heights[(f.goalHeight*10).roundToInt()],206,79,14,aqua)
        button(Button.PAUSE,"Ⅱ",287,12,63,62,ink,20)
        plate(36,96,288,33)
        val error=when {
            f.missTime>0 -> "Missed hoop   •   Turn back"
            f.returning -> if (f.bearing<0) "‹   Circle left for another approach" else "Circle right for another approach   ›"
            landing && f.z<route.stripZ && f.y<1.8 && f.vertical< -1.8 -> "Hard descent   •   Lift the nose"
            landing && f.z<route.stripZ && abs(f.bank)>.45 -> "Release the bank to level your wings"
            landing && f.z<route.stripZ -> "Hold steady for touchdown"
            route.climb && f.lift -> "Circle inside the lift"
            f.bearing<-.23 -> "‹   Bank left"
            f.bearing>.23 -> "Bank right   ›"
            f.hintY>=3 -> "Raise the nose"
            f.hintY<=-3 -> "Lower the nose"
            else -> "Hold course"
        }
        text(error,180,118,15)
        // Remote sight repeats the control position above the pilot's thumb.
        plate(12,137,90,88)
        sight(57f,181f,5.6f)
        bearing(f)
        if(!route.climb){
            val cells=route.gates.size
            for(i in 0 until cells)plate(180-cells*9+i*18,134,15,5,
                when{ i<f.passed -> aqua; i==f.passed -> sun; else -> glass },2f)
        }
        if(game.screen==Screen.READY) {
            circle(180f,282f,36f,glass)
            text(ceil(game.count).toInt().toString(),180,297,39,sun,true)
        }
        plate(0,447,360,193,glass,0f)
        text("LEFT",38,544,14)
        text("RIGHT",322,544,14)
        text("NOSE UP",56,474,13,aqua)
        text("DIVE",56,616,13,aqua)
        text("TARGET",308,474,13,sun)
        circle(308f,489f,5f,sun)
        text("STICK",308,616,13,paper)
        circle(308f,592f,7f,paper)
        circle(308f,592f,5f,ink)
        plate(92,451,176,176,0xff17465c.toInt(),28f)
        sight(180f,539f,13f)
    }

    private fun Canvas.sight(cx:Float,cy:Float,unit:Float) {
        brush.color=0xff8da7ab.toInt()
        brush.strokeWidth=1.5f
        drawLine(cx-6*unit,cy,cx+6*unit,cy,brush)
        drawLine(cx,cy-6*unit,cx,cy+6*unit,brush)
        val f=game.flight
        val tx=cx+f.hintX*unit
        val ty=cy-f.hintY*unit
        val px=cx+game.stick.toFloat()*6*unit
        val py=cy-game.nose.toFloat()*6*unit
        circle(tx,ty,unit*.72f+3,sun)
        brush.color=paper
        brush.strokeWidth=3f
        brush.style=Paint.Style.STROKE
        drawCircle(px,py,unit+3,brush)
        brush.style=Paint.Style.FILL
    }

    override fun onDraw(canvas:Canvas)=synchronized(game) {
        canvas.scale(width/360f,height/640f)
        buttons.values.forEach { it.setEmpty() }
        painted=game.screen
        if(game.screen!=Screen.READY && game.screen!=Screen.FLIGHT)
            contentDescription=when {
                game.screen==Screen.RESULT && game.flight.won -> "Success"
                game.screen==Screen.HANGAR -> "Flight ${game.level+1}"
                else -> game.screen.name
            }
        when(game.screen) {
            Screen.HANGAR -> canvas.hangar()
            Screen.RESULT -> canvas.result()
            Screen.PAUSE -> canvas.pauseMenu()
            else -> {
                canvas.flight()
                postInvalidateOnAnimation()
            }
        }
    }

    private fun select(index:Int) {
        game.select((index+Route.ALL.size)%Route.ALL.size)
        prefs.edit().putInt("selected",game.level).apply()
    }

    private fun activate(button:Button) {
        audio.play(Cue.TAP)
        when(button) {
            Button.LEFT -> select(game.level-1)
            Button.RIGHT -> select(game.level+1)
            Button.NEXT -> select(game.level+1)
            Button.START -> if(game.level<=open) game.start()
            Button.BACK -> select(min(game.level,open))
            Button.MUSIC -> audio.music=!audio.music
            Button.SOUND -> audio.effects=!audio.effects
            Button.PAUSE -> suspendFlight()
            Button.RESUME -> game.resume()
        }
    }

    fun suspendFlight()=synchronized(game) {
        game.pause()
        press=null
        pointer=-1
        pilot=-1
        invalidate()
    }

    fun back()=synchronized(game) {
        when(game.screen) {
            Screen.HANGAR -> return@synchronized false
            Screen.RESULT,Screen.PAUSE -> select(game.level)
            else -> suspendFlight()
        }
        invalidate()
        true
    }

    override fun onTouchEvent(event:MotionEvent):Boolean=synchronized(game) {
        val i=event.actionIndex
        val x=event.getX(i)*360/width
        val y=event.getY(i)*640/height
        val id=event.getPointerId(i)
        when(event.actionMasked) {
            MotionEvent.ACTION_CANCEL -> {
                press=null
                pointer=-1
                pilot=-1
                game.clearInput()
            }
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                if(painted==game.screen && pointer<0) {
                    press=buttons.entries.firstOrNull { it.value.contains(x,y) }?.key
                    if(press!=null) pointer=id
                }
                if(y>=424 && pilot<0 && (game.screen==Screen.READY || game.screen==Screen.FLIGHT)) pilot=id
            }
            MotionEvent.ACTION_POINTER_UP,MotionEvent.ACTION_UP -> {
                if(id==pilot) {
                    pilot=-1
                    game.clearInput()
                }
                if(id==pointer) {
                    val button=press
                    press=null
                    pointer=-1
                    if(button!=null && painted==game.screen && buttons.getValue(button).contains(x,y)) activate(button)
                }
            }
        }
        if(game.screen==Screen.FLIGHT || game.screen==Screen.READY) {
            val p=event.findPointerIndex(pilot)
            if(p>=0) {
                game.stick=Flight.clamp((event.getX(p)*360/width-180)/78.0)
                game.nose=Flight.clamp((539-event.getY(p)*640/height)/78.0)
            }
        } else pilot=-1
        invalidate()
        true
    }
}
