package com.ksu.phonegames.core

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Menus and results must fit without scrolling because a touch starts the game. */
private class GameOverlay(activity: Activity) : TextView(activity) {
    private val icon = activity.applicationInfo.loadIcon(activity.packageManager)
    private val density = resources.displayMetrics.density
    private val accent = 0xFF79EBDC.toInt()

    init {
        gravity = Gravity.CENTER
        setTextColor(0xFFE1EAF6.toInt())
        val padding = (16 * density).toInt()
        setPadding(padding, padding, padding, padding)
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xF421324C.toInt(), 0xF5091123.toInt()))
        visibility = GONE
    }

    fun show(message: String?, menu: Boolean) {
        if (message == null) {
            visibility = GONE
            return
        }
        val heading = if (menu) "\uFFFC\n\n" else ""
        val styled = SpannableString(heading + message)
        if (menu) {
            val side = (80 * density).toInt()
            icon.setBounds(0, 0, side, side)
            styled.setSpan(ImageSpan(icon), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        fun highlight(start: Int, end: Int, scale: Float, color: Int) {
            val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            styled.setSpan(StyleSpan(Typeface.BOLD), start, end, flags)
            styled.setSpan(RelativeSizeSpan(scale), start, end, flags)
            styled.setSpan(ForegroundColorSpan(color), start, end, flags)
        }
        highlight(heading.length, heading.length + message.substringBefore('\n').length, 1.35f, Color.WHITE)
        val prompt = styled.lastIndexOf("\nTAP ")
        if (prompt >= 0) highlight(prompt + 1, styled.length, 1.12f, accent)
        text = styled
        visibility = VISIBLE
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = (MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight).coerceAtLeast(1)
        val height = MeasureSpec.getSize(heightSpec) - compoundPaddingTop - compoundPaddingBottom
        val metrics = resources.displayMetrics
        val measurePaint = android.text.TextPaint(paint)
        var size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18f, metrics)
        while (size > 12 * density) {
            measurePaint.textSize = size
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, measurePaint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            if (layout.height <= height) break
            size -= 1f
        }
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        super.onMeasure(widthSpec, heightSpec)
    }
}

class UiShell(private val activity: Activity) {
    private lateinit var session: Session
    private val overlay by lazy { GameOverlay(activity) }
    private val pausePanel by lazy {
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(80, 40, 80, 40)
            setBackgroundColor(0xED091123.toInt())
            // Block touches outside the buttons, including the activity's onTouchEvent.
            isClickable = true
            visibility = View.GONE
            addView(TextView(activity).apply {
                text = "PAUSED"
                setTextColor(Color.WHITE)
                textSize = 26f
                gravity = Gravity.CENTER
            })
            fun action(label: String, click: () -> Unit) {
                addView(Button(activity).apply {
                    text = label
                    textSize = 17f
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 }
                    setOnClickListener { click() }
                })
            }
            action("Resume") { session.togglePause() }
            action("Quit to menu") { session.showMenu() }
        }
    }

    val isPaused get() = pausePanel.visibility == View.VISIBLE

    /** Place a non-interactive caption over a GL control in normalized screen coordinates. */
    fun label(root: FrameLayout, text: String, x: Float, y: Float) {
        val caption = TextView(activity).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        root.addView(caption, FrameLayout.LayoutParams(-2, -2))
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            caption.x = root.width * x - caption.width / 2f
            caption.y = root.height * y - caption.height / 2f
        }
    }

    /** Per-frame renderers only need to post changes to the UI thread. */
    fun hudUpdates(hud: TextView): (String) -> Unit {
        var lastText = ""
        return { text ->
            if (text != lastText) {
                lastText = text
                activity.runOnUiThread { hud.text = text }
            }
        }
    }

    fun addTo(root: FrameLayout, hud: TextView) {
        // Window touches and GL coordinates now share the same screen origin.
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        hud.setShadowLayer(5f, 0f, 2f, Color.BLACK)
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        root.addView(pausePanel, FrameLayout.LayoutParams(-1, -1))
    }

    fun attach(s: Session) {
        session = s
        s.pushEnd = { message ->
            activity.runOnUiThread {
                pausePanel.visibility = if (s.isPaused) View.VISIBLE else View.GONE
                overlay.show(if (s.isPaused) null else message, s.inMenu)
            }
        }
        s.showMenu()
    }

    fun onBackPressed(): Boolean = when {
        session.isPlaying || session.isPaused -> {
            session.togglePause()
            true
        }
        session.inMenu -> false
        else -> {
            session.showMenu()
            true
        }
    }
}
