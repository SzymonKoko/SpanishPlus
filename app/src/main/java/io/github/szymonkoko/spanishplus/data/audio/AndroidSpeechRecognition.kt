package io.github.szymonkoko.spanishplus.data.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionSupport as AndroidRecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionResult
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionSupport
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Uses the recognition service of the phone. Android requires the main thread for all calls to it. */
class AndroidSpeechRecognition(private val context: Context, private val locale: String) : SpeechRecognition {
    private var onDevice = false

    override suspend fun support(): RecognitionSupport = withContext(Dispatchers.Main) {
        onDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && unlessServiceThrows(false) { worksOnDevice() }
        when {
            onDevice -> RecognitionSupport.ON_DEVICE
            SpeechRecognizer.isRecognitionAvailable(context) -> RecognitionSupport.MAY_NEED_NETWORK
            else -> RecognitionSupport.UNAVAILABLE
        }
    }

    /** Older versions cannot say which languages are installed, so the app does not promise anything there. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun worksOnDevice(): Boolean {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return false
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        val installed = CompletableDeferred<Boolean>()
        try {
            recognizer.checkRecognitionSupport(
                intent(),
                context.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(support: AndroidRecognitionSupport) {
                        installed.complete(
                            support.installedOnDeviceLanguages.any { it.equals(locale, ignoreCase = true) },
                        )
                    }

                    override fun onError(error: Int) {
                        installed.complete(false)
                    }
                },
            )
            return withTimeoutOrNull(SUPPORT_TIMEOUT_MS) { installed.await() } ?: false
        } finally {
            recognizer.destroy()
        }
    }

    override suspend fun listen(): RecognitionResult = withContext(Dispatchers.Main) {
        unlessServiceThrows(RecognitionResult.Failed(RecognitionFailure.OTHER)) { recognize() }
    }

    private suspend fun recognize(): RecognitionResult {
        val recognizer = if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        val result = CompletableDeferred<RecognitionResult>()
        try {
            recognizer.setRecognitionListener(Listener(result))
            recognizer.startListening(intent())
            // A broken service may never answer, and the microphone must not stay on.
            return withTimeoutOrNull(LISTEN_TIMEOUT_MS) { result.await() }
                ?: RecognitionResult.Failed(RecognitionFailure.OTHER)
        } finally {
            recognizer.destroy()
        }
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

    private class Listener(private val result: CompletableDeferred<RecognitionResult>) : RecognitionListener {
        override fun onResults(results: Bundle) {
            val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                .filter { it.isNotBlank() }
            result.complete(
                if (heard.isEmpty()) {
                    RecognitionResult.Failed(RecognitionFailure.NOTHING_HEARD)
                } else {
                    RecognitionResult.Heard(heard)
                },
            )
        }

        override fun onError(error: Int) {
            result.complete(RecognitionResult.Failed(recognitionFailure(error)))
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val SUPPORT_TIMEOUT_MS = 3_000L
        const val LISTEN_TIMEOUT_MS = 30_000L
    }
}

/**
 * [fallback] when a call to the service throws instead of reporting an error. Some phones do that, for example
 * with a SecurityException when the service was disabled or does not accept other apps.
 */
internal suspend fun <T> unlessServiceThrows(fallback: T, call: suspend () -> T): T = try {
    call()
} catch (e: CancellationException) {
    throw e
} catch (_: RuntimeException) {
    fallback
}

/** Constants from newer Android versions are compiled in, so they are safe on older ones. */
internal fun recognitionFailure(error: Int): RecognitionFailure = when (error) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> RecognitionFailure.NOTHING_HEARD
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
    SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
    -> RecognitionFailure.NETWORK
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
        RecognitionFailure.LANGUAGE_NOT_INSTALLED
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> RecognitionFailure.NO_PERMISSION
    else -> RecognitionFailure.OTHER
}
