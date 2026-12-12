package com.ksu.phonegames.clickcounter

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout

class MainActivity : Activity() {

    private var clickCount = 0
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        button = Button(this).apply {
            text = getString(R.string.click_me)
            setOnClickListener {
                clickCount++
                val plural = if (clickCount == 1) "" else "s"
                text = getString(R.string.clicked_times, clickCount, plural)
            }
        }

        layout.addView(button)
        setContentView(layout)
    }
}
