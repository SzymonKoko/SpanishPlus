package io.github.szymonkoko.spanishplus.ui.learn

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold

@Composable
fun LearnScreen() {
    ScreenScaffold(titleRes = R.string.learn_title) {
        Text(stringResource(R.string.learn_placeholder), style = MaterialTheme.typography.bodyLarge)
    }
}
