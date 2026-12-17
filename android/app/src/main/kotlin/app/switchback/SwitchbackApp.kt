package app.switchback

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.switchback.core.data.DataContainer
import app.switchback.feature.discover.DiscoverRoute
import app.switchback.feature.map.MapRoute
import app.switchback.feature.onboarding.OnboardingRoute
import app.switchback.feature.record.HikeSummaryRoute
import app.switchback.feature.record.RecordRoute
import app.switchback.feature.saved.SavedRoute
import app.switchback.feature.settings.SettingsRoute
import app.switchback.feature.trail.TrailDetailRoute
import kotlinx.serialization.Serializable

@Serializable object OnboardingDest
@Serializable object DiscoverDest
@Serializable object MapDest
@Serializable data class RecordDest(val trailId: String? = null)
@Serializable object SavedDest
@Serializable data class TrailDest(val trailId: String)
@Serializable data class HikeDest(val hikeId: String)
@Serializable object SettingsDest

private enum class Tab(val label: String, val icon: ImageVector, val route: Any) {
    Explore("Explore", Icons.Filled.Explore, DiscoverDest),
    Map("Map", Icons.Filled.Map, MapDest),
    Record("Record", Icons.Filled.FiberManualRecord, RecordDest()),
    Saved("Saved", Icons.Filled.Bookmarks, SavedDest),
}

/** The app's navigation graph. Every screen comes from a feature module. */
@Composable
fun SwitchbackApp(data: DataContainer, showOnboarding: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val currentTab = Tab.entries.firstOrNull { tab -> destination?.hasRoute(tab.route::class) == true }

    Scaffold(
        bottomBar = {
            if (currentTab != null) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == currentTab,
                            onClick = { nav.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (showOnboarding) OnboardingDest else DiscoverDest,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            // Tabs cross-fade; pushed screens (trail, hike, settings) slide in from the side.
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
        ) {
            composable<OnboardingDest> {
                OnboardingRoute(data.preferences, onFinished = {
                    nav.navigate(DiscoverDest) { popUpTo<OnboardingDest> { inclusive = true } }
                })
            }
            composable<DiscoverDest> {
                DiscoverRoute(
                    data.trails, data.saved, data.preferences,
                    onTrailClick = { nav.navigate(TrailDest(it)) },
                    onOpenSettings = { nav.navigate(SettingsDest) },
                )
            }
            composable<MapDest> {
                MapRoute(data.trails, data.preferences, onTrailClick = { nav.navigate(TrailDest(it)) })
            }
            composable<RecordDest> { backStack ->
                RecordRoute(
                    trailId = backStack.toRoute<RecordDest>().trailId,
                    trails = data.trails, hikes = data.hikes, preferences = data.preferences,
                    onHikeSaved = { nav.navigate(HikeDest(it)) },
                )
            }
            composable<SavedDest> {
                SavedRoute(
                    data.trails, data.saved, data.hikes, data.preferences,
                    onTrailClick = { nav.navigate(TrailDest(it)) },
                    onHikeClick = { nav.navigate(HikeDest(it)) },
                    onExploreClick = { nav.navigateToTab(DiscoverDest) },
                    onRecordClick = { nav.navigateToTab(RecordDest()) },
                )
            }
            composable<TrailDest>(
                enterTransition = { slideIntoContainer(SlideDirection.Start, tween(300)) + fadeIn(tween(300)) },
                popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(250)) + fadeOut(tween(250)) },
            ) { backStack ->
                TrailDetailRoute(
                    trailId = backStack.toRoute<TrailDest>().trailId,
                    trails = data.trails, saved = data.saved, preferences = data.preferences,
                    onBack = { nav.popBackStack() },
                    onStartHike = { id ->
                        nav.navigate(RecordDest(id)) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<HikeDest>(
                enterTransition = { slideIntoContainer(SlideDirection.Start, tween(300)) + fadeIn(tween(300)) },
                popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(250)) + fadeOut(tween(250)) },
            ) { backStack ->
                HikeSummaryRoute(
                    hikeId = backStack.toRoute<HikeDest>().hikeId,
                    hikes = data.hikes, trails = data.trails, preferences = data.preferences,
                    onBack = { nav.popBackStack() },
                )
            }
            composable<SettingsDest>(
                enterTransition = { slideIntoContainer(SlideDirection.Start, tween(300)) + fadeIn(tween(300)) },
                popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(250)) + fadeOut(tween(250)) },
            ) {
                SettingsRoute(data.preferences, data.trails, onBack = { nav.popBackStack() })
            }
        }
    }
}

/** Switches to a bottom-bar tab, keeping each tab's own back stack and scroll state. */
private fun NavHostController.navigateToTab(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
