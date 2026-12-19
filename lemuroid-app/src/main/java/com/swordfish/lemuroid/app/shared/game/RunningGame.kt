package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import timber.log.Timber
import java.io.File

/**
 * The game left open in the background (owner, 2026-12-19): the library can name it, bring it
 * back, or ask it to close (saving first) so another game can start.
 */
object RunningGame {
    private const val NAME_FILE = "running_game.txt"
    private const val ACTION_CLOSE = ".action.CLOSE_RUNNING_GAME"

    /** Game side: remember which game this is. */
    fun remember(
        context: Context,
        name: String,
    ) {
        runCatching { File(context.filesDir, NAME_FILE).writeText(name) }
    }

    /** Library side: the open game's name, if a game is open. */
    fun name(context: Context): String? =
        runCatching { File(context.filesDir, NAME_FILE).readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** Library side: brings the open game's screen back. False if it couldn't be found. */
    fun bringToFront(activity: Activity): Boolean {
        val manager = activity.getSystemService(ActivityManager::class.java) ?: return false
        val task =
            runCatching {
                manager.appTasks.firstOrNull { task ->
                    val info = task.taskInfo
                    listOfNotNull(info.topActivity, info.baseActivity).any { it.className.endsWith("GameActivity") }
                }
            }.getOrNull() ?: return false
        return runCatching { task.moveToFront() }.onFailure { Timber.e(it, "Bringing the game back failed") }.isSuccess
    }

    /** Library side: asks the open game to save and close. */
    fun requestClose(context: Context) {
        context.sendBroadcast(Intent(context.packageName + ACTION_CLOSE).setPackage(context.packageName))
    }

    /** Game side: closes (saving first) when the library asks. */
    fun closeReceiver(
        context: Context,
        onClose: () -> Unit,
    ): BroadcastReceiver {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) = onClose()
            }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(context.packageName + ACTION_CLOSE),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        return receiver
    }
}
