package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** From here on, text needs the room that decoration and columns take. */
private const val LARGE_FONT = 1.3f

@Composable
@ReadOnlyComposable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT

/** Whether decoration fits without pushing the text or the actions away. */
@Composable
@ReadOnlyComposable
fun hasRoomForArt(): Boolean =
    !isLargeFont() && LocalConfiguration.current.run { screenWidthDp >= 340 && screenHeightDp >= 600 }

/** A decorative picture above the text that says the same. See docs/ASSETS.md. */
@Composable
fun ColumnScope.Illustration(@DrawableRes imageRes: Int) {
    if (!hasRoomForArt()) return
    Image(
        painter = painterResource(imageRes),
        contentDescription = null,
        modifier = Modifier.align(Alignment.CenterHorizontally).size(width = 240.dp, height = 160.dp),
    )
}
