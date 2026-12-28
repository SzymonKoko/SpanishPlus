package io.github.szymonkoko.spanishplus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.home.HomeActions
import io.github.szymonkoko.spanishplus.ui.home.HomeRoute
import io.github.szymonkoko.spanishplus.ui.learn.LearnRoute
import io.github.szymonkoko.spanishplus.ui.lesson.LessonRoute
import io.github.szymonkoko.spanishplus.ui.lesson.ReviewSessionRoute
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import io.github.szymonkoko.spanishplus.ui.placement.PlacementRoute
import io.github.szymonkoko.spanishplus.ui.progress.ProgressRoute
import io.github.szymonkoko.spanishplus.ui.review.ReviewRoute
import io.github.szymonkoko.spanishplus.ui.settings.SettingsRoute
import io.github.szymonkoko.spanishplus.ui.speaking.SpeakingRoute
import io.github.szymonkoko.spanishplus.ui.theme.Spacing
import kotlinx.serialization.Serializable

/** Repeats the placement test from the learning path. The first run is shown before the navigation shell. */
private const val PLACEMENT_ROUTE = "placement"

@Serializable
private data class LessonDestination(val lessonId: String)

@Serializable
private data class SpeakingDestination(val lessonId: String)

@Serializable
private data class ReviewSessionDestination(
    /** The length, or [ALL_REVIEWS]. Routes cannot hold a nullable number. */
    val minutes: Int,
)

private const val ALL_REVIEWS = 0

@Composable
fun SpanishPlusApp(
    userPreferencesRepository: UserPreferencesRepository,
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
    reviewRepository: ReviewRepository,
    reviewSchedule: ReviewSchedule,
    learningLogRepository: LearningLogRepository,
    time: TimeSource,
    speechRecognition: SpeechRecognition,
    navController: NavHostController = rememberNavController(),
) {
    val speechPlayer = LocalSpeechPlayer.current
    // Nothing plays in the background. A rotation also stops the sound, and the learner can play it again.
    LifecycleStartEffect(speechPlayer) { onStopOrDispose { speechPlayer.stop() } }

    // The first load can take about a second, so it starts before a screen needs the content.
    LaunchedEffect(contentRepository) { contentRepository.catalog() }

    val placement: PlacementState? by placementRepository.state.collectAsStateWithLifecycle(initialValue = null)
    // Nothing is shown until the state is read, so onboarding never flashes for a returning learner.
    // A recreated screen already knows the answer. Without it, a second recreation that comes before the
    // state is read again would lose the open screen, because the navigation was not set up yet.
    var knownOnboarded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val onboarded = placement?.let { it.startLessonId != null } ?: knownOnboarded ?: return
    SideEffect { knownOnboarded = onboarded }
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
            val openLesson = { id: String -> navController.navigate(LessonDestination(id)) { launchSingleTop = true } }
            val openReviews = { minutes: Int? ->
                navController.navigate(ReviewSessionDestination(minutes ?: ALL_REVIEWS)) { launchSingleTop = true }
            }
            composable(TopLevelDestination.HOME.route) {
                HomeRoute(
                    contentRepository = contentRepository,
                    placementRepository = placementRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    schedule = reviewSchedule,
                    learningLogRepository = learningLogRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    time = time,
                    actions = HomeActions(
                        onOpenLesson = openLesson,
                        onReview = openReviews,
                        onOpenPath = { navController.navigateToTopLevel(TopLevelDestination.LEARN) },
                        onOpenProgress = { navController.navigateToTopLevel(TopLevelDestination.PROGRESS) },
                        onChangeGoal = { navController.navigateToTopLevel(TopLevelDestination.SETTINGS) },
                    ),
                )
            }
            composable(TopLevelDestination.LEARN.route) {
                LearnRoute(
                    contentRepository = contentRepository,
                    placementRepository = placementRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    onOpenLesson = openLesson,
                    onTakeTest = { navController.navigate(PLACEMENT_ROUTE) { launchSingleTop = true } },
                )
            }
            composable(TopLevelDestination.REVIEW.route) {
                ReviewRoute(
                    contentRepository = contentRepository,
                    schedule = reviewSchedule,
                    time = time,
                    onStart = openReviews,
                )
            }
            composable(TopLevelDestination.PROGRESS.route) {
                ProgressRoute(
                    contentRepository = contentRepository,
                    placementRepository = placementRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    learningLogRepository = learningLogRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    time = time,
                )
            }
            composable(TopLevelDestination.SETTINGS.route) { SettingsRoute(userPreferencesRepository, contentRepository) }
            composable(PLACEMENT_ROUTE) {
                val close: () -> Unit = { navController.popBackStack(PLACEMENT_ROUTE, inclusive = true) }
                PlacementRoute(contentRepository, placementRepository, onFinished = close, onCancel = close)
            }
            composable<LessonDestination> { entry ->
                LessonRoute(
                    lessonId = entry.toRoute<LessonDestination>().lessonId,
                    contentRepository = contentRepository,
                    placementRepository = placementRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    dueReviews = reviewSchedule,
                    reviewRepository = reviewRepository,
                    learningLogRepository = learningLogRepository,
                    time = time,
                    // Replaces the finished lesson, so Back leads to the screen it was opened from.
                    onOpenLesson = {
                        navController.navigate(LessonDestination(it)) {
                            popUpTo<LessonDestination> { inclusive = true }
                        }
                    },
                    onSpeak = {
                        navController.navigate(SpeakingDestination(entry.toRoute<LessonDestination>().lessonId)) {
                            launchSingleTop = true
                        }
                    },
                    onClose = { navController.popBackStack<LessonDestination>(inclusive = true) },
                )
            }
            composable<SpeakingDestination> { entry ->
                SpeakingRoute(
                    lessonId = entry.toRoute<SpeakingDestination>().lessonId,
                    contentRepository = contentRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    recognition = speechRecognition,
                    onClose = { navController.popBackStack<SpeakingDestination>(inclusive = true) },
                )
            }
            composable<ReviewSessionDestination> { entry ->
                ReviewSessionRoute(
                    minutes = entry.toRoute<ReviewSessionDestination>().minutes.takeIf { it != ALL_REVIEWS },
                    contentRepository = contentRepository,
                    lessonProgressRepository = lessonProgressRepository,
                    dueReviews = reviewSchedule,
                    reviewRepository = reviewRepository,
                    learningLogRepository = learningLogRepository,
                    time = time,
                    onClose = { navController.popBackStack<ReviewSessionDestination>(inclusive = true) },
                )
            }
        }
    }
}

