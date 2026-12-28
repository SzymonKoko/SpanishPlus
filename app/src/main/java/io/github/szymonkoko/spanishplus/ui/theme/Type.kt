package io.github.szymonkoko.spanishplus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp

private fun style(size: Int, lineHeight: Int, weight: FontWeight, lineBreak: LineBreak = LineBreak.Paragraph) =
    TextStyle(
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        fontWeight = weight,
        // Material spaces small text out, which makes long Polish words fall apart.
        letterSpacing = 0.sp,
        lineBreak = lineBreak,
    )

/**
 * The font of the phone: it has all Polish and Spanish letters, needs no file, and follows the learner's own
 * choice. The hierarchy comes from size and weight.
 */
internal val AppTypography = Typography(
    displaySmall = style(34, 40, FontWeight.Bold, LineBreak.Heading),
    /** The title of a screen, and a new Spanish word. */
    headlineMedium = style(28, 34, FontWeight.Bold, LineBreak.Heading),
    /** What the learner translates or answers, and the number in the goal card. */
    headlineSmall = style(24, 31, FontWeight.Medium, LineBreak.Heading),
    titleLarge = style(21, 28, FontWeight.SemiBold, LineBreak.Heading),
    /** The title of a section or a card. */
    titleMedium = style(17, 24, FontWeight.SemiBold, LineBreak.Heading),
    titleSmall = style(15, 21, FontWeight.SemiBold, LineBreak.Heading),
    bodyLarge = style(17, 25, FontWeight.Normal),
    /** Notes and explanations next to the main text. */
    bodyMedium = style(15, 21, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    /** Buttons. */
    labelLarge = style(16, 22, FontWeight.SemiBold, LineBreak.Heading),
    labelMedium = style(13, 18, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium),
)
