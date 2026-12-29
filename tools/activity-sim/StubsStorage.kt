package com.swordfish.lemuroid.lib.storage
object DirectoriesManager { fun hasPublicStorageAccess(c: android.content.Context) = false
    fun getPublicRootDirectory() = java.io.File("/nowhere") }
