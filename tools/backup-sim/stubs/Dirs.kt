package com.swordfish.lemuroid.lib.storage
import java.io.File
class DirectoriesManager(val c: android.content.Context) { private fun d(n: String) = File(c.root, "Lemuroid/$n").apply { mkdirs() }; fun getSavesDirectory() = d("saves"); fun getStatesDirectory() = d("states"); fun getStatesPreviewDirectory() = d("state-previews")
    companion object { fun hasPublicStorageAccess(c: android.content.Context) = false; fun getPublicRootDirectory() = File("/nowhere") } }
