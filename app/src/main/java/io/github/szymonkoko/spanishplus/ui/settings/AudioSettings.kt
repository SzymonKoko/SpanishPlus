package io.github.szymonkoko.spanishplus.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.DeviceVoice
import io.github.szymonkoko.spanishplus.domain.content.AudioClip
import io.github.szymonkoko.spanishplus.domain.content.AudioOrigin
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** Says who speaks in the lessons, with the credits that licenses ask for, and what the phone's own voice can do. */
@Composable
fun AudioSettings(clips: List<AudioClip>) {
    val player = LocalSpeechPlayer.current
    val voice by player.deviceVoice.collectAsStateWithLifecycle()
    // The learner may come back after installing a voice.
    LifecycleResumeEffect(player) {
        player.checkDeviceVoice()
        onPauseOrDispose {}
    }

    SectionTitle(R.string.settings_audio, Modifier.padding(top = Spacing.sm))
    val credits = remember(clips) { clips.distinctBy { Triple(it.origin, it.attribution, it.license) } }
    credits.forEach { clip ->
        AppCard {
            Body(
                stringResource(
                    when (clip.origin) {
                        AudioOrigin.HUMAN_RECORDING -> R.string.settings_audio_human
                        AudioOrigin.SYNTHETIC -> R.string.settings_audio_synthetic
                    },
                ),
            )
            Note(stringResource(R.string.settings_audio_credit, clip.attribution, clip.license))
        }
    }

    SectionTitle(R.string.settings_voice, Modifier.padding(top = Spacing.sm))
    AppCard {
        Body(
            stringResource(
                when (voice) {
                    DeviceVoice.NOT_CHECKED, DeviceVoice.CHECKING -> R.string.settings_voice_checking
                    DeviceVoice.READY -> R.string.settings_voice_ready
                    DeviceVoice.NEEDS_NETWORK -> R.string.settings_voice_network
                    DeviceVoice.NOT_INSTALLED -> R.string.settings_voice_missing
                    DeviceVoice.NO_ENGINE -> R.string.settings_voice_no_engine
                },
            ),
        )
        if (voice == DeviceVoice.NEEDS_NETWORK || voice == DeviceVoice.NOT_INSTALLED) InstallVoiceButton()
    }
}

/** The speech engine shows its own screen, which needs a connection for the download. */
@Composable
private fun InstallVoiceButton() {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    if (failed) {
        Body(stringResource(R.string.settings_voice_install_failed))
        return
    }
    SecondaryButton(stringResource(R.string.settings_voice_install), {
        try {
            context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (_: ActivityNotFoundException) {
            failed = true
        }
    })
}
