package com.swordfish.touchinput.radial.layouts.shared

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.swordfish.touchinput.controller.R
import com.swordfish.touchinput.radial.controls.LemuroidControlButton
import gg.padkit.PadKitScope
import gg.padkit.ids.Id
import gg.padkit.layouts.radial.secondarydials.LayoutRadialSecondaryDialsScope

/**
 * Lemuroid Plus: the DS / 3DS "swap screens" touch button (owner, 2026-12-08). It sends a key no core
 * uses; the app turns it into a screen swap. Shown only while the game is in single screen.
 */
object ScreenSwapButton {
    /** Not a real button on any system: the app catches it before it reaches the core. */
    const val KEYCODE = KeyEvent.KEYCODE_BUTTON_16

    /** Set by the app: true while a DS or 3DS game shows one screen at a time. */
    var visible: Boolean by mutableStateOf(false)
}

/** The swap button at [angle] when visible; otherwise an empty spot (keeps the layout the same). */
context(PadKitScope, LayoutRadialSecondaryDialsScope)
@Composable
fun SecondaryButtonSwapScreens(angle: Float) {
    if (ScreenSwapButton.visible) {
        LemuroidControlButton(
            modifier = Modifier.radialPosition(angle),
            id = Id.Key(ScreenSwapButton.KEYCODE),
            icon = R.drawable.button_swap_screen,
        )
    } else {
        Box(modifier = Modifier.fillMaxSize().radialPosition(angle))
    }
}
