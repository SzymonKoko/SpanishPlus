package io.github.szymonkoko.spanishplus.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.ui.home.HomeScreen
import io.github.szymonkoko.spanishplus.ui.learn.LearnScreen
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import io.github.szymonkoko.spanishplus.ui.progress.ProgressScreen
import io.github.szymonkoko.spanishplus.ui.review.ReviewScreen
import io.github.szymonkoko.spanishplus.ui.settings.SettingsRoute

@Composable
fun SpanishPlusApp(
    userPreferencesRepository: UserPreferencesRepository,
    navController: NavHostController = rememberNavController(),
) {
    Scaffold(bottomBar = { SpanishPlusNavigationBar(navController) }) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.START.route,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) { HomeScreen() }
            composable(TopLevelDestination.LEARN.route) { LearnScreen() }
            composable(TopLevelDestination.REVIEW.route) { ReviewScreen() }
            composable(TopLevelDestination.PROGRESS.route) { ProgressScreen() }
            composable(TopLevelDestination.SETTINGS.route) { SettingsRoute(userPreferencesRepository) }
        }
    }
}

@Composable
private fun SpanishPlusNavigationBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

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
