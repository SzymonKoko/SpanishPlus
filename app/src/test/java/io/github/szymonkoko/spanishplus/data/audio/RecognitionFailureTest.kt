package io.github.szymonkoko.spanishplus.data.audio

import android.speech.SpeechRecognizer
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RecognitionFailureTest {
    @Test
    fun `the learner is told what they can do about an error`() = mapOf(
        SpeechRecognizer.ERROR_NO_MATCH to RecognitionFailure.NOTHING_HEARD,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT to RecognitionFailure.NOTHING_HEARD,
        SpeechRecognizer.ERROR_NETWORK to RecognitionFailure.NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT to RecognitionFailure.NETWORK,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to RecognitionFailure.LANGUAGE_NOT_INSTALLED,
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED to RecognitionFailure.LANGUAGE_NOT_INSTALLED,
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to RecognitionFailure.NO_PERMISSION,
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY to RecognitionFailure.OTHER,
        9999 to RecognitionFailure.OTHER,
    ).forEach { (error, expected) -> assertEquals("error $error", expected, recognitionFailure(error)) }

    @Test
    fun `a service that throws is a failure and not a crash`() = runTest {
        listOf(SecurityException(), IllegalStateException(), UnsupportedOperationException()).forEach { error ->
            assertEquals("fallback", unlessServiceThrows("fallback") { throw error })
        }
        assertEquals("result", unlessServiceThrows("fallback") { "result" })
    }

    @Test
    fun `stopping the microphone is not a failure`() {
        assertThrows(CancellationException::class.java) {
            runTest { unlessServiceThrows("fallback") { throw CancellationException() } }
        }
    }
}
