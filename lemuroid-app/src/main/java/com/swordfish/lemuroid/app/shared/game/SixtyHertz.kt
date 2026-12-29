package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import kotlin.math.abs

/**
 * Games run at 60 fps. On 90 Hz screens that can't show evenly (scrolling judders), so while a
 * game is open we ask for the screen's 60 Hz mode at the same resolution, when there is one.
 * 120 Hz-only screens are left alone (60 fps shows evenly there). The game's menu asks too, so the
 * screen doesn't switch when it opens and closes (owner, 2026-12-29).
 */
@Suppress("DEPRECATION")
internal fun Activity.preferSixtyHertz() {
    runCatching {
        val display = windowManager.defaultDisplay ?: return
        val current = display.mode
        // Always asked, also when the screen is at 60 Hz right now: after turning the phone the
        // game's new window had no request, and the screen went back to 90/120 Hz, so the game
        // ran too fast, then too slow, with broken sound (hiccup log, owner 2026-12-24).
        val sixty =
            display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .filter { abs(it.refreshRate - 60f) < 1f }
                .minByOrNull { abs(it.refreshRate - 60f) } ?: return
        if (window.attributes.preferredDisplayModeId == sixty.modeId) return
        window.attributes = window.attributes.apply { preferredDisplayModeId = sixty.modeId }
    }
}
