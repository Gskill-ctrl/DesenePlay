package com.deseneplay.ui.tvx

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.deseneplay.ui.splash.SplashHelper
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.ui.design.AppNightMode
import com.deseneplay.ui.navigation.DesenePlayShell
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.components.SingletonComponent

/**
 * Android TV launcher.
 *
 * Hosts the same [DesenePlayShell] as the phone launcher; the shell switches to
 * the 10-foot route table and theme when the device reports
 * `UI_MODE_TYPE_TELEVISION`. Compose only — the Leanback browse fragment and
 * its XML host layout are gone.
 *
 * Android 12+ SplashScreen is installed here so the TV launcher shows the brand
 * icon and background on cold start before the Compose UI mounts.  After the
 * splash the regular `Theme.DesenePlay.TV` takes over.
 */
@AndroidEntryPoint
class TvMainActivity : ComponentActivity() {

    /** The `night` qualifier below API 31 (see [AppNightMode]). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppNightMode.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The TV shell is the same black UI, so it declares the same night mode.
        AppNightMode.apply(this)

        // Install the Android 12+ SplashScreen before setContent.
        SplashHelper.install(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            val entryPoint = EntryPoints.get(
                applicationContext,
                TvMainActivityEntryPoint::class.java,
            )
            DesenePlayShell(catalogRepository = entryPoint.catalogRepository())
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TvMainActivityEntryPoint {
    fun catalogRepository(): CatalogRepository
}
