package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Makes the real DataStore files impossible to replace, which fails in the same way as a full disk. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SaveFailureTest {
    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState())

    /** Lessons completed by another test would change the next lesson. */
    @get:Rule(order = 0)
    val lessonProgress = LessonProgressRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val dataStoreDirectory by lazy { File(compose.activity.filesDir, "datastore") }

    private val catalog = runBlocking { targetApp.contentRepository.catalog() }

    @After
    fun allowWrites() = assertTrue(dataStoreDirectory.setWritable(true))

    private fun blockWrites() = assertTrue(dataStoreDirectory.setWritable(false))

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onNode(matcher).performClick()
    }

    private fun openTab(destination: TopLevelDestination) = click(
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(text(destination.labelRes)),
    )

    private val message by lazy {
        hasText(text(R.string.save_failed)) and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    }

    private fun assertMessageShown() {
        waitFor(message)
        compose.onNode(message).assertIsDisplayed()
    }

    @Test
    fun onboardingStaysOpenUntilTheStartIsSaved() {
        click(hasText(text(R.string.placement_skip)))
        waitFor(hasText(text(R.string.placement_reason_no_answers)))
        val confirm = hasText(text(R.string.placement_confirm, ""), substring = true)

        blockWrites()
        click(confirm)
        assertMessageShown()
        assertEquals(PlacementState(), placement.stored())

        allowWrites()
        click(confirm)
        openTab(TopLevelDestination.LEARN)
        waitFor(hasText(text(R.string.learn_title)))
    }

    @Test
    fun theLearningPathReportsAFailedSaveNextToTheVisibleLessons() {
        placement.set(PlacementState(startLessonId = "lesson.introductions-greetings"))
        openTab(TopLevelDestination.LEARN)
        val list = hasScrollAction()
        waitFor(list)
        val startHere = hasContentDescription(text(R.string.path_start_here), substring = true) and
            hasContentDescription(catalog.lessons[2].titlePl, substring = true)
        compose.onNode(list).performScrollToNode(startHere)

        blockWrites()
        compose.onNode(startHere).performClick()
        assertMessageShown()
        assertEquals("lesson.introductions-greetings", placement.stored().startLessonId)

        allowWrites()
        // The message takes some of the height, so the lesson may have to be scrolled back into view.
        compose.onNode(list).performScrollToNode(startHere)
        compose.onNode(startHere).performClick()
        compose.waitUntilDoesNotExist(message, TIMEOUT)
        compose.waitUntil(TIMEOUT) { placement.stored().startLessonId != "lesson.introductions-greetings" }
    }

    @Test
    fun settingsKeepTheStoredGoalUntilTheNewOneIsSaved() {
        val application = compose.activity.application as SpanishPlusApplication
        runBlocking { application.userPreferencesRepository.setDailyGoalMinutes(30) }
        placement.set(PlacementState(startLessonId = "lesson.introductions-greetings"))
        openTab(TopLevelDestination.SETTINGS)
        fun goal(minutes: Int) = hasText(text(R.string.settings_daily_goal_minutes, minutes))
        waitFor(goal(30) and isSelected())

        blockWrites()
        click(goal(20))
        assertMessageShown()
        compose.onNode(goal(30) and isSelected()).assertExists()

        allowWrites()
        click(goal(20))
        waitFor(goal(20) and isSelected())
        compose.waitUntilDoesNotExist(message, TIMEOUT)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