@Composable
internal fun SpanishPlusNavigationBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // The test, a lesson, and reviews are separate tasks; leaving them halfway through a tab would be confusing.
    if (currentDestination?.route == PLACEMENT_ROUTE) return
    if (currentDestination?.hasRoute<LessonDestination>() == true) return
    if (currentDestination?.hasRoute<ReviewSessionDestination>() == true) return
    if (currentDestination?.hasRoute<SpeakingDestination>() == true) return

    val labels = TopLevelDestination.entries.map { stringResource(it.labelRes) }
    BoxWithConstraints {
        val labelStyle = fittingLabelStyle(labels, maxWidth / labels.size - Spacing.sm)
        NavigationBar {
            TopLevelDestination.entries.forEachIndexed { index, destination ->
                val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                NavigationBarItem(
                    selected = selected,
                    onClick = { navController.navigateToTopLevel(destination) },
                    // The visible label already names the item for screen readers.
                    icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                    label = {
                        AppText(
                            text = labels[index],
                            style = if (selected) labelStyle.copy(fontWeight = FontWeight.Bold) else labelStyle,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
        }
    }
}

/**
 * The labels grow with the font of the phone until the longest one fills its place. Cutting it off would hide
 * what the tab is, and a second line would break the word.
 */
@Composable
private fun fittingLabelStyle(labels: List<String>, width: Dp): TextStyle {
    val style = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    val available = with(LocalDensity.current) { width.toPx() }
    // A window can have no width for a moment while it opens.
    if (available <= 0f) return style
    return remember(labels, style, available, measurer) {
        // The selected label is bold, which is the widest it can be.
        val widest = labels.maxOf { measurer.measure(it, style.copy(fontWeight = FontWeight.Bold)).size.width }
        val scale = (available / widest).coerceAtMost(1f)
        style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale)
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
