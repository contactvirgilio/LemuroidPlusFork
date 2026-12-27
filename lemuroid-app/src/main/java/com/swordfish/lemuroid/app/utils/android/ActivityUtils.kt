package com.swordfish.lemuroid.app.utils.android

import androidx.activity.compose.setContent
import android.app.Activity
import androidx.appcompat.app.AlertDialog

// TODO COMPOSE... How do they look in the post compose world?
fun Activity.displayErrorDialog(
    messageId: Int,
    actionLabelId: Int,
    action: () -> Unit,
) {
    displayErrorDialog(resources.getString(messageId), resources.getString(actionLabelId), action)
}

fun Activity.displayErrorDialog(
    message: String,
    actionLabel: String,
    action: () -> Unit,
) {
    // Our card, not Android's dialog (owner, 2026-12-27). These screens have no card of their own,
    // so the card is drawn on them; the action (usually closing the screen) also runs on Back.
    val card =
        com.swordfish.lemuroid.app.shared.ui.CenterCards.Choice(
            title = "",
            value = "",
            hint = message,
            secondary = null,
            primary = actionLabel,
            onSecondary = {},
            onPrimary = action,
            onDismiss = action,
        )
    val component = this as? androidx.activity.ComponentActivity
    if (component != null) {
        component.setContent {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.LibraryTheme {
                com.swordfish.lemuroid.app.mobile.shared.compose.ui.CenterCardHost()
            }
        }
        com.swordfish.lemuroid.app.shared.ui.CenterCards.ask(card)
    } else {
        AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton(actionLabel) { _, _ -> action() }
            .setCancelable(false)
            .show()
    }
}
