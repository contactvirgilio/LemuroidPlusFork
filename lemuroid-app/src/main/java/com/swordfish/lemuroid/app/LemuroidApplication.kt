package com.swordfish.lemuroid.app

import android.annotation.SuppressLint
import android.content.Context
import androidx.startup.AppInitializer
import androidx.work.ListenableWorker
import com.google.android.material.color.DynamicColors
import com.swordfish.lemuroid.app.shared.startup.GameProcessInitializer
import com.swordfish.lemuroid.app.shared.startup.MainProcessInitializer
import com.swordfish.lemuroid.app.utils.android.isMainProcess
import com.swordfish.lemuroid.ext.feature.context.ContextHandler
import com.swordfish.lemuroid.lib.injection.HasWorkerInjector
import dagger.android.AndroidInjector
import dagger.android.DispatchingAndroidInjector
import dagger.android.support.DaggerApplication
import javax.inject.Inject

class LemuroidApplication : DaggerApplication(), HasWorkerInjector {
    @Inject
    lateinit var workerInjector: DispatchingAndroidInjector<ListenableWorker>

    @SuppressLint("CheckResult")
    override fun onCreate() {
        super.onCreate()
        // Lemuroid Plus: write a crash log file if anything crashes (costs nothing otherwise).
        com.swordfish.lemuroid.app.shared.CrashLog.install(this)
        com.swordfish.lemuroid.app.mobile.shared.compose.ui.SelectionStyle.load(this)

        val initializeComponent =
            if (isMainProcess()) {
                MainProcessInitializer::class.java
            } else {
                GameProcessInitializer::class.java
            }

        AppInitializer.getInstance(this).initializeComponent(initializeComponent)

        // The cartridge labels test was scrapped (2026-11-20): remove what it downloaded.
        if (isMainProcess()) Thread { java.io.File(filesDir, "labels").deleteRecursively() }.start()
        // Lemuroid Plus: crashes inside an emulator core (native) can't be caught as they happen; Android
        // remembers them, so they are written to the crash log the next time the app opens (2026-12-09).
        if (isMainProcess()) com.swordfish.lemuroid.app.shared.CrashLog.recordPreviousExits(this)

        DynamicColors.applyToActivitiesIfAvailable(this)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        ContextHandler.attachBaseContext(base)
    }

    override fun applicationInjector(): AndroidInjector<out DaggerApplication> {
        return DaggerLemuroidApplicationComponent.builder().create(this)
    }

    override fun workerInjector(): AndroidInjector<ListenableWorker> = workerInjector
}
