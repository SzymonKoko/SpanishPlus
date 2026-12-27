package io.github.szymonkoko.spanishplus.domain.audio

/** Turns speech into text with whatever the phone offers. The app has no recognition of its own. */
interface SpeechRecognition {
    suspend fun support(): RecognitionSupport

    /** Listens until the learner stops speaking. Cancelling it turns the microphone off. */
    suspend fun listen(): RecognitionResult
}

enum class RecognitionSupport {
    /** Spanish is installed on the phone, so nothing leaves it. */
    ON_DEVICE,

    /** A service exists, but it may need a connection or a language pack, and may send the voice to its provider. */
    MAY_NEED_NETWORK,
    UNAVAILABLE,
}

sealed interface RecognitionResult {
    /** What the service understood, the most likely first. */
    data class Heard(val alternatives: List<String>) : RecognitionResult

    data class Failed(val reason: RecognitionFailure) : RecognitionResult
}

enum class RecognitionFailure { NOTHING_HEARD, NETWORK, LANGUAGE_NOT_INSTALLED, NO_PERMISSION, OTHER }
