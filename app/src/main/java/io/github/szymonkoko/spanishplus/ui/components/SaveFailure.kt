package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.szymonkoko.spanishplus.R
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One failed save. Compared by identity, so that the same failure after a retry counts as a new one. */
class SaveFailure

/** Runs the writes of one view model, so that a full disk leads to a message and not to a crash. */
class LearnerDataSaver {
    private val _failure = MutableStateFlow<SaveFailure?>(null)

    /** Set after a failed save until the next one starts or [clearFailure] is called. */
    val failure: StateFlow<SaveFailure?> = _failure.asStateFlow()

    /** Returns whether [write] succeeded. Only storage errors are handled; any other exception is a bug. */
    suspend fun save(write: suspend () -> Unit): Boolean {
        clearFailure()
        return try {
            write()
            true
        } catch (_: IOException) {
            _failure.value = SaveFailure()
            false
        }
    }

    fun clearFailure() {
        _failure.value = null
    }
}

/** Shows nothing without a [failure]. Screen readers announce each new one. */
@Composable
fun SaveFailureMessage(
    failure: SaveFailure?,
    modifier: Modifier = Modifier,
    @StringRes textRes: Int = R.string.save_failed,
) {
    if (failure == null) return
    key(failure) {
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
