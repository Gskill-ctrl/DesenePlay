package com.deseneplay.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.deseneplay.ui.splash.SplashHelper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.tooling.preview.Preview
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.ui.design.AppNightMode
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.navigation.DesenePlayShell
import com.deseneplay.ui.navigation.Screen
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.components.SingletonComponent

/**
 * Phone launcher: App-Links entry point for `deseneplay.com` and the host of
 * the shared [DesenePlayShell].
 *
 * The shell owns the seasonal theme, the nav controller and deep-link dispatch;
 * this activity owns what is genuinely activity-scoped — the incoming intent.
 *
 * Android 12+ SplashScreen is installed here so the brand icon and background
 * appear on cold start before the Compose UI mounts.  After the splash the
 * regular `Theme.DesenePlay` takes over.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Updated by onNewIntent so deep links work while the app is already open. */
    private val pendingDeepLink = mutableStateOf<Uri?>(null)

    /**
     * The `night` qualifier, so the system keyboard and bars match the black UI.
     * On API 31+ [AppNightMode.apply] does it through the platform instead.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppNightMode.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Declare night mode before the first frame, so the system draws dark
        // chrome and a dark keyboard from the start.
        AppNightMode.apply(this)

        // Install the Android 12+ SplashScreen before setContent.
        SplashHelper.install(this)

        // Dark bars with light icons, matching the site's near-black chrome.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        pendingDeepLink.value = intent?.data
        setContent {
            val entryPoint = EntryPoints.get(applicationContext, AppEntryPoint::class.java)
            DesenePlayShell(
                catalogRepository = entryPoint.catalogRepository(),
                pendingDeepLink = pendingDeepLink.value,
                onDeepLinkHandled = { pendingDeepLink.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink.value = intent.data
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface AppEntryPoint {
        fun catalogRepository(): CatalogRepository
    }

    @Preview(showSystemUi = true)
    @Composable
    fun MainActivityPreview() {
        DesenePlayTheme {
            androidx.compose.material3.Text("DesenePlay Preview")
        }
    }
}