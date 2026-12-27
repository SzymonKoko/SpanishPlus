package io.github.szymonkoko.spanishplus

import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.annotation.StringRes
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.audio.Playback
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.review.DeviceTime
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.today
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opens a lesson in which only the listening exercise about a dialogue is left. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ListeningFlowTest {
    @get:Rule(order = 0)
    val placement = PlacementStateRule(PlacementState(startLessonId = LESSON))

    @get:Rule(order = 0)
    val progress = LessonProgressRule(
        LessonProgress(
            introduced = lesson.newItems.toSet(),
            results = (lesson.exercises - EXERCISE).associateWith { Outcome.CORRECT },
        ),
    )

    /** Due tomorrow. Learned words without a schedule are due at once and would come before the exercise. */
    @get:Rule(order = 0)
    val reviews = ReviewStateRule(lesson.newItems.map { introducedItem(it, DeviceTime.today()) })

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val player by lazy { targetApp.speechPlayer }

    private fun text(@StringRes id: Int) = compose.activity.getString(id)

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT)

    private fun click(label: String) {
        val target = hasText(label) and hasClickAction()
        waitFor(target)
        compose.onNode(target).performClick()
    }

    private fun clickInContent(label: String) {
        val target = hasText(label) and hasClickAction()
        waitFor(target)
        compose.onNode(target).performScrollTo().performClick()
    }

    private fun assertTranscript(shown: Boolean) =
        assertEquals(shown, compose.onAllNodes(hasText(LINE, substring = true)).fetchSemanticsNodes().isNotEmpty())

    private fun play() {
        clickInContent(text(R.string.audio_play))
        waitFor(hasText(text(R.string.audio_stop)))
        compose.waitUntil(TIMEOUT) { player.playback.value is Playback.Playing }
    }

    private fun waitForSilence() = compose.waitUntil(TIMEOUT) { player.playback.value == Playback.Idle }

    @Before
    fun openTheExercise() {
        click(text(R.string.destination_learn))
        click(text(R.string.path_continue_lesson))
        click(text(R.string.lesson_continue))
        waitFor(hasText(text(R.string.exercise_listening)))
    }

    @Test
    fun theTextAppearsAfterTheAnswerAndTheResultCountsAsListening() {
        play()
        assertTranscript(shown = false)
        clickInContent(CORRECT_CHOICE)
        click(text(R.string.lesson_check))
        waitFor(hasText(text(R.string.feedback_correct)))
        assertTranscript(shown = true)
        compose.onNode(hasText(TRANSLATION)).performScrollTo().assertIsDisplayed()
        assertEquals(Outcome.CORRECT, progress.stored().results[EXERCISE])
        // It can be heard again, now together with the text.
        player.stopOnMainThread()
        play()
    }

    @Test
    fun aLearnerWhoCannotListenReadsInsteadAndTheResultSaysSo() {
        clickInContent(CORRECT_CHOICE)
        clickInContent(text(R.string.exercise_listening_show_transcript))
        waitFor(hasText(text(R.string.exercise_listening_transcript_note)))
        assertTranscript(shown = true)
        assertEquals(0, compose.onAllNodes(hasText(TRANSLATION)).fetchSemanticsNodes().size)

        compose.activityRule.scenario.recreate()
        waitFor(hasText(text(R.string.exercise_listening_transcript_note)))
        click(text(R.string.lesson_check))
        waitFor(hasText(text(R.string.feedback_with_transcript)))
        assertEquals(Outcome.WITH_TRANSCRIPT, progress.stored().results[EXERCISE])
    }

    @Test
    fun theSoundStopsInTheBackgroundAndCanBePlayedAgain() {
        play()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(Playback.Idle, player.playback.value)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        play()
    }

    @Test
    fun theSoundStopsOnRotationAndTheAnswerStays() {
        clickInContent(CORRECT_CHOICE)
        play()
        compose.activityRule.scenario.recreate()
        waitForSilence()
        waitFor(hasText(text(R.string.audio_play)))
        click(text(R.string.lesson_check))
        waitFor(hasText(text(R.string.feedback_correct)))
    }

    @Test
    fun theSoundStopsWhenTheLearnerLeaves() {
        play()
        click(text(R.string.lesson_stop))
        click(text(R.string.lesson_leave_confirm))
        waitForSilence()
    }

    @Test
    fun theSoundStopsWhenAnotherAppTakesTheAudio() {
        play()
        val audioManager = compose.activity.getSystemService(AudioManager::class.java)
        val call = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setOnAudioFocusChangeListener {}
            .build()
        audioManager.requestAudioFocus(call)
        try {
            waitForSilence()
        } finally {
            audioManager.abandonAudioFocusRequest(call)
        }
        waitFor(hasText(text(R.string.audio_play)))
    }

    private companion object {
        const val LESSON = "lesson.introductions-about-me"
        const val EXERCISE = "exercise.first-meeting-adam-listening"
        const val CORRECT_CHOICE = "Z Polski"
        const val LINE = "Soy de Polonia."
        const val TRANSLATION = "Jestem z Polski. A ty?"
        const val TIMEOUT = 10_000L

        val lesson: Lesson by lazy { runBlocking { targetApp.contentRepository.catalog() }.item(LESSON) as Lesson }
    }
}
