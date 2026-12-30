package com.swordfish.lemuroid.app.shared.screenshots
object ScreenshotManager { fun getScreenshotsFolder(c: android.content.Context): java.io.File? = java.io.File(c.root, "Lemuroid/Screenshots").apply { mkdirs() }; fun refresh() {} }
