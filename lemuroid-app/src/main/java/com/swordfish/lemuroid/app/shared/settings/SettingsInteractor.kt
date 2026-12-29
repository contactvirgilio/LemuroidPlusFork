package com.swordfish.lemuroid.app.shared.settings

import android.content.Context
import com.swordfish.lemuroid.app.shared.library.LibraryIndexScheduler
import com.swordfish.lemuroid.app.shared.storage.cache.CacheCleanerWork
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.storage.DirectoriesManager

class SettingsInteractor(
    private val context: Context,
    private val directoriesManager: DirectoriesManager,
) {
    fun changeLocalStorageFolder() {
        if (com.swordfish.lemuroid.app.tv.shared.TVHelper.usesTVFolderPicker(context)) {
            com.swordfish.lemuroid.app.tv.folderpicker.TVFolderPickerLauncher.pickFolder(context)
        } else {
            StorageFrameworkPickerLauncher.pickFolder(context)
        }
    }

    fun changeSecondStorageFolder() {
        StorageFrameworkPickerLauncher.pickFolder(context, slot = 2)
    }

    fun removeSecondStorageFolder() {
        StorageFrameworkPickerLauncher.removeSecondFolder(context)
    }

    fun resetAllSettings() {
        SharedPreferencesHelper.getLegacySharedPreferences(context).edit().clear().apply()
        SharedPreferencesHelper.getSharedPreferences(context).edit().clear().apply()
        LibraryIndexScheduler.scheduleLibrarySync(context.applicationContext)
        CacheCleanerWork.enqueueCleanCacheAll(context.applicationContext)
        deleteDownloadedCores()
    }

    private fun deleteDownloadedCores() {
        directoriesManager.getCoresDirectory()
            .listFiles()
            ?.forEach { runCatching { it.deleteRecursively() } }
    }
}
