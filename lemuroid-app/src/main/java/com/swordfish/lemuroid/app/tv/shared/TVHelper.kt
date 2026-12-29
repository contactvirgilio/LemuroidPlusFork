package com.swordfish.lemuroid.app.tv.shared

import android.content.Context
import android.os.Build
import android.os.Environment
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.PixelStyleSetting
import com.swordfish.lemuroid.lib.storage.DirectoriesManager

object TVHelper {
    fun isSAFSupported(context: Context): Boolean {
        val packageManager = context.packageManager

        val isStandardHardware =
            listOf(
                !packageManager.hasSystemFeature("android.hardware.type.television"),
                !packageManager.hasSystemFeature("android.hardware.type.watch"),
                !packageManager.hasSystemFeature("android.hardware.type.automotive"),
            ).all { it }

        val isNotLegacyStorage =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Environment.isExternalStorageLegacy()

        return isStandardHardware || isNotLegacyStorage
    }

    /** On a TV with another theme than Pixel: Lemuroid's own TV screens (owner, 2026-12-29: Pixel is the default). */
    fun usesTVScreens(context: Context): Boolean {
        if (!isTV(context)) return false
        PixelStyleSetting.ensureWatching(context)
        return !PixelStyleSetting.enabled
    }

    /**
     * Android's folder picker is missing on many TVs. Ours lists real folders, so it's used whenever
     * the app may read them.
     */
    fun usesTVFolderPicker(context: Context): Boolean =
        isTV(context) && (!isSAFSupported(context) || DirectoriesManager.hasPublicStorageAccess(context))

    fun isTV(context: Context): Boolean {
        val packageManager = context.packageManager
        return packageManager.hasSystemFeature("android.hardware.type.television")
    }
}
