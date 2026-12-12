package com.ksu.phonegames.core

/**
 * Small level-progression helper so every game has the same campaign shape:
 * a bounded run of levels, a done flag, and standard overlay phrasing.
 */
class Campaign(val maxLevel: Int) {
    var level = 1
        private set
    var campaignDone = false
        private set

    fun reset() {
        level = 1
        campaignDone = false
    }

    /** True when the player advances to another level; false = campaign over. */
    fun advance(): Boolean {
        if (campaignDone || level >= maxLevel) {
            campaignDone = true
            return false
        }
        level++
        return true
    }

    fun levelOverlay(title: String, body: String, next: String): String =
        "$title\n\n$body\n\n$next"

    fun doneOverlay(title: String, body: String): String =
        "$title\n\n$body\n\nTAP FOR MENU"
}
