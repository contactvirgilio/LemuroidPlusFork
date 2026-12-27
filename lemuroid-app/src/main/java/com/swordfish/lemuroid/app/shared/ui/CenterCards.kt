package com.swordfish.lemuroid.app.shared.ui

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Short messages shown as the card in the middle of the screen (the same card the game buttons use
 * for the filter and scaling), instead of Android toasts.
 */
object CenterCards {
    data class Message(
        val title: String,
        val value: String,
        val millis: Long,
        val id: Long = System.nanoTime(),
    )

    private val state = MutableStateFlow<Message?>(null)
    val messages: StateFlow<Message?> = state

    /** True while a screen that can draw the card is on show. */
    @Volatile
    var hostAttached: Boolean = false

    fun show(
        title: String,
        value: String,
        millis: Long = DEFAULT_MILLIS,
    ) {
        state.value = Message(title, value, millis)
    }

    /**
     * Shows the card. On a screen with no card (the folder picker) it waits and shows when the
     * library is back (owner, 2026-12-27: no Android toasts anywhere).
     */
    @Suppress("UNUSED_PARAMETER")
    fun showOrToast(
        activity: Activity,
        title: String,
        value: String,
        millis: Long = DEFAULT_MILLIS,
    ) {
        show(title, value, millis)
    }

    /** A card that waits for a choice between two buttons; tapping outside it cancels. */
    data class Choice(
        val title: String,
        val value: String,
        val hint: String,
        /** Left button; null for a card with only the main button (error cards). */
        val secondary: String?,
        val primary: String,
        val onSecondary: () -> Unit,
        val onPrimary: () -> Unit,
        /** Optional third choice, a small text link under the buttons ("Don't ask again"). */
        val tertiary: String? = null,
        val onTertiary: () -> Unit = {},
        /** Tapping outside or Back: after closing. */
        val onDismiss: () -> Unit = {},
        val id: Long = System.nanoTime(),
    )

    private val choiceState = MutableStateFlow<Choice?>(null)
    val choices: StateFlow<Choice?> = choiceState

    fun ask(choice: Choice) {
        choiceState.value = choice
    }

    fun closeChoice() {
        choiceState.value = null
    }

    fun dismiss() {
        state.value = null
    }

    fun clear(id: Long) {
        if (state.value?.id == id) state.value = null
    }

    const val DEFAULT_MILLIS = 1500L
}
