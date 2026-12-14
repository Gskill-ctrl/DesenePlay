package com.deseneplay

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.util.DebugLogger
import com.deseneplay.data.image.ImageTrace
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import okhttp3.OkHttpClient

/**
 * DesenePlay application entry point.
 *
 * Hilt generates the `Hilt_DesenePlayApp` dependency graph at build time; this
 * class is the application's seed class and the graph's entry point.
 *
 * It also owns the one Coil [ImageLoader]. Without it Coil builds its own
 * `OkHttpClient`, so every poster opened a second connection pool next to the
 * page fetches. Handing Coil the app's client gives both one pool and one
 * cookie jar; the crossfade keeps a poster from popping in over an empty card.
 *
 * Both caches are set here on purpose instead of left to Coil's defaults: the
 * disk cache is what keeps a repeat cold start from downloading the same
 * posters again, so its size and location are part of the app's contract.
 */
@HiltAndroidApp
class DesenePlayApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(okHttpClient)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(MEMORY_CACHE_PERCENT)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve(DISK_CACHE_DIR))
                .maxSizeBytes(DISK_CACHE_BYTES)
                .build()
        }
        // Every image URL carries a content hash, so a stored copy can never go
        // stale. The origin sends `max-age=86400, must-revalidate`, which made
        // Coil re-download all posters on every cold start; ignoring the header
        // lets the disk cache do its job. Bytes are still bounded by the cache
        // size and by Coil evicting the least recently used entry.
        .respectCacheHeaders(false)
        .crossfade(CROSSFADE_MS)
        .apply {
            // `adb logcat -s RealImageLoader` shows where each image came from;
            // `adb logcat -s ImageTrace` adds target size, fetch and decode time.
            // Debug builds only.
            if (BuildConfig.DEBUG) {
                logger(DebugLogger())
                eventListener(ImageTrace())
            }
        }
        .build()

    private companion object {
        /** `DsMotion.QuickMs`, and short enough not to delay a poster read. */
        const val CROSSFADE_MS = 200

        /** A quarter of the app's heap, Coil's own default, stated once. */
        const val MEMORY_CACHE_PERCENT = 0.25

        const val DISK_CACHE_DIR = "image_cache"

        /** ~250 posters at the origin's ~130 KB average. */
        const val DISK_CACHE_BYTES = 64L * 1024 * 1024
    }
}
