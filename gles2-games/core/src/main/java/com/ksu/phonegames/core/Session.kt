package com.ksu.phonegames.core

/**
 * Contract every game renderer implements so the shared UI shell can drive
 * menu / play / pause / end flow identically across all games.
 */
interface Session {
    /** Overlay text channel: null hides the overlay, a string shows it. */
    var pushEnd: ((String?) -> Unit)?

    val isPlaying: Boolean
    val isPaused: Boolean
    val inMenu: Boolean

    fun togglePause()
    fun showMenu()
}
