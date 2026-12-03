package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClipVaultApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appBackgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        // Reconcile dynamic launcher icon aliases strictly off the main thread so cold startup
        // never blocks on PackageManager Binder IPC while recovering from partial OS alias states.
        appBackgroundScope.launch {
            runCatching {
                val initialPrefs = container.preferencesRepository.readInitialPreferences()
                container.launcherIconController.reconcileLauncherAliases(
                    preferredVariantKey = initialPrefs.lastSyncedIconVariantKey,
                )
            }
        }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(32L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(160)
            .respectCacheHeaders(false)
            .build()
}
