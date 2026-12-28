package io.github.szymonkoko.spanishplus.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Every distance on a screen is one of these. */
object Spacing {
    /** Between lines that belong together. */
    val xs = 4.dp
    /** Between tiles, buttons, and rows. */
    val sm = 8.dp
    val md = 12.dp
    /** Between the parts of a screen, and inside a card. */
    val lg = 16.dp
    /** Before a new section. */
    val xl = 24.dp
    /** From the content to the edge of the screen. */
    val screen = 20.dp
}

object Sizes {
    /** The smallest thing that can be touched. */
    val touchTarget = 48.dp
    val button = 52.dp
    val badge = 40.dp
    val badgeIcon = 20.dp
    val buttonIcon = 18.dp
    val icon = 24.dp
    val progressBar = 12.dp
    val border = 1.5.dp
}

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    /** Text fields. */
    small = RoundedCornerShape(16.dp),
    /** Tiles with words, and answers to choose from. */
    medium = RoundedCornerShape(20.dp),
    /** Cards. */
    large = RoundedCornerShape(24.dp),
    /** The goal card, buttons, and dialogs. Not a full pill, because a label can take two lines. */
    extraLarge = RoundedCornerShape(26.dp),
)
