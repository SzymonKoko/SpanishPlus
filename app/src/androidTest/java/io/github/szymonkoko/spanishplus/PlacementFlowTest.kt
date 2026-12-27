package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PlacementFlowTest {
    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState())

    /** Lessons completed by another test would change the next lesson. */
    @get:Rule(order = 0)
    val lessonProgress = LessonProgressRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val catalog: ContentCatalog by lazy {
        runBlocking { (compose.activity.application as SpanishPlusApplication).contentRepository.catalog() }
    }

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun title(lessonId: String) = catalog.lessons.single { it.id == lessonId }.titlePl

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun click(@StringRes id: Int, vararg args: Any) {
        waitFor(hasText(text(id, *args)))
        compose.onNodeWithText(text(id, *args)).performClick()
    }

    private fun openTab(destination: TopLevelDestination) {
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            hasText(text(destination.labelRes))
        waitFor(tab)
        compose.onNode(tab).performClick()
    }

    /** Answers correctly up to [firstUnknown], then "I don't know" for that question and the rest. */
    private fun completeTest(firstUnknown: String) {
        click(R.string.placement_start)
        val questions = catalog.placementExercises
        val unknownFrom = questions.indexOfFirst { it.id == firstUnknown }
        questions.forEachIndexed { index, exercise ->
            waitFor(hasText(text(R.string.placement_question_number, index + 1, questions.size)))
            val question = exercise.payload as ChoicePayload
            val answer =
                if (index < unknownFrom) question.choices[question.correctIndex] else text(R.string.placement_dont_know)
            compose.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasText(answer),
            ).performScrollTo().performClick()
            click(if (index < questions.lastIndex) R.string.placement_next else R.string.placement_finish)
        }
    }

    @Test
    fun completingTheTestExplainsAndStoresTheStart() {
        completeTest(firstUnknown = "exercise.vivir-form-choice")

        waitFor(hasText(text(R.string.placement_reason_gap, text(R.string.skill_grammar).lowercase())))
        // One of the listening questions comes before the first unknown one.
        compose.onNodeWithText(text(R.string.skill_score, 1, 3), substring = true).performScrollTo()
        compose.onNodeWithText(text(R.string.placement_disclaimer)).performScrollTo()
        assertEquals(catalog.placementExercises.size, placement.stored().answers.size)
        assertNull(placement.stored().startLessonId)

        // Closing the app here must not lose the answers.
        compose.activityRule.scenario.recreate()
        click(R.string.placement_confirm, title("lesson.verbs-regular"))

        openTab(TopLevelDestination.LEARN)
        waitFor(hasText(text(R.string.path_next, title("lesson.verbs-regular"))))
        assertEquals("lesson.verbs-regular", placement.stored().startLessonId)
        openTab(TopLevelDestination.PROGRESS)
        waitFor(hasText(text(R.string.skill_score, 1, 3), substring = true))
    }

    @Test
    fun listeningQuestionsCanBeLeftOutWithoutLoweringTheResult() {
        click(R.string.placement_start)
        val questions = catalog.placementExercises
        questions.forEachIndexed { index, exercise ->
            waitFor(hasText(text(R.string.placement_question_number, index + 1, questions.size)))
            val question = exercise.payload as ChoicePayload
            val listening = exercise.payload is ExercisePayload.Listening
            if (listening) waitFor(hasText(text(R.string.audio_play)))
            compose.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasText(
                    if (listening) text(R.string.placement_cannot_listen) else question.choices[question.correctIndex],
                ),
            ).performScrollTo().performClick()
            click(if (index < questions.lastIndex) R.string.placement_next else R.string.placement_finish)
        }
        waitFor(hasText(text(R.string.placement_reason_not_checked)))
        compose.onNodeWithText(text(R.string.skill_not_assessed), substring = true).performScrollTo()
        assertEquals(questions.size - 3, placement.stored().answers.size)
    }

    @Test
    fun skippingTheTestAllowsAnyStart() {
        click(R.string.placement_skip)
        waitFor(hasText(text(R.string.placement_reason_no_answers)))
        click(R.string.placement_choose_other)
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
                hasText(title("lesson.food-cafe"), substring = true),
        ).performScrollTo().performClick()
        click(R.string.placement_confirm, title("lesson.food-cafe"))

        openTab(TopLevelDestination.LEARN)
        waitFor(hasText(text(R.string.path_next, title("lesson.food-cafe"))))
        assertEquals(PlacementState(startLessonId = "lesson.food-cafe"), placement.stored())
    }

    @Test
    fun aQuestionCannotBePassedWithoutAChoice() {
        click(R.string.placement_start)
        waitFor(hasText(text(R.string.placement_next)))
        compose.onNodeWithText(text(R.string.placement_next)).assertIsNotEnabled()
        pressBack()
        waitFor(hasText(text(R.string.placement_intro_title)))
    }

    @Test
    fun lessonsCanBeSkippedAndTheTestRepeatedLater() {
        placement.set(PlacementState(startLessonId = "lesson.introductions-greetings"))
        openTab(TopLevelDestination.LEARN)
        val greetings = title("lesson.introductions-greetings")
        val skip = hasContentDescription("${text(R.string.path_skip)}: $greetings")
        waitFor(skip)
        compose.onNode(skip).performScrollTo().performClick()
        waitFor(hasText(text(R.string.path_next, title("lesson.introductions-about-me"))))
        assertTrue("lesson.introductions-greetings" in placement.stored().skippedLessonIds)

        waitFor(hasText(text(R.string.path_take_test)))
        compose.onNodeWithText(text(R.string.path_take_test)).performScrollTo().performClick()
        click(R.string.placement_cancel)
        waitFor(hasText(text(R.string.learn_title)))
        assertEquals("lesson.introductions-greetings", placement.stored().startLessonId)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
