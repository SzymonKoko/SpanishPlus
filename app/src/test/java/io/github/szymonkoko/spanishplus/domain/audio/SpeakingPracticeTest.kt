package io.github.szymonkoko.spanishplus.domain.audio

import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingPracticeTest {
    @Test
    fun `every lesson has something complete to say once it was shown`() {
        bundledCatalog.lessons.forEach { lesson ->
            val items = speakingItems(bundledCatalog, lesson, lesson.newItems.toSet())
            assertTrue(lesson.id, items.size in 3..8)
            assertTrue(lesson.id, items.none { "…" in it.es })
            assertEquals(lesson.id, items.distinct(), items)
        }
    }

    @Test
    fun `material that was not shown yet is left out`() {
        val greetings = lesson("introductions-greetings")
        assertTrue(speakingItems(bundledCatalog, greetings, emptySet()).isEmpty())
        assertEquals(
            listOf("phrase.hola"),
            speakingItems(bundledCatalog, greetings, setOf("phrase.hola", "phrase.me-llamo")).map { it.id },
        )
    }

    @Test
    fun `spelling chosen by the service does not matter`() {
        assertTrue(wasUnderstood("¿Cómo te llamas?", listOf("cómo te llamas")))
        assertTrue(wasUnderstood("¿Cómo te llamas?", listOf("como te llamas")))
        assertTrue(wasUnderstood("El libro está en la mesa.", listOf("el libro esta en la mesa")))
    }

    @Test
    fun `any of the alternatives may match`() {
        assertTrue(wasUnderstood("Buenos días", listOf("buenos tías", "Buenos días")))
        assertFalse(wasUnderstood("Buenos días", listOf("buenas tardes", "buenas noches")))
        assertFalse(wasUnderstood("Buenos días", emptyList()))
    }

    @Test
    fun `numbers written as digits are the same words`() {
        assertTrue(wasUnderstood("Mi hermano tiene dieciséis años.", listOf("mi hermano tiene 16 años")))
        assertFalse(wasUnderstood("Mi hermano tiene dieciséis años.", listOf("mi hermano tiene 17 años")))
        assertFalse(wasUnderstood("Tengo veinte euros.", listOf("tengo 200 euros")))
    }
}
