package io.github.szymonkoko.spanishplus.domain.audio

import kotlinx.coroutines.flow.StateFlow

/** Plays bundled clips, and reads text without a clip with the phone's own voice when it has a suitable one. */
interface SpeechPlayer {
    val playback: StateFlow<Playback>
    val deviceVoice: StateFlow<DeviceVoice>

    /** Looks for a Spanish voice in the background. Can be repeated, because the learner may install one. */
    fun checkDeviceVoice()

    /** Replaces whatever is playing. */
    fun play(utterances: List<Utterance>, slow: Boolean = false)

    fun stop()
}

sealed interface Playback {
    data object Idle : Playback

    data class Playing(val utterances: List<Utterance>) : Playback

    /** Nothing could be heard, for example during a phone call. */
    data class Failed(val utterances: List<Utterance>) : Playback
}

/** Whether the phone can read Spanish from Spain aloud. Only [READY] is used, and never for lesson content that has a clip. */
enum class DeviceVoice {
    NOT_CHECKED,
    CHECKING,
    READY,

    /** There is a voice, but it sends the text to a server. */
    NEEDS_NETWORK,

    /** The speech engine works, but it has no installed voice for the language. */
    NOT_INSTALLED,

    /** The phone has no working speech engine. */
    NO_ENGINE,
}

/** A voice as the phone describes it. */
data class VoiceInfo(val languageTag: String, val needsNetwork: Boolean, val installed: Boolean)

/** Another regional variety would teach a different pronunciation, so only the exact language and region count. */
fun deviceVoiceFor(locale: String, voices: List<VoiceInfo>): DeviceVoice {
    val matching = voices.filter { it.languageTag.equals(locale, ignoreCase = true) && it.installed }
    return when {
        matching.any { !it.needsNetwork } -> DeviceVoice.READY
        matching.isNotEmpty() -> DeviceVoice.NEEDS_NETWORK
        else -> DeviceVoice.NOT_INSTALLED
    }
}

fun DeviceVoice.canPlay(utterances: List<Utterance>): Boolean =
    utterances.isNotEmpty() && (this == DeviceVoice.READY || utterances.all { it.isBundled })
