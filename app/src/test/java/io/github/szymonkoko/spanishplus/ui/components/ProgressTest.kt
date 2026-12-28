package io.github.szymonkoko.spanishplus.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTest {
    @Test
    fun `the first step shows and the last segment waits for the goal`() {
        assertEquals(0, fullSegments(0f))
        assertEquals(1, fullSegments(0.001f))
        assertEquals(24, fullSegments(0.5f))
        assertEquals(47, fullSegments(0.999f))
        assertEquals(48, fullSegments(1f))
        assertEquals(48, fullSegments(2.5f))
    }
}
