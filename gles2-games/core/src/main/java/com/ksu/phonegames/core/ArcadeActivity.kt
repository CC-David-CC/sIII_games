package com.ksu.phonegames.core

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.util.Log
import android.view.*

/** Lightweight portrait surface. Android's hardware Canvas batches the vector
 * drawing. The scene and hit tests share one coordinate system and UI thread. */
abstract class ArcadeActivity:Activity() {
    private lateinit var surface:ArcadeView
    protected abstract fun createGame(saved:Bundle?):ArcadeView
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        surface=createGame(savedInstanceState)
        setContentView(surface)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        else if(::surface.isInitialized) surface.suspendGame()
    }
    override fun onSaveInstanceState(outState:Bundle) {
        surface.save(outState)
        super.onSaveInstanceState(outState)
    }
    override fun onPause() {
        surface.suspendGame()
        surface.sound.active=false
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        surface.sound.active=true
    }
    override fun onDestroy() {
        surface.sound.release()
        super.onDestroy()
    }
    override fun onBackPressed() {
        if(!surface.back()) super.onBackPressed()
    }
}

abstract class ArcadeView(context:Context,val sound:GameAudio<*>):View(context) {
    protected val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    protected val heavy=Typeface.create("sans-serif-black",Typeface.NORMAL)
    protected val body=Typeface.create("sans-serif-condensed",Typeface.BOLD)
    protected val slant=Typeface.create("sans-serif-black",Typeface.ITALIC)
    private val buttons=Array(40){RectF()}
    private var pressed=-1
    private var finger=-1
    private var inside=false
    private val edge=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style=Paint.Style.STROKE
        strokeWidth=1f
    }
    private var last=0L
    private var sample=0L
    private var worst=0L
    private var frames=0
    private var slow=0
    protected open val maxDelta=.08
    protected open val measuring get()=false
    protected abstract fun drawScene(c:Canvas,dt:Double):Boolean
    protected abstract fun activate(id:Int)
    protected abstract fun pause()
    abstract fun back():Boolean
    abstract fun save(out:Bundle)
    protected open fun playTouch(e:MotionEvent,x:Float,y:Float) {}
    protected fun clearButtons() {
        for(b in buttons)b.setEmpty()
        pressed=-1
        finger=-1
    }
    fun suspendGame(){
        clearButtons()
        pause()
        last=0
        sample=0
        invalidate()
    }
    override fun onDraw(canvas:Canvas){
        val now=System.nanoTime()
        val elapsed=if(last==0L)0 else now-last
        last=now
        if(measuring) {
            if(sample==0L){
                sample=now
                frames=0
                worst=0
                slow=0
            }else{
                frames++
                if(elapsed>34_000_000)slow++
                worst=maxOf(worst,elapsed)
                if(now-sample>=5_000_000_000L){
                    Log.i("Arcade","fps=%.1f frames=$frames over34ms=$slow maxMs=${worst/1000000} hw=${canvas.isHardwareAccelerated}".format(frames*1e9/(now-sample)))
                    sample=0
                }
            }
        } else sample=0
        canvas.scale(width/360f,height/640f)
        for(b in buttons)b.setEmpty()
        if(drawScene(canvas,minOf(maxDelta,elapsed/1e9))) postInvalidateOnAnimation()
        else last=0
    }

    protected fun Canvas.panel(x:Int,y:Int,w:Int,h:Int,color:Int,r:Float=10f) {
        brush.color=color
        drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r,r,brush)
    }
    protected fun Canvas.label(s:String,x:Int,y:Int,size:Int,color:Int,font:Typeface=body,limit:Int=345){
        brush.color=color
        brush.typeface=font
        brush.textAlign=Paint.Align.CENTER
        brush.textSize=size.toFloat()
        val w=brush.measureText(s)
        if(w>limit)brush.textSize*=limit/w
        drawText(s,x.toFloat(),y.toFloat(),brush)
    }
    protected fun Canvas.dot(x:Float,y:Float,r:Float,c:Int){
        brush.color=c
        drawCircle(x,y,r,brush)
    }
    protected fun Canvas.button(id:Int,s:String,x:Int,y:Int,w:Int,h:Int,bg:Int,fg:Int,size:Int=16,r:Float=10f){
        buttons[id].set(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        val down=pressed==id && inside
        // Keep the full hit box while the face compresses, even on short buttons.
        val drop=if(h>=36 && w>=34 && Color.alpha(bg)>200) 2 else 0
        val top=if(down)y+drop else y
        if(drop!=0&&!down)panel(x,y+drop,w,h-drop,Color.rgb(
            Color.red(bg)*2/3,Color.green(bg)*2/3,Color.blue(bg)*2/3),r)
        panel(x,top,w,h-drop,if(down)fg else bg,r)
        if(drop!=0){
            edge.color=if(down)0x26000000 else 0x30ffffff
            drawRoundRect(x+.5f,top+.5f,x+w-.5f,top+h-drop-.5f,r,r,edge)
        }
        label(s,x+w/2,top+(h-drop)/2+size/3,size,if(down)bg else fg,heavy,w-10)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        val i=e.actionIndex
        val id=e.getPointerId(i)
        val x=e.getX(i)*360/width
        val y=e.getY(i)*640/height
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                val b=buttons.indexOfFirst { it.contains(x,y) }
                if(b>=0 && pressed<0){
                    pressed=b
                    finger=id
                    inside=true
                }else if(b<0)playTouch(e,x,y)
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP -> {
                if(id==finger){
                    val b=pressed
                    pressed=-1
                    finger=-1
                    if(b>=0 && buttons[b].contains(x,y)) {
                        clearButtons()
                        activate(b)
                    }
                }else playTouch(e,x,y)
            }
            MotionEvent.ACTION_MOVE -> {
                if(pressed>=0){
                    val j=e.findPointerIndex(finger)
                    inside=j>=0 && buttons[pressed].contains(e.getX(j)*360/width,e.getY(j)*640/height)
                }
                playTouch(e,x,y)
            }
            MotionEvent.ACTION_CANCEL -> {
                clearButtons()
                playTouch(e,x,y)
            }
            else ->playTouch(e,x,y)
        }
        invalidate()
        return true
    }
}
