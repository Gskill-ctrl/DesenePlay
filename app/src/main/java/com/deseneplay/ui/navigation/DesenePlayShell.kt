package com.deseneplay.ui.navigation

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.ui.components.DesenePlayTopBar
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsSeason
import com.deseneplay.ui.design.LightweightGraphicsProvider
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.design.ReducedMotionProvider
import com.deseneplay.ui.screens.CreateProfileScreen
import com.deseneplay.ui.screens.ProfilePickerScreen
import com.deseneplay.ui.viewmodel.ProfileViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Root composition of the app, shared by both launchers.
 *
 * Owns the three things that are identical on phone and TV — the seasonal
 * theme from settings, the nav controller, and deep-link dispatch — so
 * `MainActivity` and the TV launcher are thin: an intent filter, edge-to-edge
 * configuration and this call.
 *
 * On a phone the session gates the app: no profile shows the creation page, no
 * open profile shows the picker, and only then does the nav host mount. TV
 * gates the same way inside [com.deseneplay.ui.tvx.TvxApp].
 *
 * The form factor itself is decided inside [AppNavHost], which mounts the
 * 10-foot shell ([com.deseneplay.ui.tvx.TvxApp]) when the device reports a
 * television UI mode.
 *
 * @param catalogRepository injected by the hosting activity (it is needed
 *   before the nav graph exists, for the channel route).
 * @param pendingDeepLink a link to dispatch now, or null.
 * @param onDeepLinkHandled called once [pendingDeepLink] has been dispatched.
 */
@Composable
fun DesenePlayShell(
    catalogRepository: CatalogRepository,
    pendingDeepLink: Uri? = null,
    onDeepLinkHandled: () -> Unit = {},
) {
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val profileViewModel: ProfileViewModel = hiltViewModel()
    val season by settingsViewModel.seasonalTheme.collectAsStateWithLifecycle()
    val reducedMotion by settingsViewModel.reducedMotion.collectAsStateWithLifecycle()
    // Provided here, not per screen: every poster card reads it from the
    // composition instead of five call sites threading a parameter.
    val lightweightGraphics by settingsViewModel.lightweightGraphics.collectAsStateWithLifecycle()
    val theme = DsSeason.entries.firstOrNull { it.name == season } ?: DsSeason.Default

    LightweightGraphicsProvider(lightweightGraphics) {
    ReducedMotionProvider(reducedMotion = reducedMotion) {
        DesenePlayTheme(seasonalTheme = theme) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Ds.colors.background,
            ) {
                val navController = rememberNavController()
                val isTv = LocalContext.current.resources.configuration.uiMode and
                    Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
                val session by profileViewModel.session.collectAsStateWithLifecycle()

                if (isTv) {
                    AppNavHost(
                        navController = navController,
                        catalogRepository = catalogRepository,
                    )
                    // The TV gate mounts the creation/picker screen before the
                    // nav host, so the graph does not exist yet. Wait for an
                    // open profile before dispatching a link into it.
                    TvDeepLinkGate(session = session) {
                        DeepLinkHandler(
                            pendingDeepLink = pendingDeepLink,
                            navController = navController,
                            catalogRepository = catalogRepository,
                            onHandled = onDeepLinkHandled,
                        )
                    }
                } else {
                    PhoneProfileGate(
                        session = session,
                        topBar = { DesenePlayTopBar() },
                        createProfile = { CreateProfileScreen(viewModel = profileViewModel) },
                        chooseProfile = { ProfilePickerScreen(viewModel = profileViewModel) },
                        content = {
                            AppNavHost(
                                navController = navController,
                                catalogRepository = catalogRepository,
                            )
                            // Handle the deep link after NavHost so its graph and
                            // initial entry exist; navigating before that
                            // silently lands on Home.
                            DeepLinkHandler(
                                pendingDeepLink = pendingDeepLink,
                                navController = navController,
                                catalogRepository = catalogRepository,
                                onHandled = onDeepLinkHandled,
                            )
                        },
                    )
                }
            }
        }
    }
    }
}

/** Dispatches a pending link once the nav graph is mounted. */
@Composable
private fun DeepLinkHandler(
    pendingDeepLink: Uri?,
    navController: NavHostController,
    catalogRepository: CatalogRepository,
    onHandled: () -> Unit,
) {
    LaunchedEffect(pendingDeepLink) {
        val uri = pendingDeepLink ?: return@LaunchedEffect
        navController.navigateDeepLink(
            uri = uri,
            catalogRepository = catalogRepository,
        )
        onHandled()
    }
}

/**
 * Resolves a `/desene/…` link to a route and navigates to it.
 *
 * Watch routes carry a show slug; the catalog resolves it to the id the episode
 * table is keyed by.
 */
private suspend fun NavHostController.navigateDeepLink(
    uri: Uri,
    catalogRepository: CatalogRepository,
) {
    val target = Screen.deepLink(uri.path ?: "/")
    val route = if (target is Screen.Watch) {
        var id = catalogRepository.resolveShowId(target.showId)
        if (id == null) {
            // First launch: the link arrives before Home has loaded the catalog,
            // so the show (and its episodes) is not in Room yet. Without this the
            // link dead-ends on a show page that claims there are no episodes.
            withTimeoutOrNull(10_000) { catalogRepository.refreshCatalog() }
            id = catalogRepository.resolveShowId(target.showId)
        }
        if (id != null) {
            Screen.Watch(
                showId = id,
                season = target.season,
                episode = target.episode,
                seekPosMs = target.seekPosMs,
                channelContext = target.channelContext,
            ).route
        } else {
            Screen.ShowDetail(target.showId).route
        }
    } else {
        target.route
    }

    // Let NavHost commit its first frame; navigating during the very first
    // composition gets reset to Home.
    withFrameNanos { }
    navigate(route) {
        popUpTo(Screen.Home.route) { inclusive = false }
        launchSingleTop = true
    }
}

/** The stored show id for a slug (or id), or null until the catalog has it. */
private suspend fun CatalogRepository.resolveShowId(key: String): String? =
    withTimeoutOrNull(5_000) {
        getShow(key).filterNotNull().first().id
    }
