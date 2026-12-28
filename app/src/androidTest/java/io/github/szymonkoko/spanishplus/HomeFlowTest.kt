package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.motivation.LearningKind
import io.github.szymonkoko.spanishplus.domain.motivation.LearningRecord
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.review.DeviceTime
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.today
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The dashboard for a new and for a returning learner. The database rule also clears the learning log. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeFlowTest {
    private val today = DeviceTime.today()

    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState(startLessonId = GREETINGS))

    @get:Rule(order = 0)
    val progress = LessonProgressRule()

    @get:Rule(order = 0)
    val reviews = ReviewStateRule()

    @get:Rule(order = 0)
    val preferences = PreferencesRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** Read before the app starts, because the app would load it on this thread and wait for the test forever. */
    private val catalog = runBlocking { targetApp.contentRepository.catalog() }
    private val lesson = catalog.item(GREETINGS) as Lesson

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun waitForText(@StringRes id: Int, vararg args: Any) =
        compose.waitUntilAtLeastOneExists(hasText(text(id, *args)), TIMEOUT)

    private fun click(label: String) {
        val button = hasText(label) and hasClickAction()
        compose.waitUntilAtLeastOneExists(button, TIMEOUT)
        compose.onNode(button).performScrollTo().performClick()
    }

    private fun openTab(destination: TopLevelDestination) {
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(text(destination.labelRes))
        compose.waitUntilAtLeastOneExists(tab, TIMEOUT)
        compose.onNode(tab).performClick()
    }

    private fun recall(@StringRes rating: Int) {
        // The buttons of a step stay visible below the content, so there is nothing to scroll.
        listOf(R.string.exercise_recall_show, rating).forEach {
            val button = hasText(text(it)) and hasClickAction()
            compose.waitUntilAtLeastOneExists(button, TIMEOUT)
            compose.onNode(button).performClick()
        }
    }

    private fun learn(vararg records: LearningRecord) =
        runBlocking { targetApp.learningLogRepository.record(records.toList()) }

    private fun answered(id: String, day: Long, seconds: Int) =
        LearningRecord(id, day * 1000, day, LearningKind.PRODUCTION, correct = true, repeated = false, seconds)

    private fun xp() = runBlocking { targetApp.learningLogRepository.days.first().sumOf { it.xp } }

    @Test
    fun aNewLearnerGetsAPlanAndStartsTheFirstLesson() {
        waitForText(R.string.home_goal_progress, 0, 30)
        waitForText(R.string.home_plan_no_reviews)
        waitForText(R.string.streak_none)
        waitForText(R.string.home_plan_lesson_new, lesson.titlePl)
        click(text(R.string.home_start))
        waitForText(R.string.lesson_plan_title)
        compose.onNode(hasText(text(R.string.lesson_close))).performClick()
        waitForText(R.string.home_goal_title)
    }

    @Test
    fun reviewsFromTheDashboardCountOnceAndBringTheLearnerBack() {
        runBlocking {
            targetApp.reviewRepository.addMissing(listOf("word.agua", "word.pan").map { introducedItem(it, today - 3) })
            targetApp.userPreferencesRepository.setDailyGoalMinutes(5)
        }
        learn(answered("exercise.a", today - 1, 60), answered("exercise.b", today, 275))
        waitForText(R.string.home_plan_reviews, 2, 1)
        waitForText(R.string.home_goal_left, 1)
        waitForText(R.string.streak_current, 2)
        click(text(R.string.home_only_reviews, 1))

        reviews.allowWrites(false)
        recall(R.string.exercise_recall_good)
        waitForText(R.string.lesson_save_failed)
        recall(R.string.exercise_recall_good)
        waitForText(R.string.review_finish_title)
        assertEquals(20, xp())
        reviews.allowWrites(true)
        compose.onNode(hasText(text(R.string.lesson_save_again))).performClick()
        // The points are stored before the lesson progress. The button is there until everything is.
        compose.waitUntilDoesNotExist(hasText(text(R.string.lesson_save_again)), TIMEOUT)
        assertEquals(30, xp())
        compose.onNode(hasText(text(R.string.review_close))).performClick()

        waitForText(R.string.home_goal_reached)
        waitForText(R.string.home_xp, 20, 30)
        compose.activityRule.scenario.recreate()
        waitForText(R.string.home_goal_reached)
        assertEquals(30, xp())
        openTab(TopLevelDestination.PROGRESS)
        waitForText(R.string.week_reviews, 2, 2)
        waitForText(R.string.week_new_items, 0)
    }

    @Test
    fun manyReviewsFillASessionAsLongAsTheGoal() {
        runBlocking {
            val due = (catalog.phrases.map { it.id } + catalog.vocabulary.map { it.id }).take(48)
            targetApp.reviewRepository.addMissing(due.map { introducedItem(it, today - 3) })
            targetApp.userPreferencesRepository.setDailyGoalMinutes(10)
        }
        waitForText(R.string.home_plan_reviews, 48, 12)
        waitForText(R.string.home_plan_lesson_waits, lesson.titlePl)
        waitForText(R.string.review_start_short, 5)
        click(text(R.string.home_only_reviews, 10))
        waitForText(R.string.lesson_step, text(R.string.phase_review), 1, 40)
    }

    @Test
    fun aMissedWeekIsWelcomedWithoutLosingAnything() {
        learn(answered("exercise.a", today - 8, 60), answered("exercise.a", today - 7, 60))
        waitForText(R.string.home_back_after_break)
        waitForText(R.string.home_xp, 0, 20)
        openTab(TopLevelDestination.PROGRESS)
        waitForText(R.string.streak_longest, 2)
        waitForText(R.string.total_learning_days, 2)
    }

    @Test
    fun progressWithoutDatesIsKeptAndExplained() {
        runBlocking {
            targetApp.lessonProgressRepository.add(
                LessonProgress(lesson.newItems.toSet(), lesson.exercises.associateWith { Outcome.CORRECT }),
            )
        }
        openTab(TopLevelDestination.PROGRESS)
        waitForText(R.string.total_undated)
        waitForText(R.string.total_lessons, 1, catalog.lessons.size)
        waitForText(R.string.week_days, 0)
        openTab(TopLevelDestination.HOME)
        compose.waitUntil(TIMEOUT) { progress.stored().completed == setOf(GREETINGS) }
        waitForText(R.string.home_xp, 0, 0)
    }

    @Test
    fun theLearnerChangesTheGoalAndTurnsMotivationOff() {
        click(text(R.string.home_change_goal))
        click(text(R.string.settings_daily_goal_minutes, 5))
        val switch = isToggleable() and hasText(text(R.string.settings_motivation_show))
        compose.onNode(switch).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) {
            runBlocking { !targetApp.userPreferencesRepository.preferences.first().showsMotivation }
        }
        compose.onNode(switch).assertIsOff()

        openTab(TopLevelDestination.HOME)
        waitForText(R.string.home_goal_progress, 0, 5)
        fun shown(@StringRes id: Int) = compose.onAllNodes(hasText(text(id))).fetchSemanticsNodes().isNotEmpty()
        assertTrue(!shown(R.string.home_motivation_title))
        openTab(TopLevelDestination.PROGRESS)
        waitForText(R.string.week_title)
        assertTrue(!shown(R.string.milestones_title))
    }

    private companion object {
        const val GREETINGS = "lesson.introductions-greetings"
        const val TIMEOUT = 10_000L
    }
}
