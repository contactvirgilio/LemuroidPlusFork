package com.swordfish.lemuroid.app.shared.game

/*
 * Tap to pause (owner, 2026-12-21): with this on, one tap on the game picture (not on the touch
 * controls or the shortcuts) pauses the game: the picture dims, the sound stops and a "Paused" card
 * shows; another tap resumes. On DS and 3DS only the top screen pauses (the bottom one is touch
 * input). Off by default.
 */
object TapToPause {
    const val KEY = "pref_key_tap_to_pause"
}
