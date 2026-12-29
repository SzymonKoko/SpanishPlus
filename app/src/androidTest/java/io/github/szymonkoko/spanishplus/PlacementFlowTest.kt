package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.StartReason
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import io.github.szymonkoko.spanishplus.domain.placement.maxPlacementQuestions
import io.github.szymonkoko.spanishplus.domain.placement.nextPlacementQuestion
import io.github.szymonkoko.spanishplus.ui.components.labelRes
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

    /** Read before the app starts, because the app would load it on this thread and wait for the test forever. */
    private val catalog = runBlocking { targetApp.contentRepository.catalog() }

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

    /** The next lesson, as the learning path shows it. */
    private fun next(lessonId: String) =
        hasText(text(R.string.path_status_next)) and hasText(title(lessonId), substring = true)

    /** Takes the whole test. [answer] gets the number of the unit, counted from 0, and null means "cannot listen". */
    private fun completeTest(answer: (unit: Int, Exercise) -> Boolean?) {
        click(R.string.placement_start)
        val answers = linkedMapOf<String, Boolean?>()
        while (true) {
            val exercise = nextPlacementQuestion(catalog, answers) ?: break
            waitFor(hasText(text(R.string.placement_question_number, answers.size + 1, maxPlacementQuestions(catalog))))
            val question = exercise.payload as ChoicePayload
            if (exercise.skill == Skill.LISTENING) waitFor(hasText(text(R.string.audio_play)))
            val answered = answer(catalog.placementByUnit.indexOfFirst { exercise in it }, exercise)
            val label = when (answered) {
                true -> question.choices[question.correctIndex]
                false -> text(R.string.placement_dont_know)
                null -> text(R.string.placement_cannot_listen)
            }
            compose.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasText(label),
            ).performScrollTo().performClick()
            answers[exercise.id] = answered
            val last = nextPlacementQuestion(catalog, answers) == null
            click(if (last) R.string.placement_finish else R.string.placement_next)
        }
    }

    @Test
    fun completingTheTestExplainsAndStoresTheStart() {
        completeTest { unit, _ -> unit < 2 }

        waitFor(hasText(text(R.string.placement_result_title)))
        val stored = placement.stored()
        val result = evaluatePlacement(catalog, stored)
        assertEquals("lesson.verbs-regular", result.suggestedStart.id)
        val reason = when (result.reason) {
            StartReason.GAP -> R.string.placement_reason_gap
            else -> R.string.placement_reason_gap_in_unit
        }
        waitFor(hasText(text(reason, result.gapSkills.joinToString { text(it.labelRes).lowercase() })))
        val skill = result.skills.first { it.assessed }
        val score = hasText(text(R.string.skill_score, skill.correct, skill.answered), substring = true)
        compose.onAllNodes(score).onFirst().performScrollTo()
        compose.onNodeWithText(text(R.string.placement_disclaimer)).performScrollTo()
        assertTrue(stored.adaptive)
        assertNull(stored.startLessonId)

        // Closing the app here must not lose the answers.
        compose.activityRule.scenario.recreate()
        click(R.string.placement_confirm, title("lesson.verbs-regular"))

        openTab(TopLevelDestination.LEARN)
        waitFor(next("lesson.verbs-regular"))
        assertEquals("lesson.verbs-regular", placement.stored().startLessonId)
        openTab(TopLevelDestination.PROGRESS)
        waitFor(score)
    }

    @Test
    fun listeningQuestionsCanBeLeftOutWithoutLoweringTheResult() {
        completeTest { unit, exercise -> if (exercise.skill == Skill.LISTENING) null else unit < 4 }
        waitFor(hasText(text(R.string.placement_result_title)))
        compose.onNodeWithText(text(R.string.skill_not_assessed), substring = true).performScrollTo()
        val stored = placement.stored()
        assertTrue(stored.answers.keys.none { (catalog.item(it) as Exercise).skill == Skill.LISTENING })
        assertEquals(catalog.units[4].lessons.first(), evaluatePlacement(catalog, stored).suggestedStart.id)
    }

    @Test
    fun anUnfinishedTestContinuesAfterTheScreenIsRecreated() {
        click(R.string.placement_start)
        val first = checkNotNull(nextPlacementQuestion(catalog, emptyMap()))
        val second = checkNotNull(nextPlacementQuestion(catalog, mapOf(first.id to false)))
        waitFor(hasText(text(R.string.placement_dont_know)))
        compose.onNodeWithText(text(R.string.placement_dont_know)).performScrollTo().performClick()
        click(R.string.placement_next)
        val prompt = hasText((second.payload as ChoicePayload).promptPl)
        waitFor(prompt)
        compose.activityRule.scenario.recreate()
        waitFor(prompt)
    }

    @Test
    fun skippingTheTestAllowsAnyStart() {
        click(R.string.placement_skip)
        waitFor(hasText(text(R.string.placement_reason_no_answers)))
        click(R.string.placement_choose_other)
        val unit = checkNotNull(catalog.unitOf("lesson.food-cafe"))
        compose.onNodeWithText(text(R.string.placement_unit_choice, unit.titlePl, text(unit.cefr.labelRes)), substring = true)
            .performScrollTo().performClick()
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
                hasText(title("lesson.food-cafe"), substring = true),
        ).performScrollTo().performClick()
        click(R.string.placement_confirm, title("lesson.food-cafe"))

        openTab(TopLevelDestination.LEARN)
        waitFor(next("lesson.food-cafe"))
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
        waitFor(next("lesson.introductions-about-me"))
        assertTrue("lesson.introductions-greetings" in placement.stored().skippedLessonIds)

        // The path followed the next lesson down.
        compose.onNode(hasScrollAction()).performScrollToIndex(0)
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
