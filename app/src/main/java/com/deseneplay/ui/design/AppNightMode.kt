package com.deseneplay.ui.design

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

/**
 * The app's night mode, declared to the platform.
 *
 * The UI is dark by design, but a dark Compose tree is not the same thing as a
 * dark *app*: until the app reports night mode, the system draws the light
 * keyboard, the light splash and light system-bar chrome into a near-black
 * screen. This object is the one place the app tells Android which side it is
 * on.
 *
 * Two mechanisms, because the API arrived in two steps:
 *
 * - Android 12 (API 31) and up: [UiModeManager.setApplicationNightMode], which
 *   persists for the package and lets the system match the theme before any of
 *   this app's code runs.
 * - Below that: no per-app API exists, so [wrapContext] applies the `night`
 *   qualifier to the activity's own configuration in `attachBaseContext`.
 *
 * Neither mechanism forces an input method to be dark: the IME is a separate
 * app and its appearance is ultimately its own decision. Declaring night mode
 * is what a well-behaved dark app can do, and every keyboard that follows the
 * host app's configuration takes it from here.
 */
object AppNightMode {

    /** Tell the system this app is dark (or light). A no-op below API 31. */
    fun apply(context: Context, dark: Boolean = true) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val manager = context.getSystemService(UiModeManager::class.java) ?: return
        manager.setApplicationNightMode(
            if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO,
        )
    }

    /**
     * The base context an activity should attach with, so the `night` qualifier
     * holds below API 31. On API 31+ the platform call above already covers it
     * and this returns [base] untouched.
     */
    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return base
        val configuration = Configuration(base.resources.configuration)
        configuration.uiMode =
            (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                Configuration.UI_MODE_NIGHT_YES
        return base.createConfigurationContext(configuration)
    }
}

/**
 * Opt a subtree into a light surface.
 *
 * A screen that is deliberately light hands its viewer a light keyboard and
 * light bars, which is what they expect while that screen is on. Leaving the
 * subtree restores the app's dark declaration, so the opt-in cannot leak into
 * the next screen.
 *
 * No screen uses this today; it exists so the light-mode escape hatch is a
 * supported one rather than a second night-mode decision per screen.
 */
@Composable
fun LightSurface(enabled: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        AppNightMode.apply(context, dark = !enabled)
        onDispose { AppNightMode.apply(context, dark = true) }
    }
    content()
}
