package io.github.szymonkoko.spanishplus.ui.speaking

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionSupport
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.ScreenWithActions
import io.github.szymonkoko.spanishplus.ui.components.spanish

/** Whether the learner refused the microphone, and whether Android will still ask them. */
enum class MicrophoneDenial { NONE, DENIED, BLOCKED }

@Composable
fun SpeakingRoute(
    lessonId: String,
    contentRepository: ContentRepository,
    lessonProgressRepository: LessonProgressRepository,
    recognition: SpeechRecognition,
    onClose: () -> Unit,
) {
    val viewModel: SpeakingViewModel = viewModel(
        factory = SpeakingViewModel.factory(lessonId, contentRepository, lessonProgressRepository, recognition),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val player = LocalSpeechPlayer.current
    val activity = checkNotNull(LocalActivity.current)
    var denial by rememberSaveable { mutableStateOf(MicrophoneDenial.NONE) }

    fun listen() {
        denial = MicrophoneDenial.NONE
        // The microphone would hear the model.
        player.stop()
        viewModel.onListen()
    }
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) return@rememberLauncherForActivityResult listen()
        denial = when {
            activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) -> MicrophoneDenial.DENIED
            // Android does not tell a permanent refusal from a closed dialog, so the screen offers both ways on.
            else -> MicrophoneDenial.BLOCKED
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.checkSupport()
        // The learner may come back from the settings.
        if (activity.mayRecord()) denial = MicrophoneDenial.NONE
        onPauseOrDispose {}
    }
    LifecycleStartEffect(Unit) { onStopOrDispose { viewModel.onStopListening() } }

    SpeakingScreen(
        state = state,
        denial = denial,
        onListen = {
            if (activity.mayRecord()) listen() else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        },
        onStopListening = viewModel::onStopListening,
        onOpenSettings = activity::openAppSettings,
        onNext = viewModel::onNext,
        onClose = onClose,
    )
}

private fun Activity.mayRecord() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private fun Activity.openAppSettings() = try {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
} catch (_: ActivityNotFoundException) {
    // Some devices have no such screen. The practice works without the microphone.
}

@Composable
fun SpeakingScreen(
    state: SpeakingUiState,
    denial: MicrophoneDenial,
    onListen: () -> Unit,
    onStopListening: () -> Unit,
    onOpenSettings: () -> Unit,
    onNext: (Int) -> Unit,
    onClose: () -> Unit,
) = when (state) {
    SpeakingUiState.Loading -> LoadingText(Modifier.padding(24.dp))
    SpeakingUiState.Empty -> SpeakingMessage(R.string.speaking_title, R.string.speaking_empty, onClose)
    SpeakingUiState.Finished ->
        SpeakingMessage(R.string.speaking_finished_title, R.string.speaking_finished, onClose)
    is SpeakingUiState.Prompt -> key(state.position) {
        SpeakingPrompt(state, denial, onListen, onStopListening, onOpenSettings, onNext, onClose)
    }
}

@Composable
private fun SpeakingMessage(@StringRes titleRes: Int, @StringRes textRes: Int, onClose: () -> Unit) =
    ScreenWithActions(
        actions = { Button(onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.speaking_close)) } },
    ) {
        Heading(stringResource(titleRes))
        Body(stringResource(textRes))
    }

@Composable
private fun SpeakingPrompt(
    state: SpeakingUiState.Prompt,
    denial: MicrophoneDenial,
    onListen: () -> Unit,
    onStopListening: () -> Unit,
    onOpenSettings: () -> Unit,
    onNext: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    ScreenWithActions(
        actions = {
            if (revealed) {
                Button({ onNext(state.position) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.lesson_next))
                }
            } else {
                Button({ revealed = true }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.speaking_show_model))
                }
            }
            TextButton(onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.speaking_close)) }
        },
    ) {
        Text(
            text = stringResource(R.string.speaking_step, state.position + 1, state.total),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text = stringResource(R.string.speaking_instruction),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(state.item.pl, style = MaterialTheme.typography.headlineSmall)
        if (revealed) {
            Text(spanish(state.item.es, state.spanishLocale), style = MaterialTheme.typography.headlineSmall)
            PlayButtons(listOf(state.item.utterance), spokenLabel = state.item.es)
            Body(stringResource(R.string.speaking_compare))
        }
        Microphone(state, denial, onListen, onStopListening, onOpenSettings)
    }
}

/** Says what the phone can do before the learner turns the microphone on. */
@Composable
private fun Microphone(
    state: SpeakingUiState.Prompt,
    denial: MicrophoneDenial,
    onListen: () -> Unit,
    onStopListening: () -> Unit,
    onOpenSettings: () -> Unit,
) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.speaking_microphone_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(
                when (state.support) {
                    null -> R.string.speaking_support_checking
                    RecognitionSupport.ON_DEVICE -> R.string.speaking_support_on_device
                    RecognitionSupport.MAY_NEED_NETWORK -> R.string.speaking_support_network
                    RecognitionSupport.UNAVAILABLE -> R.string.speaking_support_unavailable
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.support == null || state.support == RecognitionSupport.UNAVAILABLE) return@Column

        if (state.attempt == Attempt.Listening) {
            OutlinedButton(onStopListening) { Text(stringResource(R.string.speaking_stop_listening)) }
        } else {
            OutlinedButton(onListen) {
                Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.speaking_listen))
            }
        }
        Column(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { AttemptResult(state.attempt, state.spanishLocale) }
        when (denial) {
            MicrophoneDenial.NONE -> Unit
            MicrophoneDenial.DENIED -> Body(stringResource(R.string.speaking_denied))
            MicrophoneDenial.BLOCKED -> {
                Body(stringResource(R.string.speaking_blocked))
                TextButton(onOpenSettings) { Text(stringResource(R.string.speaking_open_settings)) }
            }
        }
    }
}

@Composable
private fun AttemptResult(attempt: Attempt, spanishLocale: String) = when (attempt) {
    Attempt.None -> Unit
    Attempt.Listening -> Body(stringResource(R.string.speaking_listening))
    is Attempt.Heard -> {
        val label = stringResource(R.string.speaking_heard)
        Text(
            text = buildAnnotatedString {
                append("$label ")
                append(spanish(attempt.text, spanishLocale))
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Body(
            stringResource(
                if (attempt.understood) R.string.speaking_understood else R.string.speaking_heard_differently,
            ),
        )
    }
    is Attempt.Failed -> Body(
        stringResource(
            when (attempt.reason) {
                RecognitionFailure.NOTHING_HEARD -> R.string.speaking_failed_nothing
                RecognitionFailure.NETWORK -> R.string.speaking_failed_network
                RecognitionFailure.LANGUAGE_NOT_INSTALLED -> R.string.speaking_failed_language
                RecognitionFailure.NO_PERMISSION -> R.string.speaking_denied
                RecognitionFailure.OTHER -> R.string.speaking_failed_other
            },
        ),
    )
}
