package io.github.szymonkoko.spanishplus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.ui.home.HomeScreen
import io.github.szymonkoko.spanishplus.ui.learn.LearnRoute
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import io.github.szymonkoko.spanishplus.ui.placement.PlacementRoute
import io.github.szymonkoko.spanishplus.ui.progress.ProgressRoute
import io.github.szymonkoko.spanishplus.ui.review.ReviewScreen
import io.github.szymonkoko.spanishplus.ui.settings.SettingsRoute

/** Repeats the placement test from the learning path. The first run is shown before the navigation shell. */
private const val PLACEMENT_ROUTE = "placement"

@Composable
fun SpanishPlusApp(
    userPreferencesRepository: UserPreferencesRepository,
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    navController: NavHostController = rememberNavController(),
) {
    // The first load can take about a second, so it starts before a screen needs the content.
    LaunchedEffect(contentRepository) { contentRepository.catalog() }

    val placement: PlacementState? by placementRepository.state.collectAsStateWithLifecycle(initialValue = null)
    // Nothing is shown until the state is read, so onboarding never flashes for a returning learner.
    val onboarded = placement?.let { it.startLessonId != null } ?: return
    if (!onboarded) {
        Scaffold { innerPadding ->
            Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                // Choosing a start changes the stored state, which opens the app itself.
                PlacementRoute(contentRepository, placementRepository, onFinished = {})
            }
        }
        return
    }
    Scaffold(bottomBar = { SpanishPlusNavigationBar(navController) }) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.START.route,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) { HomeScreen() }
            composable(TopLevelDestination.LEARN.route) {
                LearnRoute(
                    contentRepository = contentRepository,
                    placementRepository = placementRepository,
                    onTakeTest = { navController.navigate(PLACEMENT_ROUTE) { launchSingleTop = true } },
                )
            }
            composable(TopLevelDestination.REVIEW.route) { ReviewScreen() }
            composable(TopLevelDestination.PROGRESS.route) {
                ProgressRoute(contentRepository, placementRepository)
            }
            composable(TopLevelDestination.SETTINGS.route) { SettingsRoute(userPreferencesRepository) }
            composable(PLACEMENT_ROUTE) {
                val close: () -> Unit = { navController.popBackStack(PLACEMENT_ROUTE, inclusive = true) }
                PlacementRoute(contentRepository, placementRepository, onFinished = close, onCancel = close)
            }
        }
    }
}

@Composable
private fun SpanishPlusNavigationBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // The test is a separate task; leaving it halfway through a tab would be confusing.
    if (currentDestination?.route == PLACEMENT_ROUTE) return

    NavigationBar {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true,
                onClick = { navController.navigateToTopLevel(destination) },
                // The visible label already names the item for screen readers.
                icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                label = {
                    Text(stringResource(destination.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
            )
        }
    }
}

/** Keeps one copy of each tab, so Back always leads to the start destination and then out. */
private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
