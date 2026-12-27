package io.github.szymonkoko.spanishplus.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.AudioClip
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle

@Composable
fun SettingsRoute(repository: UserPreferencesRepository, contentRepository: ContentRepository) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(repository))
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()
    val clips by produceState(emptyList<AudioClip>()) { value = contentRepository.catalog().audioClips }
    SettingsScreen(
        preferences = preferences,
        saveFailure = saveFailure,
        onDailyGoalSelected = viewModel::onDailyGoalSelected,
        onShowsMotivationChange = viewModel::onShowsMotivationChange,
        clips = clips,
    )
}

@Composable
fun SettingsScreen(
    /** Null until they are read. */
    preferences: UserPreferences?,
    saveFailure: SaveFailure?,
    onDailyGoalSelected: (Int) -> Unit,
    onShowsMotivationChange: (Boolean) -> Unit,
    clips: List<AudioClip>,
) {
    ScreenScaffold(titleRes = R.string.settings_title, saveFailure = saveFailure) {
        SectionTitle(R.string.settings_daily_goal)
        Text(stringResource(R.string.settings_daily_goal_rule), style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.selectableGroup()) {
            UserPreferences.DAILY_GOAL_OPTIONS.forEach { minutes ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = minutes == preferences?.dailyGoalMinutes,
                            onClick = { onDailyGoalSelected(minutes) },
                            role = Role.RadioButton,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = minutes == preferences?.dailyGoalMinutes, onClick = null)
                    Text(
                        text = stringResource(R.string.settings_daily_goal_minutes, minutes),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            }
        }
        SectionTitle(R.string.settings_motivation)
        if (preferences != null) MotivationSwitch(preferences.showsMotivation, onShowsMotivationChange)
        AudioSettings(clips)
    }
}

/** The whole row is the switch, so the text is also its label for screen readers. */
@Composable
private fun MotivationSwitch(shown: Boolean, onChange: (Boolean) -> Unit) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .toggleable(value = shown, onValueChange = onChange, role = Role.Switch),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Body(stringResource(R.string.settings_motivation_show))
        Text(stringResource(R.string.settings_motivation_note), style = MaterialTheme.typography.bodyMedium)
    }
    Switch(checked = shown, onCheckedChange = null)
}
