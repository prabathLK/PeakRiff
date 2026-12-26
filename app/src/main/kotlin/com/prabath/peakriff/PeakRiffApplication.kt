package com.prabath.peakriff

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import com.prabath.peakriff.core.designsystem.theme.DevicePerformanceClass
import com.prabath.peakriff.core.designsystem.theme.detectPerformanceClass
import com.prabath.peakriff.media.LocalAudioArtFetcher
import com.prabath.peakriff.media.LocalAudioArtKeyer
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class PeakRiffApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val perfClass = detectPerformanceClass(this)
        val memPercent = when (perfClass) {
            DevicePerformanceClass.LOW -> 0.08
            DevicePerformanceClass.STANDARD -> 0.10
            DevicePerformanceClass.HIGH -> 0.12
        }
        val diskBytes = if (perfClass == DevicePerformanceClass.LOW) {
            LOW_RAM_IMAGE_CACHE_BYTES
        } else {
            DEFAULT_IMAGE_CACHE_BYTES
        }
        return ImageLoader.Builder(context)
            .allowRgb565(true)
            .allowHardware(true)
            .crossfade(if (perfClass == DevicePerformanceClass.LOW) 0 else 140)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = memPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(IMAGE_CACHE_DIR))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .components {
                add(LocalAudioArtKeyer())
                add(LocalAudioArtFetcher.Factory(this@PeakRiffApplication))
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .build()
    }

    private companion object {
        const val IMAGE_CACHE_DIR = "peakriff_image_cache"
        const val DEFAULT_IMAGE_CACHE_BYTES = 16L * 1024L * 1024L
        const val LOW_RAM_IMAGE_CACHE_BYTES = 12L * 1024L * 1024L
    }
}
