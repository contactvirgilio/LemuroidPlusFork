package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/*
 * The library hides the status bar (MainActivity.hideStatusBar), but a bottom sheet or dialog is a
 * window of its own: while it's open the status bar came back, and when it closed the library hid it
 * again, so the top edge flickered (owner, 2026-12-21, adding a favourite on the phone). Call this
 * inside the sheet or dialog to keep the status bar hidden there too.
 */
@Composable
fun KeepStatusBarHidden() {
    val view = LocalView.current
    DisposableEffect(view) {
        hideStatusBar(view)
        // The window may get its insets controller only once attached.
        view.post { hideStatusBar(view) }
        onDispose { }
    }
}

private fun hideStatusBar(view: View) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.statusBars())
            }
        } else {
            @Suppress("DEPRECATION")
            view.rootView.systemUiVisibility =
                view.rootView.systemUiVisibility or View.SYSTEM_UI_FLAG_FULLSCREEN
        }
    }
}
