package com.deseneplay.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.ui.components.DesenePlayTopBar
import com.deseneplay.ui.components.PhoneHairline
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.icons.NavIcons
import com.deseneplay.ui.screens.CatalogScreen
import com.deseneplay.ui.screens.ChannelScreen
import com.deseneplay.ui.screens.ChannelsScreen
import com.deseneplay.ui.screens.CinemaScreen
import com.deseneplay.ui.screens.CollectionsScreen
import com.deseneplay.ui.screens.HomeScreen
import com.deseneplay.ui.screens.LobbyScreen
import com.deseneplay.ui.screens.MyListScreen
import com.deseneplay.ui.screens.ProgramScreen
import com.deseneplay.ui.screens.SettingsScreen
import com.deseneplay.ui.screens.ShowDetailScreen
import com.deseneplay.ui.screens.WatchScreen
import com.deseneplay.ui.tvx.TvxApp

/**
 * Main navigation host for the DesenePlay app.
 *
 * Renders a [Scaffold] whose chrome is hidden when the user is on a secondary
 * (full-screen) route such as ShowDetail, Watch, or Channel.
 *
 * Deep links from the launcher intent are handled by the caller (see
 * [com.deseneplay.ui.MainActivity]).
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Home.route,
    navController: NavHostController = rememberNavController(),
    catalogRepository: CatalogRepository,
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // TV gets the 10-foot experience (see ui/tvx): its own theme, rail and
    // route table. Phones/tablets keep the touch scaffold.
    val uiModeType = LocalContext.current.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    val isTv = uiModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val chromeVisible = !Screen.isSecondary(currentRoute)

    if (isTv) {
        TvxApp(navController = navController, startDestination = startDestination)
        return
    }

    Scaffold(
        modifier = modifier,
        containerColor = Ds.colors.background,
        topBar = {
            if (!isTv && chromeVisible) {
                DesenePlayTopBar()
            }
        },
        bottomBar = {
            if (!isTv && chromeVisible) {
                BottomNavBar(navController)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
        ) {
            Routes(navController, catalogRepository)
        }
    }
}

/**
 * The single route table, shared by the mobile and the TV [NavHost] instances.
 *
 * Extracted verbatim from the original inline block so both shells resolve
 * identical destinations and arguments; the navigation behavior is unchanged.
 */
private fun NavGraphBuilder.Routes(
    navController: NavHostController,
    catalogRepository: CatalogRepository,
) {
    composable(Screen.Home.route) { HomeScreen(navController) }
    composable(Screen.Catalog.route) { CatalogScreen(navController) }
    // The four channel worlds, browsable from inside the app on a phone as
    // well as from the TV shell, which already had this destination.
    composable(Screen.Channels.route) { ChannelsScreen(navController) }
    composable(Screen.Collections.route) { CollectionsScreen(navController) }
    composable(Screen.MyList.route) { MyListScreen(navController) }
    composable(Screen.Program.route) { ProgramScreen(navController) }
    composable(Screen.Lobby.route) { LobbyScreen() }
    composable(Screen.Cinema.route) { CinemaScreen() }
    composable(Screen.Settings.route) { SettingsScreen(navController) }

    composable(
        route = "show_detail/{slug}",
        arguments = listOf(navArgument("slug") { defaultValue = "" }),
    ) { backStackEntry ->
        val slug = backStackEntry.arguments?.getString("slug") ?: ""
        // Remembered, so the three callbacks keep one identity: the screen then
        // has only stable parameters and Compose can skip it when the host
        // recomposes, instead of re-entering it on every lifecycle change.
        val onBack: () -> Unit = remember(navController) { { navController.popBackStack() } }
        val onPlay: (String, Int, Int) -> Unit = remember(navController) {
            { showId, season, episode ->
                navController.navigate(Screen.Watch(showId, season, episode).route)
            }
        }
        val onOpenShow: (String) -> Unit = remember(navController) {
            { showSlug -> navController.navigate(Screen.ShowDetail(showSlug).route) }
        }
        ShowDetailScreen(
            slug = slug,
            onBack = onBack,
            onPlay = onPlay,
            onOpenShow = onOpenShow,
        )
    }

    composable(
        route = "watch/{showId}/{season}/{episode}?seek={seek}&canal={canal}",
        arguments = listOf(
            navArgument("showId") { defaultValue = "" },
            navArgument("season") { defaultValue = "1" },
            navArgument("episode") { defaultValue = "1" },
            navArgument("seek") { defaultValue = "0" },
            navArgument("canal") { defaultValue = null; nullable = true },
        ),
    ) { backStackEntry ->
        val showId = backStackEntry.arguments?.getString("showId") ?: ""
        // The route declares string defaults, so read strings and convert;
        // getInt() on a StringNavType argument silently returns 0.
        val season = backStackEntry.arguments?.getString("season")?.toIntOrNull() ?: 1
        val episode = backStackEntry.arguments?.getString("episode")?.toIntOrNull() ?: 1
        val seek = backStackEntry.arguments?.getString("seek")?.toLongOrNull() ?: 0L
        val canal = backStackEntry.arguments?.getString("canal")
        WatchScreen(showId, season, episode, seek, canal, navController)
    }

    composable(
        route = "channel/{channel}",
        arguments = listOf(navArgument("channel") { defaultValue = "" }),
    ) { backStackEntry ->
        val channel = backStackEntry.arguments?.getString("channel") ?: ""
        ChannelScreen(channel, navController, catalogRepository)
    }
}

