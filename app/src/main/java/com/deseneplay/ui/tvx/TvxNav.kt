package com.deseneplay.ui.tvx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.deseneplay.ui.design.DesenePlayTvBroadcastTheme
import com.deseneplay.ui.design.LightweightGraphicsProvider
import com.deseneplay.ui.design.ReducedMotionProvider
import com.deseneplay.ui.navigation.ProfileGateState
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.navigation.profileGateState
import com.deseneplay.ui.tvx.screens.TvxPlayerScreen
import com.deseneplay.ui.tvx.site.SiteCatalogScreen
import com.deseneplay.ui.tvx.site.SiteChannelScreen
import com.deseneplay.ui.tvx.site.SiteChannelsScreen
import com.deseneplay.ui.tvx.site.SiteCollectionsScreen
import com.deseneplay.ui.tvx.site.SiteDetailScreen
import com.deseneplay.ui.tvx.site.SiteHomeScreen
import com.deseneplay.ui.tvx.site.SiteLibraryScreen
import com.deseneplay.ui.tvx.site.SiteProfileScreen
import com.deseneplay.ui.tvx.site.SiteProgramScreen
import com.deseneplay.ui.tvx.site.SiteSearchScreen
import com.deseneplay.ui.viewmodel.ProfileViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel

/**
 * Root of the 10-foot experience.
 *
 * The profile gate runs first, in the broadcast theme, so no route mounts
 * before a profile is open. Past the gate the one TV shell ([TvxShell]) mounts
 * the site composition.
 */
@Composable
fun TvxApp(
    navController: NavHostController,
    startDestination: String = Screen.Home.route,
) {
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val profileViewModel: ProfileViewModel = hiltViewModel()
    val session by profileViewModel.session.collectAsStateWithLifecycle()
    val reducedMotion by settingsViewModel.reducedMotion.collectAsStateWithLifecycle()
    val lightweightGraphics by settingsViewModel.lightweightGraphics.collectAsStateWithLifecycle()

    LightweightGraphicsProvider(lightweightGraphics) {
        ReducedMotionProvider(reducedMotion = reducedMotion) {
            DesenePlayTvBroadcastTheme {
                TvxSoundProvider {
                    val gate = profileGateState(session)
                    if (gate != ProfileGateState.App) {
                        TvxProfileGate(gate, profileViewModel)
                    } else {
                        TvxShell(navController, startDestination)
                    }
                }
            }
        }
    }
}

/**
 * The TV route table.
 *
 * Every route mounts a live site screen at the authored 1920 x 1080 canvas;
 * [SiteStage] scales it to the window. The player is the one route that draws
 * at the window size instead, because it owns its own overlays.
 */
internal fun NavGraphBuilder.tvxRoutes(navController: NavHostController) {
    composable(Screen.Home.route) { SiteStage { SiteHomeScreen(navController) } }
    composable(Screen.Catalog.route) { SiteStage { SiteCatalogScreen(navController) } }
    composable(Screen.Program.route) { SiteStage { SiteProgramScreen(navController) } }
    composable(Screen.Search.route) { SiteStage { SiteSearchScreen(navController) } }
    composable(Screen.MyList.route) { SiteStage { SiteLibraryScreen(navController) } }
    composable(Screen.Collections.route) { SiteStage { SiteCollectionsScreen(navController) } }
    composable(Screen.Channels.route) { SiteStage { SiteChannelsScreen(navController) } }
    composable(Screen.Settings.route) { SiteStage { SiteProfileScreen(navController) } }

    composable(
        route = "show_detail/{slug}",
        arguments = listOf(navArgument("slug") { type = androidx.navigation.NavType.StringType }),
    ) { entry ->
        val slug = entry.arguments?.getString("slug").orEmpty()
        SiteStage { SiteDetailScreen(slug, navController) }
    }

    composable(
        route = "channel/{channel}",
        arguments = listOf(navArgument("channel") { type = androidx.navigation.NavType.StringType }),
    ) { entry ->
        val channel = entry.arguments?.getString("channel").orEmpty()
        SiteStage { SiteChannelScreen(channel, navController) }
    }

    composable(
        route = "watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}",
        arguments = listOf(
            navArgument("showId") { type = androidx.navigation.NavType.StringType },
            navArgument("season") { type = androidx.navigation.NavType.IntType; defaultValue = 1 },
            navArgument("episode") { type = androidx.navigation.NavType.IntType; defaultValue = 1 },
            navArgument("seek") { type = androidx.navigation.NavType.LongType; defaultValue = 0L },
            navArgument("canal") { type = androidx.navigation.NavType.StringType; nullable = true },
        ),
    ) { entry ->
        TvxPlayerScreen(
            showId = entry.arguments?.getString("showId").orEmpty(),
            season = entry.arguments?.getInt("season") ?: 1,
            episode = entry.arguments?.getInt("episode") ?: 1,
            seekPosMs = entry.arguments?.getLong("seek") ?: 0L,
            navController = navController,
        )
    }
}
