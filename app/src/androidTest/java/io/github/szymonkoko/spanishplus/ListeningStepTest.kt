package io.github.szymonkoko.spanishplus

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.lesson.LessonStep
import io.github.szymonkoko.spanishplus.ui.lesson.LessonUiState
import io.github.szymonkoko.spanishplus.ui.lesson.stepContent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two listening exercises in a row, which the bundled lessons do not have. */
@RunWith(AndroidJUnit4::class)
class ListeningStepTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val catalog = runBlocking { targetApp.contentRepository.catalog() }
    private var state by mutableStateOf(step(position = 0, SIXTEEN))
    private val answers = mutableListOf<Answer>()

    private fun step(position: Int, exercise: String): LessonUiState.Step {
        val activity = Activity(exercise, SessionPhase.INPUT, Activity.Kind.PRACTISE)
        return LessonUiState.Step(
            position = position,
            total = 3,
            activity = activity,
            content = stepContent(catalog, activity, seed = 1),
            answer = null,
            evaluation = null,
            explanationPl = null,
            spanishLocale = catalog.spanishLocale,
            unsaved = false,
        )
    }

    private fun payload(exercise: String) =
        (catalog.item(exercise) as Exercise).payload as ExercisePayload.Listening

    private fun assertTranscript(exercise: String, shown: Boolean) {
        val spanish = (catalog.item(payload(exercise).itemId) as TextItem).es
        compose.onAllNodesWithText(spanish).assertCountEquals(if (shown) 1 else 0)
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun text(@StringRes id: Int) = compose.activity.getString(id)

    private fun answerCorrectly(exercise: String): Answer {
        click(payload(exercise).run { choices[correctIndex] })
        compose.onNodeWithText(text(R.string.lesson_check)).performClick()
        return answers.last()
    }

    @Test
    fun aTextShownInOneExerciseStaysHiddenInTheNext() {
        compose.setContent {
            CompositionLocalProvider(LocalSpeechPlayer provides targetApp.speechPlayer) {
                LessonStep(state, saveFailure = null, onAnswer = { answers += it }, onNext = {}, onStop = {})
            }
        }
        assertTranscript(SIXTEEN, shown = false)
        click(text(R.string.exercise_listening_show_transcript))
        assertTranscript(SIXTEEN, shown = true)
        assertEquals(
            Answer.Chosen(payload(SIXTEEN).correctIndex, withTranscript = true),
            answerCorrectly(SIXTEEN),
        )

        // Another exercise, and then the first one again, as after a wrong answer.
        listOf(BOOK_PRICE, SIXTEEN).forEachIndexed { index, exercise ->
            state = step(position = index + 1, exercise)
            compose.waitForIdle()
            assertTranscript(exercise, shown = false)
            assertEquals(
                Answer.Chosen(payload(exercise).correctIndex, withTranscript = false),
                answerCorrectly(exercise),
            )
        }
    }

    private companion object {
        const val SIXTEEN = "exercise.sixteen-listening"
        const val BOOK_PRICE = "exercise.book-price-listening"
    }
}