/**
 * The phone bar: five slots, and every one of them can be named without tapping.
 *
 * Before this, eight icon-only destinations shared one row — "several
 * semantically overlapping" per the audit, with labels present in the semantics
 * tree but never drawn. Five slots is what a phone width can hold with a
 * visible label beside each glyph, so the four that earned a place keep it and
 * everything else moves one press away into the overflow sheet.
 *
 * The current destination is marked three ways: the pill, the accent tint and
 * the weight of the label, so the marker survives a low-contrast screenshot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomNavBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    var showOverflow by remember { mutableStateOf(false) }

    val items = listOf(
        BottomNavItem(Screen.Home, "Acasă", NavIcons.Home),
        BottomNavItem(Screen.Channels, "Canale", NavIcons.Channels),
        BottomNavItem(Screen.Collections, "Colecții", NavIcons.Collections),
        BottomNavItem(Screen.Program, "Grila", NavIcons.Grid),
    )
    // Everything the old bar tried to show at once. None of these routes is
    // orphaned: each is one press away, and each can be reached again.
    val overflowItems = listOf(
        // The full catalog lost its own slot in this redesign, so it moves here
        // rather than becoming a route with no bar entry.
        BottomNavItem(Screen.Catalog, "Desene", AppIcons.Film),
        BottomNavItem(Screen.MyList, "Lista mea", AppIcons.Heart),
        BottomNavItem(Screen.Cinema, "Cinema", AppIcons.Movie),
        BottomNavItem(Screen.Lobby, "Lobby", AppIcons.Chat),
        BottomNavItem(Screen.Settings, "Profil", AppIcons.Settings),
    )

    fun open(screen: Screen) {
        if (currentRoute == screen.route) {
            navController.popBackStack(screen.route, inclusive = false)
        } else {
            navController.navigate(screen.route) {
                popUpTo(navController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val overflowSelected = overflowItems.any { it.screen.route == currentRoute }

    Column(modifier = Modifier.fillMaxWidth().background(Ds.colors.background)) {
        PhoneHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                NavBarSlot(
                    label = item.label,
                    icon = item.icon,
                    selected = isNavSelected(currentRoute, item.screen),
                    onClick = { open(item.screen) },
                )
            }
            NavBarSlot(
                label = "Mai mult",
                icon = NavIcons.More,
                selected = overflowSelected,
                onClick = { showOverflow = true },
            )
        }
    }

    if (showOverflow) {
        ModalBottomSheet(
            onDismissRequest = { showOverflow = false },
            containerColor = Ds.colors.surface,
            contentColor = Ds.colors.text,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "MAI MULT",
                    style = Ds.type.eyebrow.copy(letterSpacing = 1.2.sp),
                    color = Ds.colors.muted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
                overflowItems.forEach { item ->
                    val selected = currentRoute == item.screen.route
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Ds.colors.glassStrong else Color.Transparent)
                            .clickable {
                                showOverflow = false
                                open(item.screen)
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (selected) Ds.colors.accent else Ds.colors.muted,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = item.label,
                            style = Ds.type.titleSm,
                            color = if (selected) Ds.colors.text else Ds.colors.muted,
                        )
                    }
                }
            }
        }
    }
}

/** One bar slot: glyph and label side by side, so the label is never a guess. */
@Composable
private fun RowScope.NavBarSlot(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) Ds.colors.accent else Ds.colors.muted
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(vertical = 8.dp, horizontal = 1.dp)
            .clip(shape)
            .background(if (selected) Ds.colors.glassStrong else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, Ds.colors.glassLine, shape) else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = Ds.type.meta.copy(fontSize = 11.sp, letterSpacing = 0.sp),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

/** A destination that a detail route belongs to keeps its slot lit. */
private fun isNavSelected(currentRoute: String?, screen: Screen): Boolean = when (screen) {
    Screen.Home -> Screen.isTabRoute(currentRoute, Screen.Home)
    Screen.Channels -> Screen.isTabRoute(currentRoute, Screen.Channels)
    else -> currentRoute == screen.route
}
