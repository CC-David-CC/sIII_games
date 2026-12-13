package com.ksu.phonegames.sudoku

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import com.ksu.phonegames.core.*
import kotlin.math.*

internal class Desk(context:Context, prefs:SharedPreferences, private val audio:GameAudio<Cue>) :
    ArcadeView(context,audio) {
    private enum class Page { HOME, BOOK, PLAY, PAUSE, RULES, RESET, WIN }
    private val library=Library(context,prefs)
    private val levels=listOf("Gentle","Steady","Tricky")
    private val sizes=listOf("Mini","Decimal","Hex")
    private val paper=Paper()
    private var page=Page.HOME
    private var previous=Page.HOME
    private var base=0
    private lateinit var board:Board
    private val puzzle get()=board.puzzle
    private var pending:Puzzle.Step?=null
    private var checking=false
    private var message=""
    private var started=0L
    private var pressed=-1
    private var finger=-1
    private var preview=-1
    private var sliding=false
    private val glyphs=Puzzle.SYMBOLS.map { it.toString() }
    private data class Hit(val x:Int,val y:Int,val w:Int,val h:Int,val act:()->Unit) {
        fun covers(a:Int,b:Int)=a in x until x+w && b in y until y+h
    }
    private val hits=ArrayList<Hit>()
    private fun hit(x:Int,y:Int,w:Int,h:Int,act:()->Unit){
        hits.add(Hit(x,y,w,h,act))
    }
    private fun Paper.key(s:String,x:Int,y:Int,w:Int,h:Int,bg:Int=SEA,fg:Int=IVORY,
                          size:Int=28,enabled:Boolean=true,action:()->Unit) {
        val down=enabled && pressed==hits.size
        if(enabled)hit(x,y,w,h,action)
        if(enabled && !down)rect(x,y+3,w,h,0x27042d34,17)
        rect(x,y+if(down)3 else 0,w,h,if(down)GOLD else if(enabled)bg else 0xffe3e5d9.toInt(),17)
        text(s,x+w/2,y+h/2,size,if(down)INK else if(enabled)fg else 0xff7a8986.toInt(),w-14)
    }
    init {
        isFocusable=true
        library.active?.let {
            board=library.load(it)
            base=it-it%30
            page=if(board.solved())Page.WIN else Page.PAUSE
        }
    }
    private fun two(i:Int)=i.toString().padStart(2,'0')
    private fun clock(t:Long):String {
        val s=(t/1000).toInt()
        return (if(s>=3600)"${s/3600}:" else "")+two(s/60%60)+":"+two(s%60)
    }
    private fun time()=board.elapsedMs+if(page==Page.PLAY)SystemClock.elapsedRealtime()-started else 0L
    private fun checkpoint(){
        if(page==Page.PLAY){
            val now=SystemClock.elapsedRealtime()
            board.elapsedMs+=now-started
            started=now
        }
    }
    private fun resetTouch(){finger=-1;pressed=-1;preview=-1;sliding=false}
    private fun clearPrompt(){message="";checking=false;pending=null}
    private fun show(next:Page) {
        if(page==Page.PLAY)checkpoint()
        if(next==Page.PLAY)started=SystemClock.elapsedRealtime()
        if(page==Page.PLAY || next==Page.PLAY || next==Page.HOME || next==Page.BOOK || next==Page.WIN){
            if(::board.isInitialized)library.save(board,next!=Page.HOME && next!=Page.BOOK)
        }
        resetTouch()
        hits.clear()
        clearPrompt()
        page=next
        invalidate()
    }
    private fun open(id:Int,fresh:Boolean=false) {
        base=id-id%30
        board=library.load(id,fresh)
        show(if(board.solved())Page.WIN else Page.PLAY)
    }
    private fun rules(){previous=page;show(Page.RULES)}
    private fun volume(){audio.effects=!audio.effects;if(audio.effects)audio.play(Cue.INK)}
    override fun back():Boolean{
        when(page){
            Page.HOME->return false
            Page.PLAY->show(Page.PAUSE)
            Page.RESET,Page.RULES->show(previous)
            else->show(Page.HOME)
        }
        return true
    }
    override fun activate(id:Int) {}
    override fun pause(){
        resetTouch()
        if(page==Page.PLAY)show(Page.PAUSE)
    }
    override fun save(out:Bundle) {
        if(page==Page.PLAY){checkpoint();library.save(board)}
    }
    private fun status():String=when(page) {
        Page.PLAY -> "Sudoku ${puzzle.id+1}. ${board.left()} empty. Row ${board.selected/puzzle.size+1}, column ${board.selected%puzzle.size+1}. "+
            (if(board.zoom)"Zoom. " else "")+(if(board.pencil)"Notes. " else "")+message
        Page.WIN -> "Solved ${puzzle.id+1}. ${board.assists()} helps"
        Page.BOOK -> "Puzzles ${base+1} to ${base+30}"
        Page.PAUSE -> "Paused ${puzzle.id+1}"
        Page.RESET -> "Restart puzzle?"
        Page.RULES -> "How to play"
        Page.HOME -> "Sudoku. ${levels[library.level]}. ${library.total(0,Puzzle.COUNT)} solved"
    }
    override fun drawScene(c:Canvas,dt:Double):Boolean {
        c.scale(.5f,.5f)
        hits.clear()
        paper.c=c
        paper.sheet()
        when(page){
            Page.HOME->paper.home()
            Page.BOOK->paper.book()
            Page.PLAY->paper.playfield()
            Page.PAUSE->paper.paused()
            Page.RULES->paper.rulesPage()
            Page.RESET->paper.confirm()
            Page.WIN->paper.win()
        }
        val s=status()
        if(contentDescription!=s)contentDescription=s
        if(page==Page.PLAY)postInvalidateDelayed(1000L-time()%1000L)
        return false
    }
    private fun Paper.home(){
        landscape()
        text("S  I I I     /     5 1",45,54,23,GOLD,295,bold,true)
        text("Sudoku",40,124,84,IVORY,306,display,true)
        text("${library.total(0,Puzzle.COUNT)} of 270 solved",45,189,27,IVORY,330,bold,true)
        text("CHOOSE A DIFFICULTY",40,384,24,MUTED,480,bold,true)
        for(i in 0..2) {
            val active=library.level==i
            key(levels[i],36+i*219,420,210,78,if(active)INK else MINT,if(active)IVORY else INK,30) {
                library.level=i;audio.play(Cue.PAPER)
            }
        }
        for(i in 0..2){
            val y=534+i*200
            val start=i*90+library.level*30
            val id=library.current(start)
            val n=Puzzle.sizeFor(start)
            val color=intArrayOf(SEA,0xff38639a.toInt(),0xff88485b.toInt())[i]
            val lower=library.total(start,30)
            val verb=when {library.lastSolved(id)->"Solved"
                library.saved(id)->"Resume";else->"Play"}
            rect(36,y+6,648,176,0x22092d36,26)
            rect(36,y,648,176,if(pressed==hits.size)MINT else IVORY,26)
            hit(36,y,506,176){open(id)}
            gridIcon(114,y+87,n,color)
            text("${sizes[i]}   $n × $n",199,y+40,36,INK,329,bold,true)
            val boxes=if(i==2)"4 × 4" else "2 × ${n/2}"
            text((if(i==2)"0–9, A–F" else "0–${n-1}")+"   ·   $boxes boxes",199,y+88,26,MUTED,330,plain,true)
            text("$verb  ${two(id%30+1)}    ›",199,y+135,28,color,315,bold,true)
            line(542,y+25,542,y+151,2f,LINES)
            if(pressed==hits.size)rect(551,y+8,122,160,MINT,15)
            hit(543,y,141,176){base=start;show(Page.BOOK)}
            for(k in 0..8) rect(584+k%3*22,y+38+k/3*22,16,16,if(k<lower*9/30)GOLD else color,3)
            text("$lower / 30",614,y+129,25,INK,122)
        }
        key(if(audio.effects)"Sound on" else "Sound off",36,1155,310,82,MINT,INK){volume()}
        key("How to play",364,1155,320,82,INK,IVORY){rules()}
    }
    private fun Paper.book(){
        landscape()
        text(sizes[base/90],44,90,65,IVORY,345,display,true)
        text("${levels[base/30%3]}    /    ${library.total(base,30)} solved",44,166,28,IVORY,386,bold,true)
        text("Pick a puzzle",360,390,43,INK,656,display)
        for(i in 0..29){
            val id=base+i
            val x=38+i%5*131
            val y=446+i/5*103
            val done=library.done(id)
            key(two(i+1),x,y,119,87,when{done->SEA;library.saved(id)->GOLD;else->IVORY},if(done)IVORY else INK,36){open(id)}
            if(done){
                line(x+89,y+19,x+96,y+26,4f,IVORY)
                line(x+96,y+26,x+108,y+11,4f,IVORY)
            }else if(library.saved(id))dot(x+99,y+18,6,INK)
        }
        dot(130,1101,9,GOLD);text("Started",214,1100,28)
        dot(385,1101,9,SEA);text("Solved",466,1100,28)
        key("Home",40,1153,640,86,INK){show(Page.HOME)}
    }
    private fun Paper.rulesPage(){
        text("How to play",360,87,59,INK,654,display)
        text("Every row, column and outlined box needs",360,183,30,INK,646,plain)
        text("one of each symbol. Zero counts too.",360,225,30,INK,646,plain)
        for(i in 0..2){
            val y=330+i*123
            gridIcon(110,y,Puzzle.sizeFor(i*90),SEA)
            text(listOf("Mini   •   0 to 5","Decimal   •   0 to 9","Hex   •   0 to 9 and A to F")[i],204,y-18,32,INK,469,bold,true)
            text(listOf("2 rows by 3 columns per box","2 rows by 5 columns per box","4 rows by 4 columns per box")[i],204,y+24,26,MUTED,475,plain,true)
        }
        val tips=listOf("Tap a blank, then a symbol. Dark clues stay fixed.",
            "A red underline marks a repeat. Erase clears a cell.",
            "Notes toggles pencil marks. Undo brings them back.",
            "Zoom enlarges a box. Tap the arrows to move.",
            "Check finds mistakes. Hint explains one deduction.",
            "Either counts as help. You can still finish the puzzle.",
            "Tap the small grid at Home to choose a puzzle.",
            "Your last position in each puzzle saves automatically.")
        for(i in tips.indices)text(tips[i],42,701+52*i,27,INK,636,plain,true)
        key("Got it",40,1146,640,92){show(previous)}
    }
    private fun Paper.heading(title:String) {
        landscape()
        text(title,40,113,66,IVORY,414,display,true)
        text("${sizes[puzzle.id/90]}    /    ${levels[puzzle.id/30%3]}    /    ${two(puzzle.id%30+1)}",43,193,27,GOLD,384,bold,true)
    }
    private fun Paper.paused(){
        heading("Paused")
        text("${board.left()} empty    •    ${clock(board.elapsedMs)}",360,411,37,INK)
        key("Resume",48,482,624,102){show(Page.PLAY)}
        key("Fill notes",48,623,299,93,MINT,INK){show(Page.PLAY);edit(Board.FILL)}
        key("Restart",372,623,300,93,MINT,INK){previous=Page.PAUSE;show(Page.RESET)}
        key("How to play",48,751,299,93,IVORY,INK){rules()}
        key(if(audio.effects)"Sound on" else "Sound off",372,751,300,93,IVORY,INK){volume()}
        key("Choose puzzle",48,898,624,93,INK){show(Page.BOOK)}
        key("Home",48,1033,624,93,IVORY,INK){show(Page.HOME)}
        text("Your moves are saved on this phone.",360,1198,26,MUTED,633,plain)
    }
    private fun Paper.confirm(){
        heading("Restart?")
        text("Start this puzzle again?",360,488,44,INK,630,display)
        text("Entries, notes and undo history will clear.",360,601,29,INK,642,plain)
        text("Your best times and other puzzles stay safe.",360,653,29,INK,642,plain)
        key("Keep my board",45,820,630,97,SEA){show(previous)}
        key("Start over",45,958,630,97,RED){open(puzzle.id,true)}
    }
    private fun Paper.win(){
        heading("Solved!")
        val helped=board.assists()>0
        text(if(helped)"Solved with help" else "Solved on your own",360,424,43,INK,650,display)
        text(clock(board.elapsedMs),360,550,84,SEA,645)
        val best=library.best(puzzle.id,helped)
        text((if(helped)"Best with help" else "Solo best")+"   "+clock(best),360,634,30,INK)
        val count=library.total(base,30)
        for(i in 0..29)rect(60+i*20,727,15,20,if(library.done(base+i))SEA else LINES,4)
        text("$count of 30 puzzles solved",360,796,31,INK)
        val next=library.next(puzzle.id)
        key(if(next<0)"Choose difficulty" else "Next puzzle",40,880,640,100) {
            if(next<0)show(Page.HOME) else open(next)
        }
        key("Play again",40,1022,306,90,IVORY,INK){previous=Page.WIN;show(Page.RESET)}
        key("All puzzles",370,1022,310,90,IVORY,INK){show(Page.BOOK)}
        key("Home",40,1147,640,85,INK){show(Page.HOME)}
    }
    private fun persist(){
        checkpoint()
        library.save(board)
    }
    private fun changed() {
        if(board.solved()){
            audio.play(Cue.FINISH)
            show(Page.WIN)
        }else {
            if(board.left()==0)message="Full board • check the underlined repeats"
            else if(board.conflict(board.selected))message="Repeated symbol in a row, column or box"
            persist()
        }
    }
    private fun edit(command:Int){
        val cell=board.selected
        clearPrompt()
        if(!board.play(cell,command)){
            message=when {
                command==Board.FILL->"All candidates are already shown"
                puzzle.given(cell)>=0->"Printed clue • choose a blank cell"
                command in 16..31->"Erase this entry before making notes"
                else->"No change"
            }
            return
        }
        if(command==Board.FILL){board.pencil=true;message="Candidates added • Undo restores your notes"}
        audio.play(if(command<16)Cue.INK else Cue.PAPER)
        changed()
    }
    private fun checkGrid() {
        clearPrompt()
        board.usedHelp()
        checking=true
        val first=board.firstWrong()
        if(first<0){ message="Every entry is correct so far";audio.play(Cue.BELL) }
        else {
            board.selected=first
            message="Check the underlined entries"
        }
        persist()
    }
    private fun hint(){
        val step=pending
        if(step!=null){
            board.pencil=false
            edit(if(step.digit<0)Board.ERASE else step.digit)
            return
        }
        clearPrompt()
        val next=board.hint() ?: return
        pending=next
        board.usedHelp()
        board.selected=next.cell
        message=when(next.reason){
            "mistake"->"This entry blocks the solution. Clear it?"
            "cell"->"Only ${glyphs[next.digit]} fits this cell"
            else->"Only place for ${glyphs[next.digit]} in this ${next.reason}"
        }
        audio.play(Cue.BELL)
        persist()
    }
    private fun Paper.playfield(){
        val n=puzzle.size
        val focus=if(preview>=0)preview else board.selected
        val left=board.left()
        val total=puzzle.blanks
        val count=IntArray(n)
        for(i in 0 until n*n)if(board.value(i)>=0)count[board.value(i)]++
        key("Pause",22,18,133,77,INK,IVORY,26){show(Page.PAUSE)}
        text("${sizes[base/90]}  ${two(puzzle.id%30+1)}",360,42,37,INK,332,display)
        text("${levels[base/30%3]}   ·   $n × $n",360,86,24,MUTED,334)
        text(clock(time()),621,59,31,INK,152)
        text("$left empty",24,124,23,MUTED,292,bold,true)
        rect(24,147,325,10,LINES,5)
        rect(24,147,325*(total-left)/total,10,SEA,5)
        key("Check",374,110,144,54,MINT,INK,25){checkGrid()}
        key(if(board.zoom)"Full grid" else "Zoom",533,110,163,54,if(board.zoom)INK else MINT,if(board.zoom)IVORY else INK,25){
            board.zoom=!board.zoom
            clearPrompt()
            persist()
        }
        rect(20,180,680,680,0x260b303b,8)
        if(board.zoom) zoomed(focus) else grid(24,180,n,n,672/n,focus,-1)
        val desc=when {
            preview>=0->"Row ${focus/n+1}    •    Column ${focus%n+1}"
            message.isNotEmpty()->message
            board.pencil->"Notes on    •    Tap a symbol to toggle it"
            puzzle.given(focus)>=0->"Printed clue    •    Tap a blank to write"
            left==total->"Tap a blank, then a symbol. Zero counts."
            else->"Row ${focus/n+1}    •    Column ${focus%n+1}    •    Box ${puzzle.box(focus)+1}"
        }
        if(pending!=null)rect(24,865,672,55,GOLD,14)
        text(desc,360,892,27,if(checking&&board.firstWrong()>=0) RED else INK,651)
        key("Undo",24,935,123,86,IVORY,INK,26,board.canUndo()){
            clearPrompt();board.undo();changed()
        }
        key("Redo",157,935,123,86,IVORY,INK,26,board.canRedo()){
            clearPrompt();board.redo();changed()
        }
        key("Erase",290,935,123,86,IVORY,INK,26){edit(Board.ERASE)}
        key("Notes",423,935,129,86,if(board.pencil)GOLD else IVORY,INK,26){
            board.pencil=!board.pencil;clearPrompt();persist()
        }
        key(if(pending==null)"Hint" else if(pending!!.digit<0)"Clear" else "Apply",562,935,134,86,
            if(pending==null)MINT else GOLD,INK,27){hint()}
        val columns=if(n==6)6 else n/2
        val keyHeight=if(n==6)178 else 94
        for(d in 0 until n){
            val a=24+(d%columns)*672/columns
            val b=24+(d%columns+1)*672/columns
            val y=(if(n==6)1057 else 1047)+(d/columns)*109
            val marked=board.pencil && board.notes(focus) and (1 shl d)!=0
            val same=board.value(focus)==d
            val col=when {
                pressed==hits.size || marked || same -> GOLD
                count[d]==n -> 0xffbed0c9.toInt()
                board.pencil -> MINT
                else -> INK
            }
            val textColor=if(col==INK)IVORY else INK
            rect(a+3,y,b-a-6,keyHeight,col,15)
            hit(a,y-4,b-a,keyHeight+9){edit(d+if(board.pencil)Board.NOTE else 0)}
            text(glyphs[d],(a+b)/2,if(n==6)y+66 else y+42,if(n==6)59 else 43,textColor)
            if(n==6){
                for(k in 0..5)dot((a+b)/2-35+k*14,y+130,5,if(k<count[d])GOLD.takeIf{col!=GOLD}?:INK else 0x447ca09a)
            }else{
                val len=(b-a-31)
                rect(a+16,y+78,len,5,if(textColor==IVORY)MUTED else LINES,3)
                rect(a+16,y+78,len*min(count[d],n)/n,5,if(col==INK)GOLD else SEA,3)
            }
        }
    }
    private fun Paper.zoomed(focus:Int){
        val box=puzzle.box(focus)
        val unit=zoomSize()
        val x0=360-unit*puzzle.cols/2
        val y0=514-unit*puzzle.rows/2
        rect(24,180,672,672,IVORY,10)
        text("BOX   ${box+1}   /   ${puzzle.size}",360,230,27,MUTED)
        for(i in 0 until puzzle.cols)text((puzzle.cellInBox(box,i)%puzzle.size+1).toString(),
            x0+i*unit+unit/2,y0-29,24,MUTED)
        for(i in 0 until puzzle.rows)text((puzzle.cellInBox(box,i*puzzle.cols)/puzzle.size+1).toString(),
            x0-30,y0+i*unit+unit/2,24,MUTED)
        grid(x0,y0,puzzle.cols,puzzle.rows,unit,focus,box)
        key("‹  Prev",43,748,191,79,MINT,INK,27){shiftBox(-1)}
        key("Next  ›",486,748,191,79,MINT,INK,27){shiftBox(1)}
        text("R${focus/puzzle.size+1}    C${focus%puzzle.size+1}",360,788,26,INK,224)
    }
    private fun shiftBox(delta:Int){
        val b=(puzzle.box(board.selected)+puzzle.size+delta)%puzzle.size
        board.selected=(0 until puzzle.size).map {puzzle.cellInBox(b,it)}.firstOrNull {board.value(it)<0}?:puzzle.cellInBox(b,0)
        clearPrompt()
        persist()
    }
    private fun zoomSize()=when(puzzle.size){6->166;10->110;else->106}
    private fun Paper.grid(x0:Int,y0:Int,cols:Int,rows:Int,unit:Int,focus:Int,box:Int){
        val f=board.value(focus)
        for(r in 0 until rows)for(c in 0 until cols){
            val i=if(box<0)r*cols+c else puzzle.cellInBox(box,r*cols+c)
            val d=board.value(i)
            val given=puzzle.given(i)>=0
            val error=board.conflict(i) || (checking && board.wrong(i))
            val x=x0+c*unit;val y=y0+r*unit
            val same=f>=0 && f==d
            val bg=when {
                i==focus -> GOLD
                error -> 0xffffddd3.toInt()
                same -> 0xffa6d4c4.toInt()
                puzzle.peers(i,focus) -> 0xffdeeee6.toInt()
                else -> IVORY
            }
            rect(x,y,unit,unit,bg)
            if(d>=0) {
                val col=when {error->RED;given->INK;else->SEA}
                text(glyphs[d],x+unit/2,y+unit/2,unit*68/100,col,unit,if(given)bold else plain)
                if(!given && !error)dot(x+unit*84/100,y+unit*80/100,max(2,unit/28),SEA)
                if(error)line(x+unit/4,y+unit*85/100,x+unit*3/4,y+unit*85/100,max(3f,unit*.055f),RED)
            }else if(board.notes(i)!=0) {
                val w=unit/puzzle.cols
                val h=unit/puzzle.rows
                for(k in 0 until puzzle.size)if(board.notes(i) and (1 shl k)!=0)
                    text(glyphs[k],x+((2*(k%puzzle.cols)+1)*unit)/(2*puzzle.cols),
                        y+((2*(k/puzzle.cols)+1)*unit)/(2*puzzle.rows),min(29,min(w,h)),MUTED,w)
            }
        }
        for(i in 0..cols) {
            val thick=i%puzzle.cols==0
            line(x0+i*unit,y0,x0+i*unit,y0+unit*rows,if(thick)4f else 1.5f,if(thick)INK else LINES)
        }
        for(i in 0..rows) {
            val thick=i%puzzle.rows==0
            line(x0,y0+i*unit,x0+unit*cols,y0+i*unit,if(thick)4f else 1.5f,if(thick)INK else LINES)
        }
    }
    private fun cell(x:Int,y:Int):Int{
        if(page!=Page.PLAY)return -1
        val n=puzzle.size
        if(board.zoom){
            val unit=zoomSize()
            val dx=x-360+unit*puzzle.cols/2
            val dy=y-514+unit*puzzle.rows/2
            if(dx !in 0 until unit*puzzle.cols || dy !in 0 until unit*puzzle.rows)return -1
            return puzzle.cellInBox(puzzle.box(board.selected),dy/unit*puzzle.cols+dx/unit)
        }
        val unit=672/n
        if(x !in 24 until 24+n*unit || y !in 180 until 180+n*unit)return -1
        return (y-180)/unit*n+(x-24)/unit
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val event=e
        val x=floor(event.x*720/width).toInt()
        val y=floor(event.y*1280/height).toInt()
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN->{
                resetTouch()
                finger=event.getPointerId(0)
                preview=cell(x,y)
                sliding=preview>=0
                if(!sliding)pressed=hits.indexOfFirst{it.covers(x,y)}
            }
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_POINTER_UP,MotionEvent.ACTION_CANCEL->resetTouch()
            MotionEvent.ACTION_MOVE->if(finger==event.getPointerId(0)){
                if(sliding)preview=cell(x,y)
                else if(hits.getOrNull(pressed)?.covers(x,y)!=true)pressed=-1
            }
            MotionEvent.ACTION_UP->if(finger==event.getPointerId(0)){
                val choice=if(sliding)cell(x,y) else -1
                val target=hits.getOrNull(pressed)?.takeIf{it.covers(x,y)}
                resetTouch()
                if(choice>=0){
                    board.selected=choice
                    clearPrompt()
                    if(board.conflict(choice))message="Repeated symbol in a row, column or box"
                }else target?.act?.invoke()
            }
        }
        invalidate()
        return true
    }
}
