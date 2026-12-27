package io.github.szymonkoko.spanishplus.ui.components

import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnerDataSaverTest {
    private val saver = LearnerDataSaver()

    @Test
    fun `each failed save is a new failure, and a successful one clears it`() = runTest {
        assertFalse(saver.save { throw IOException() })
        val first = saver.failure.value
        assertNotNull(first)
        assertFalse(saver.save { throw IOException() })
        assertNotSame(first, saver.failure.value)

        assertTrue(saver.save {})
        assertNull(saver.failure.value)
    }

    @Test
    fun `other exceptions are not handled`() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { saver.save { throw IllegalStateException() } }
        }
        assertNull(saver.failure.value)
    }
}
