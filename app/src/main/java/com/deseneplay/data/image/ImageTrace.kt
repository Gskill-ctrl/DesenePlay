package com.deseneplay.data.image

import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.util.Log
import coil.EventListener
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size

/**
 * Debug-only image trace: one line per finished image with the resolved target
 * size, where the bytes came from, the fetch and decode time, and the size of
 * the bitmap that was produced.
 *
 * `adb logcat -s ImageTrace`. It measures only; it never changes a request.
 */
class ImageTrace : EventListener {

    private val startAt = HashMap<ImageRequest, Long>()
    private val target = HashMap<ImageRequest, String>()

    override fun onStart(request: ImageRequest) {
        startAt[request] = SystemClock.elapsedRealtime()
    }

    override fun resolveSizeEnd(request: ImageRequest, size: Size) {
        target[request] = if (size == Size.ORIGINAL) "ORIGINAL" else "${size.width}x${size.height}"
    }

    override fun onSuccess(request: ImageRequest, result: SuccessResult) {
        val total = SystemClock.elapsedRealtime() - (startAt.remove(request) ?: return)
        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
        Log.d(
            TAG,
            // Long enough for a whole catalog asset name: `catalog-<24 hex>-<12 hex>.webp`
            // is 48 characters, and two different posters share their first 26 — a
            // shorter prefix makes one file look like a duplicate of another.
            "IMAGE ${request.data.toString().substringAfterLast('/').take(64)}" +
                " target=${target.remove(request)}" +
                " src=${result.dataSource.name}" +
                " bmp=${bitmap?.width}x${bitmap?.height}" +
                " total=${total}ms",
        )
    }

    override fun onError(request: ImageRequest, result: ErrorResult) {
        startAt.remove(request)
        target.remove(request)
        Log.d(TAG, "IMAGE ${request.data.toString().substringAfterLast('/').take(64)} FAILED ${result.throwable.javaClass.simpleName}")
    }

    private companion object {
        const val TAG = "ImageTrace"
    }
}
