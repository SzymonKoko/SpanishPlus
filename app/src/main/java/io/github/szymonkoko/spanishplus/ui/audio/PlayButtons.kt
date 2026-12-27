package io.github.szymonkoko.spanishplus.ui.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.Playback
import io.github.szymonkoko.spanishplus.domain.audio.SpeechPlayer
import io.github.szymonkoko.spanishplus.domain.audio.Utterance
import io.github.szymonkoko.spanishplus.domain.audio.canPlay

/** Spanish text can appear on any screen, so the player is not passed through every layout. */
val LocalSpeechPlayer = staticCompositionLocalOf<SpeechPlayer> { error("no speech player was provided") }

/**
 * Plays [utterances] at normal or lower speed. Shows nothing when they cannot be heard on this phone, because
 * the text is on the screen anyway. [spokenLabel] names them for a screen reader; without it, the label does
 * not give the text away.
 */
@Composable
fun PlayButtons(utterances: List<Utterance>, spokenLabel: String? = null) {
    val player = LocalSpeechPlayer.current
    val voice by player.deviceVoice.collectAsStateWithLifecycle()
    val playback by player.playback.collectAsStateWithLifecycle()
    val bundled = utterances.all { it.isBundled }

    LaunchedEffect(utterances) { if (!bundled) player.checkDeviceVoice() }
    DisposableEffect(utterances) {
        onDispose { if (player.playback.value.isOf(utterances)) player.stop() }
    }
    if (!voice.canPlay(utterances)) return

    val playing = playback == Playback.Playing(utterances)
    Column {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val label = stringResource(if (playing) R.string.audio_stop else R.string.audio_play)
            FilledTonalButton(
                onClick = { if (playing) player.stop() else player.play(utterances) },
                modifier = Modifier.described(label, spokenLabel),
            ) {
                Icon(
                    painterResource(if (playing) R.drawable.ic_stop else R.drawable.ic_play),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(label)
            }
            val slowLabel = stringResource(R.string.audio_play_slowly)
            TextButton(
                onClick = { player.play(utterances, slow = true) },
                modifier = Modifier.described(slowLabel, spokenLabel),
            ) { Text(slowLabel) }
        }
        if (!bundled) Text(stringResource(R.string.audio_device_voice), style = MaterialTheme.typography.bodySmall)
        if (playback == Playback.Failed(utterances)) {
            Text(
                text = stringResource(R.string.audio_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

private fun Playback.isOf(utterances: List<Utterance>) =
    this == Playback.Playing(utterances) || this == Playback.Failed(utterances)

private fun Modifier.described(label: String, spokenLabel: String?): Modifier =
    if (spokenLabel == null) this else semantics { contentDescription = "$label: $spokenLabel" }
