package io.github.szymonkoko.spanishplus

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.audio.DeviceVoice
import io.github.szymonkoko.spanishplus.domain.audio.Playback
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionSupport
import io.github.szymonkoko.spanishplus.domain.audio.SpeechPlayer
import io.github.szymonkoko.spanishplus.domain.audio.Utterance
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.speaking.Attempt
import io.github.szymonkoko.spanishplus.ui.speaking.MicrophoneDenial
import io.github.szymonkoko.spanishplus.ui.speaking.SpeakingScreen
import io.github.szymonkoko.spanishplus.ui.speaking.SpeakingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Shows states that depend on the phone, so they cannot be produced on one emulator image. */
@RunWith(AndroidJUnit4::class)
class SpeakingScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** A phone without any Spanish voice. */
    private object SilentPhone : SpeechPlayer {
        override val playback = MutableStateFlow<Playback>(Playback.Idle)
        override val deviceVoice = MutableStateFlow(DeviceVoice.NO_ENGINE)
        override fun checkDeviceVoice() = Unit
        override fun play(utterances: List<Utterance>, slow: Boolean) = error("there is nothing to play")
        override fun stop() = Unit
    }

    private var state by mutableStateOf(prompt())
    private var denial by mutableStateOf(MicrophoneDenial.NONE)
    private val events = mutableListOf<String>()

    private fun prompt(
        support: RecognitionSupport = RecognitionSupport.MAY_NEED_NETWORK,
        attempt: Attempt = Attempt.None,
    ) = SpeakingUiState.Prompt(
        position = 0,
        total = 2,
        item = Phrase(
            "phrase.hola", "¡Hola!", "Cześć!", cefr = CefrLevel.PRE_A1, topics = emptyList(),
            audio = AudioReference.Unavailable,
        ),
        support = support,
        attempt = attempt,
        spanishLocale = "es-ES",
    )

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalSpeechPlayer provides SilentPhone) {
            SpeakingScreen(
                state = state,
                denial = denial,
                onListen = { events += "listen" },
                onStopListening = { events += "stop" },
                onOpenSettings = { events += "settings" },
                onNext = { events += "next $it" },
                onClose = { events += "close" },
            )
        }
    }

    private fun text(@StringRes id: Int) = compose.activity.getString(id)

    private fun assertShown(@StringRes id: Int) {
        compose.onNodeWithText(text(id)).performScrollTo().assertIsDisplayed()
    }

    private fun assertAbsent(@StringRes id: Int) {
        compose.onAllNodesWithText(text(id)).assertCountEquals(0)
    }

    @Test
    fun aPhoneWithoutSpeechServicesStillAllowsPractice() {
        state = prompt(RecognitionSupport.UNAVAILABLE)
        show()
        assertShown(R.string.speaking_support_unavailable)
        assertAbsent(R.string.speaking_listen)
        compose.onAllNodesWithText("¡Hola!").assertCountEquals(0)

        compose.onNodeWithText(text(R.string.speaking_show_model)).performClick()
        compose.onNodeWithText("¡Hola!").assertIsDisplayed()
        // Nothing can read it aloud, so there is no button that would not work.
        assertAbsent(R.string.audio_play)
        compose.onNodeWithText(text(R.string.lesson_next)).performClick()
        assertEquals(listOf("next 0"), events)
    }

    @Test
    fun theLearnerReadsAboutTheNetworkBeforeTurningTheMicrophoneOn() {
        show()
        assertShown(R.string.speaking_support_network)
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText(text(R.string.speaking_listen)).performScrollTo().performClick()
        assertEquals(listOf("listen"), events)

        state = prompt(RecognitionSupport.ON_DEVICE)
        assertShown(R.string.speaking_support_on_device)
        assertAbsent(R.string.speaking_support_network)
    }

    @Test
    fun aRefusedMicrophoneLeavesAWayOn() {
        denial = MicrophoneDenial.DENIED
        show()
        assertShown(R.string.speaking_denied)
        assertAbsent(R.string.speaking_open_settings)
        denial = MicrophoneDenial.BLOCKED
        assertShown(R.string.speaking_blocked)
        assertShown(R.string.speaking_listen)
        compose.onNodeWithText(text(R.string.speaking_open_settings)).performScrollTo().performClick()
        assertEquals(listOf("settings"), events)
        compose.onNodeWithText(text(R.string.speaking_show_model)).assertIsDisplayed()
    }

    @Test
    fun everyResultIsExplained() {
        show()
        state = prompt(attempt = Attempt.Listening)
        compose.onNodeWithText(text(R.string.speaking_stop_listening)).performScrollTo().performClick()
        assertEquals(listOf("stop"), events)
        state = prompt(attempt = Attempt.Heard("hola", understood = true))
        assertShown(R.string.speaking_understood)
        state = prompt(attempt = Attempt.Heard("cola", understood = false))
        compose.onNodeWithText("${text(R.string.speaking_heard)} cola").performScrollTo().assertIsDisplayed()
        assertShown(R.string.speaking_heard_differently)
        mapOf(
            RecognitionFailure.NOTHING_HEARD to R.string.speaking_failed_nothing,
            RecognitionFailure.NETWORK to R.string.speaking_failed_network,
            RecognitionFailure.LANGUAGE_NOT_INSTALLED to R.string.speaking_failed_language,
            RecognitionFailure.OTHER to R.string.speaking_failed_other,
        ).forEach { (reason, message) ->
            state = prompt(attempt = Attempt.Failed(reason))
            assertShown(message)
            assertShown(R.string.speaking_listen)
        }
    }
}
