package io.github.szymonkoko.spanishplus.data.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.content.ContextCompat
import io.github.szymonkoko.spanishplus.domain.audio.DeviceVoice
import io.github.szymonkoko.spanishplus.domain.audio.Playback
import io.github.szymonkoko.spanishplus.domain.audio.SpeechPlayer
import io.github.szymonkoko.spanishplus.domain.audio.Utterance
import io.github.szymonkoko.spanishplus.domain.audio.VoiceInfo
import io.github.szymonkoko.spanishplus.domain.audio.deviceVoiceFor
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lives as long as the app and plays one thing at a time. Every way of stopping cancels [job], which frees
 * the player and the audio focus. Call it from the main thread, like [scope], which must use that thread.
 */
class AndroidSpeechPlayer(
    private val context: Context,
    private val contentRepository: ContentRepository,
    private val scope: CoroutineScope,
) : SpeechPlayer {
    private val _playback = MutableStateFlow<Playback>(Playback.Idle)
    override val playback: StateFlow<Playback> = _playback.asStateFlow()

    private val _deviceVoice = MutableStateFlow(DeviceVoice.NOT_CHECKED)
    override val deviceVoice: StateFlow<DeviceVoice> = _deviceVoice.asStateFlow()

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(ATTRIBUTES)
        // A short notification only lowers the volume. After anything longer the learner plays it again:
        // resuming in the middle of a word would not help to understand it.
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop()
        }
        .build()

    /** Unplugged headphones must not make the phone speak out loud. */
    private val headphonesUnplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = stop()
    }

    private var job: Job? = null
    private var engine: TextToSpeech? = null
    private var voice: Voice? = null

    override fun play(utterances: List<Utterance>, slow: Boolean) {
        val previous = job
        job = scope.launch {
            previous?.cancelAndJoin()
            _playback.value = Playback.Playing(utterances)
            var result: Playback = Playback.Idle
            try {
                playWithFocus(utterances, slow)
            } catch (_: IOException) {
                result = Playback.Failed(utterances)
            } finally {
                _playback.value = result
            }
        }
    }

    override fun stop() {
        job?.cancel()
        if (_playback.value is Playback.Failed) _playback.value = Playback.Idle
    }

    private suspend fun playWithFocus(utterances: List<Utterance>, slow: Boolean) {
        val catalog = contentRepository.catalog()
        if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            throw IOException("another app does not give up the audio")
        }
        ContextCompat.registerReceiver(
            context,
            headphonesUnplugged,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        try {
            utterances.forEach { utterance ->
                when (val audio = utterance.audio) {
                    is AudioReference.Bundled -> {
                        val clip = catalog.audioClip(audio.clipId) ?: throw IOException("no clip ${audio.clipId}")
                        playFile(clip.file, slow)
                    }
                    AudioReference.Unavailable -> speak(utterance.text, slow)
                }
            }
        } finally {
            context.unregisterReceiver(headphonesUnplugged)
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
    }

    private suspend fun playFile(file: String, slow: Boolean) {
        val player = MediaPlayer()
        try {
            val prepared = CompletableDeferred<Unit>()
            val completed = CompletableDeferred<Unit>()
            player.setOnPreparedListener { prepared.complete(Unit) }
            player.setOnCompletionListener { completed.complete(Unit) }
            player.setOnErrorListener { _, what, extra ->
                val error = IOException("cannot play $file: $what, $extra")
                prepared.completeExceptionally(error)
                completed.completeExceptionally(error)
                true
            }
            player.setAudioAttributes(ATTRIBUTES)
            context.assets.openFd(file).use(player::setDataSource)
            player.prepareAsync()
            prepared.await()
            if (slow) player.playbackParams = player.playbackParams.setSpeed(SLOW)
            player.start()
            completed.await()
        } finally {
            player.release()
        }
    }

    private suspend fun speak(text: String, slow: Boolean) {
        val engine = engine
        if (engine == null || voice == null) throw IOException("no Spanish voice")
        val done = CompletableDeferred<Unit>()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit

            override fun onDone(utteranceId: String) {
                done.complete(Unit)
            }

            @Deprecated("Required by the base class")
            override fun onError(utteranceId: String) {
                done.completeExceptionally(IOException("the speech engine failed"))
            }

            override fun onError(utteranceId: String, errorCode: Int) {
                done.completeExceptionally(IOException("the speech engine failed: $errorCode"))
            }
        })
        engine.voice = voice
        engine.setSpeechRate(if (slow) SLOW else 1f)
        try {
            // The ellipsis marks a slot in a phrase. A comma makes a short pause there.
            val status = engine.speak(text.replace("…", ","), TextToSpeech.QUEUE_FLUSH, null, "utterance")
            if (status != TextToSpeech.SUCCESS) throw IOException("the speech engine refused the text")
            done.await()
        } finally {
            engine.stop()
        }
    }

    override fun checkDeviceVoice() {
        if (_deviceVoice.value == DeviceVoice.CHECKING || _deviceVoice.value == DeviceVoice.READY) return
        _deviceVoice.value = DeviceVoice.CHECKING
        scope.launch { _deviceVoice.value = findVoice() }
    }

    private suspend fun findVoice(): DeviceVoice {
        val locale = contentRepository.catalog().spanishLocale
        val engine = engine ?: connect() ?: return DeviceVoice.NO_ENGINE
        this.engine = engine
        // Null when the engine is broken or was just updated.
        val voices = withContext(Dispatchers.IO) { engine.voices }.orEmpty().associateWith { it.info() }
        val state = deviceVoiceFor(locale, voices.values.toList())
        if (state == DeviceVoice.READY) {
            voice = voices.filterValues { deviceVoiceFor(locale, listOf(it)) == DeviceVoice.READY }.keys
                .maxWith(compareBy({ it.quality }, { it.name }))
            engine.setAudioAttributes(ATTRIBUTES)
        }
        return state
    }

    /** Null when there is no engine or it does not start. */
    private suspend fun connect(): TextToSpeech? {
        val status = CompletableDeferred<Int>()
        val engine = TextToSpeech(context) { status.complete(it) }
        if (withTimeoutOrNull(CONNECT_TIMEOUT_MS) { status.await() } == TextToSpeech.SUCCESS) return engine
        engine.shutdown()
        return null
    }

    private fun Voice.info() = VoiceInfo(
        languageTag = locale.toLanguageTag(),
        needsNetwork = isNetworkConnectionRequired,
        installed = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features.orEmpty(),
    )

    private companion object {
        const val SLOW = 0.7f
        const val CONNECT_TIMEOUT_MS = 10_000L
        val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }
}
