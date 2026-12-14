package com.deseneplay.ui.debug

import android.util.Log
import com.deseneplay.BuildConfig

/**
 * Debug-only recomposition counter. Call it at the top of a composable body:
 * because it is an inline non-composable function, the `Log.d` line runs every
 * time that body executes, and nothing runs when Compose skips the body.
 *
 * A nested `@Composable` would not work: the compiler marks it skippable, so it
 * vanishes exactly when the count is interesting. `BuildConfig.DEBUG` is a
 * constant, so release builds drop the whole call.
 *
 * `adb logcat -s Recomp`, then count lines per tag.
 */
@Suppress("NOTHING_TO_INLINE")
inline fun recomp(tag: String) {
    if (BuildConfig.DEBUG) Log.d("Recomp", tag)
}
