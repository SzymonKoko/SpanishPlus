package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.review.DeviceTime
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.today
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reviews on the screen, with two items that were learned some days ago. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReviewFlowTest {
    private val today = DeviceTime.today()

    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState(startLessonId = "lesson.introductions-greetings"))

    @get:Rule(order = 0)
    val progress = LessonProgressRule()

    @get:Rule(order = 0)
    val reviews = ReviewStateRule(listOf(introducedItem(WATER, today - 5), introducedItem(THANKS, today - 3)))

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** Read before the app starts, because the app would load it on this thread and wait for the test forever. */
    private val catalog = runBlocking { targetApp.contentRepository.catalog() }

    private fun polish(id: String) = (catalog.item(id) as TextItem).pl

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun waitForText(@StringRes id: Int, vararg args: Any) = waitFor(hasText(text(id, *args)))

    private fun click(@StringRes id: Int) {
        val button = hasText(text(id)) and hasClickAction()
        waitFor(button)
        compose.onNode(button).performClick()
    }

    private fun openTab(destination: TopLevelDestination) {
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            hasText(text(destination.labelRes))
        waitFor(tab)
        compose.onNode(tab).performClick()
    }

    private fun recall(id: String, @StringRes rating: Int) {
        waitFor(hasText(polish(id)))
        click(R.string.exercise_recall_show)
        click(rating)
    }

    private fun step(number: Int, total: Int) = text(R.string.lesson_step, text(R.string.phase_review), number, total)

    @Test
    fun dueItemsAreReviewedAndScheduledAgain() {
        openTab(TopLevelDestination.REVIEW)
        waitForText(R.string.review_due_count, 2, 1, 1)
        waitFor(hasText(polish(WATER)) and hasText(text(R.string.review_state_first)))
        click(R.string.review_start)

        waitFor(hasText(step(1, 2)))
        recall(WATER, R.string.exercise_recall_again)
        waitFor(hasText(step(2, 3)))
        compose.activityRule.scenario.recreate()
        waitFor(hasText(step(2, 3)))
        recall(THANKS, R.string.exercise_recall_easy)
        recall(WATER, R.string.exercise_recall_good)
        waitForText(R.string.finish_score, 1, 2)
        click(R.string.review_close)

        waitForText(R.string.review_all_done)
        waitForText(R.string.review_next_tomorrow, 1)
        assertEquals(today + 1, reviews.stored().getValue(WATER).dueDay)
        assertTrue(reviews.stored().getValue(THANKS).dueDay > today + 1)
        assertEquals(
            listOf(WATER to RecallRating.AGAIN, THANKS to RecallRating.EASY),
            reviews.history().map { it.itemId to it.rating },
        )
    }

    @Test
    fun aLessonStartsWithTheDueItemsAndMarksThemAsReviews() {
        openTab(TopLevelDestination.LEARN)
        click(R.string.path_start_lesson)
        waitForText(R.string.lesson_plan_step, text(R.string.phase_review), 2)
        click(R.string.lesson_start)
        waitFor(hasText("${text(R.string.phase_review)}: krok 1 ", substring = true))
        recall(WATER, R.string.exercise_recall_good)
        recall(THANKS, R.string.exercise_recall_good)
        waitFor(hasText("${text(R.string.phase_new_material)}: krok 3 ", substring = true))
        compose.waitUntil(TIMEOUT) { reviews.history().size == 2 }
        assertTrue(reviews.stored().values.none { it.isDue(today) })
    }

    @Test
    fun aFailedSaveKeepsTheRatingUntilItCanBeStored() {
        openTab(TopLevelDestination.REVIEW)
        click(R.string.review_start)
        reviews.allowWrites(false)
        recall(WATER, R.string.exercise_recall_good)
        waitForText(R.string.lesson_save_failed)
        recall(THANKS, R.string.exercise_recall_good)
        waitForText(R.string.review_finish_title)
        assertTrue(reviews.history().isEmpty())
        click(R.string.review_close)
        waitForText(R.string.lesson_leave_unsaved)
        click(R.string.lesson_leave_cancel)

        reviews.allowWrites(true)
        click(R.string.lesson_save_again)
        compose.waitUntil(TIMEOUT) { reviews.history().size == 2 }
        click(R.string.review_close)
        waitForText(R.string.review_all_done)
    }

    @Test
    fun wordsFromLessonsBeforeTheSchedulerAreDue() {
        runBlocking { compose.activity.lessonProgressDataStore.updateData { LessonProgress(introduced = setOf("word.hoy")) } }
        openTab(TopLevelDestination.REVIEW)
        waitForText(R.string.review_due_count, 3, 2, 1)
        waitFor(hasText(polish("word.hoy")))
        compose.onNode(hasText(polish("word.hoy"))).performScrollTo()
        compose.waitUntil(TIMEOUT) { "word.hoy" in reviews.stored() }
        assertEquals(LessonProgress(introduced = setOf("word.hoy")), progress.stored())
    }

    private companion object {
        const val WATER = "word.agua"
        const val THANKS = "phrase.gracias"
        const val TIMEOUT = 10_000L
    }
}
