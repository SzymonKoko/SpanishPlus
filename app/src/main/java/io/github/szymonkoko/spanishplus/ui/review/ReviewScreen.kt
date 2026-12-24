package io.github.szymonkoko.spanishplus.ui.review

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold

@Composable
fun ReviewScreen() {
    ScreenScaffold(titleRes = R.string.review_title) {
        Text(stringResource(R.string.review_placeholder), style = MaterialTheme.typography.bodyLarge)
    }
}
