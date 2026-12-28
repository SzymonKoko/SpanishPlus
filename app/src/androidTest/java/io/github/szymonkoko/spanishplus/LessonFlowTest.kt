package io.github.szymonkoko.spanishplus

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.assembleSession
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.domain.lesson.lessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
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

/** Goes through real lessons on the screen. "lesson.food-cafe" has every exercise type. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LessonFlowTest {
    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState(startLessonId = CAFE))

    @get:Rule(order = 0)
    val progress = LessonProgressRule()

    /** Due items would add a review step to every lesson. */
    @get:Rule(order = 0)
    val reviews = ReviewStateRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** Read before the app starts, because the app would load it on this thread and wait for the test forever. */
    private val catalog = runBlocking { targetApp.contentRepository.catalog() }
    private val dataStoreDirectory by lazy { File(compose.activity.filesDir, "datastore") }

    private fun lesson(id: String) = catalog.item(id) as Lesson

    @After
    fun allowWrites() = assertTrue(dataStoreDirectory.setWritable(true))

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onNode(matcher).performClick()
    }

    /** Not by touch: the buttons move with the keyboard, and a touch could land where one was a moment ago. */
    private fun clickButton(@StringRes id: Int) {
        val button = hasText(text(id)) and hasClickAction() and isEnabled()
        waitFor(button)
        compose.onNode(button).assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
    }

    /** For parts of an exercise, which can be below the visible area. */
    private fun clickInContent(label: String) {
        val target = hasText(label) and hasClickAction()
        waitFor(target)
        compose.onNode(target).performScrollTo().performClick()
    }

    private fun openLearnTab() = click(
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            hasText(text(TopLevelDestination.LEARN.labelRes)),
    )

    private fun plan(lessonId: String, minutes: Int) =
        assembleSession(catalog, lesson(lessonId), progress.stored(), emptyList(), minutes).activities

    private fun startNextLesson(minutes: Int) {
        openLearnTab()
        clickButton(R.string.path_start_lesson)
        val choice = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
            hasText(text(R.string.lesson_minutes, minutes))
        waitFor(choice)
        compose.onNode(choice).performScrollTo().performClick()
        clickButton(R.string.lesson_start)
    }

    /** Matches any phase and total, because a wrong answer adds a step. */
    private fun waitForStep(number: Int) = waitFor(
        SemanticsMatcher("is step $number") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { ": krok $number z " in it.text }
        },
    )

    private fun answerCorrectly(activity: Activity) {
        when (val payload = payloadOf(catalog, activity)) {
            null -> Unit
            is ExercisePayload.RecallCard -> {
                clickButton(R.string.exercise_recall_show)
                clickButton(R.string.exercise_recall_good)
                return
            }
            is ExercisePayload.Translation -> type(payload.acceptedAnswers.first())
            is ExercisePayload.Cloze -> type(payload.acceptedAnswers.first())
            is ExercisePayload.Matching -> payload.itemIds.map { catalog.item(it) as TextItem }.forEach {
                clickInContent(it.esWithArticle)
                clickInContent(it.pl)
            }
            is ExercisePayload.SentenceOrdering -> payload.tokens.forEach(::clickInContent)
            is ExercisePayload.MultipleChoice -> clickInContent(payload.choices[payload.correctIndex])
            is ExercisePayload.Listening -> clickInContent(payload.choices[payload.correctIndex])
        }
        if (activity.kind == Activity.Kind.PRACTISE) {
            clickButton(R.string.lesson_check)
            waitFor(hasText(text(R.string.feedback_correct)))
        }
        clickButton(R.string.lesson_next)
    }

    private fun type(answer: String) {
        waitFor(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput(answer)
    }

    @Test
    fun aLessonWithEveryExerciseTypeCanBeCompleted() {
        val activities = plan(CAFE, minutes = 60)
        assertEquals(
            "every exercise type is on the way",
            7,
            activities.mapNotNull { payloadOf(catalog, it)?.javaClass }.distinct().size,
        )
        startNextLesson(minutes = 60)
        activities.forEachIndexed { index, activity ->
            waitForStep(index + 1)
            answerCorrectly(activity)
        }

        waitFor(hasText(text(R.string.finish_lesson_completed, lesson(CAFE).titlePl)))
        assertEquals(LessonStatus.COMPLETED, lessonStatus(catalog, lesson(CAFE), progress.stored()))
        assertTrue(progress.stored().results.values.all { it == Outcome.CORRECT })

        clickButton(R.string.lesson_close)
        waitFor(hasText(text(R.string.path_status_completed)))
        waitFor(hasText(text(R.string.path_status_next)) and hasText(lesson("lesson.food-meals").titlePl, substring = true))
    }

    @Test
    fun feedbackSurvivesRecreationAndAnInterruptedLessonContinues() {
        openLearnTab()
        val greetings = lesson("lesson.introductions-greetings")
        val open = hasContentDescription("${text(R.string.path_open)}: ${greetings.titlePl}")
        // Only the unit of the next lesson is open.
        val path = hasScrollAction()
        val unit = hasText(checkNotNull(catalog.unitOf(greetings.id)).titlePl) and hasClickAction()
        waitFor(path)
        compose.onNode(path).performScrollToNode(unit)
        compose.onNode(unit).performClick()
        compose.onNode(path).performScrollToNode(open)
        compose.onNode(open).performClick()
        clickButton(R.string.lesson_start)

        val activities = plan(greetings.id, minutes = 30)
        val translation = activities.indexOfFirst { it.contentId == "exercise.name-question-translate" }
        activities.take(translation).forEachIndexed { index, activity ->
            waitForStep(index + 1)
            answerCorrectly(activity)
        }
        waitForStep(translation + 1)
        compose.onNode(hasText(text(R.string.lesson_check))).assertIsNotEnabled()
        type("Como te llamas")
        compose.activityRule.scenario.recreate()
        waitFor(hasSetTextAction() and hasText("Como te llamas"))
        clickButton(R.string.lesson_check)

        waitFor(hasText(text(R.string.feedback_accent_slip)))
        compose.onNode(hasText("¿Cómo te llamas?")).performScrollTo().assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        waitFor(hasText(text(R.string.feedback_accent_slip)))
        assertEquals(Outcome.ACCENT_SLIP, progress.stored().results["exercise.name-question-translate"])

        pressBack()
        waitFor(hasText(text(R.string.lesson_leave_saved)))
        clickButton(R.string.lesson_leave_confirm)
        waitFor(open)
        waitFor(hasText(text(R.string.path_status_started)))
        compose.onNode(open).performClick()
        waitFor(hasText(text(R.string.lesson_continue)))
    }

    /** Android does this when, for example, the theme and the font size change together. */
    @Test
    fun twoQuickRecreationsStayInTheLesson() {
        startNextLesson(minutes = 5)
        waitForStep(1)
        clickButton(R.string.lesson_next)
        waitForStep(2)
        compose.activityRule.scenario.onActivity { it.recreate() }
        compose.activityRule.scenario.recreate()
        waitForStep(2)
    }

    @Test
    fun aFailedSaveKeepsTheAnswersUntilTheyCanBeStored() {
        startNextLesson(minutes = 5)
        waitForStep(1)
        assertTrue(dataStoreDirectory.setWritable(false))
        clickButton(R.string.lesson_next)
        waitFor(hasText(text(R.string.lesson_save_failed)))
        waitForStep(2)
        assertEquals(LessonProgress(), progress.stored())

        clickButton(R.string.lesson_stop)
        waitFor(hasText(text(R.string.lesson_leave_unsaved)))
        clickButton(R.string.lesson_leave_cancel)

        allowWrites()
        clickButton(R.string.lesson_next)
        waitForStep(3)
        compose.waitUntilDoesNotExist(hasText(text(R.string.lesson_save_failed)), TIMEOUT)
        compose.waitUntil(TIMEOUT) { progress.stored().introduced.size == 2 }
    }

    private companion object {
        const val CAFE = "lesson.food-cafe"
        const val TIMEOUT = 10_000L
    }
}
