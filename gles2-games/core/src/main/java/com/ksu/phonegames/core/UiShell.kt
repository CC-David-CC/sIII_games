package com.ksu.phonegames.core

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Shared end-of-round overlay + back-button routing. Games attach their
 * renderer [Session] once and add [end] to their root layout.
 */
class UiShell(private val activity: Activity) {

    private var session: Session? = null

    // Built lazily: an Activity's base context is not attached during field
    // initializers, so TextView(activity) would NPE there.
    lateinit var end: TextView
        private set

    private fun makeEnd() {
        if (::end.isInitialized) return
        end = TextView(activity).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 26f
            gravity = Gravity.CENTER
            setBackgroundColor(0xCC000000.toInt())
            setPadding(24, 24, 24, 24)
            visibility = View.GONE
        }
    }

    private lateinit var pausePanel: LinearLayout

    private fun makePause() {
        if (::pausePanel.isInitialized) return
        pausePanel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(56, 40, 56, 40)
            setBackgroundColor(0xEE14141C.toInt())
            visibility = View.GONE
            val title = TextView(activity).apply {
                text = "PAUSED"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 28f
                gravity = Gravity.CENTER
            }
            val resume = Button(activity).apply {
                text = "RESUME"
                textSize = 18f
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 28 }
                setOnClickListener { session?.togglePause() }
            }
            val quit = Button(activity).apply {
                text = "QUIT TO MENU"
                textSize = 18f
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
                setOnClickListener { session?.showMenu() }
            }
            addView(title)
            addView(resume)
            addView(quit)
        }
    }

    fun addTo(root: FrameLayout) {
        makeEnd()
        root.addView(end, FrameLayout.LayoutParams(-1, -1))
        makePause()
        root.addView(pausePanel, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
    }

    /** Wire overlay channel and show the start menu. */
    fun attach(s: Session) {
        makeEnd()
        session = s
        s.pushEnd = { t -> activity.runOnUiThread {
            val paused = session?.isPaused == true
            val panelUp = paused && ::pausePanel.isInitialized
            if (::pausePanel.isInitialized) {
                pausePanel.visibility = if (paused) View.VISIBLE else View.GONE
            }
            if (panelUp) {
                end.visibility = View.GONE
            } else if (t == null) {
                end.visibility = View.GONE
            } else {
                end.text = t
                end.visibility = View.VISIBLE
            }
        } }
        s.showMenu()
    }

    /**
     * Back-button routing shared by all games: pause/resume while playing,
     * menu from an end screen, exit from the menu. Returns true if the shell
     * consumed the press (so the activity stays alive).
     */
    /** True when a touch at (x,y) belongs to the visible pause panel, so the
     *  activity must not forward it to the renderer as a gameplay tap. */
    fun swallowTouch(x: Float, y: Float): Boolean {
        if (!::pausePanel.isInitialized || pausePanel.visibility != View.VISIBLE) return false
        val l = pausePanel.left
        val t = pausePanel.top
        return x >= l && x <= l + pausePanel.width && y >= t && y <= t + pausePanel.height
    }

    fun onBackPressed(): Boolean {
        val s = session ?: return false
        return when {
            s.isPlaying || s.isPaused -> { s.togglePause(); true }
            s.inMenu -> false
            else -> { s.showMenu(); true }
        }
    }
}
