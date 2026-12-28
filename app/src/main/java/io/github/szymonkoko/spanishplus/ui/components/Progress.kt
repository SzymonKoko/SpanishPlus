package io.github.szymonkoko.spanishplus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.ui.theme.Sizes
import io.github.szymonkoko.spanishplus.ui.theme.extendedColors

private const val ORANGES = 6
private const val SEGMENTS = 8

/** How many segments of all oranges are full. Any progress shows, and the last one waits for the goal. */
internal fun fullSegments(fraction: Float): Int {
    val all = ORANGES * SEGMENTS
    return when {
        fraction <= 0f -> 0
        fraction >= 1f -> all
        else -> (fraction * all).toInt().coerceIn(1, all - 1)
    }
}

/** The daily goal as oranges that fill up one segment at a time. The text next to it says the same, so screen readers skip it. */
@Composable
fun OrangeProgress(fraction: Float, modifier: Modifier = Modifier) {
    val fruit = MaterialTheme.extendedColors.fruit
    val empty = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.fillMaxWidth().height(40.dp)) {
        val gap = 8.dp.toPx()
        val radius = minOf(size.height, (size.width - gap * (ORANGES - 1)) / ORANGES) / 2
        val full = fullSegments(fraction)
        repeat(ORANGES) { index ->
            val center = Offset(radius + index * (2 * radius + gap), size.height / 2)
            drawOrange(center, radius, (full - index * SEGMENTS).coerceIn(0, SEGMENTS), fruit, empty)
        }
    }
}

private fun DrawScope.drawOrange(center: Offset, radius: Float, segments: Int, fruit: Color, empty: Color) {
    val rim = 2.dp.toPx()
    drawCircle(if (segments == 0) empty else fruit, radius - rim / 2, center, style = Stroke(rim))
    val inner = radius - 2.2f * rim
    val step = 360f / SEGMENTS
    repeat(segments) { segment ->
        drawArc(
            color = fruit,
            startAngle = -90f + segment * step + 4f,
            sweepAngle = step - 8f,
            useCenter = true,
            topLeft = Offset(center.x - inner, center.y - inner),
            size = Size(2 * inner, 2 * inner),
        )
    }
}

/**
 * A part of a whole: a session or the longest day. The text next to it says the same, so screen readers skip the bar.
 * Any progress shows: the filled part is at least as wide as the bar is high.
 */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val fruit = MaterialTheme.extendedColors.fruit
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier.fillMaxWidth().height(Sizes.progressBar)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = round)
        if (fraction > 0f) {
            val width = (size.width * fraction.coerceAtMost(1f)).coerceAtLeast(size.height)
            drawRoundRect(fruit, size = Size(width, size.height), cornerRadius = round)
        }
    }
}
