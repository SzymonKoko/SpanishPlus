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

    @Test
    fun `numbers up to 1000 are known as digits`() {
        for ((digits, words) in mapOf(
            "0" to "cero", "1" to "uno", "20" to "veinte", "21" to "veintiuno", "22" to "veintidós",
            "26" to "veintiséis", "30" to "treinta", "31" to "treinta y uno", "45" to "cuarenta y cinco",
            "67" to "sesenta y siete", "76" to "setenta y seis", "99" to "noventa y nueve", "100" to "cien",
            "101" to "ciento uno", "116" to "ciento dieciséis", "200" to "doscientos",
            "235" to "doscientos treinta y cinco", "300" to "trescientos", "404" to "cuatrocientos cuatro",
            "500" to "quinientos", "621" to "seiscientos veintiuno", "700" to "setecientos",
            "850" to "ochocientos cincuenta", "999" to "novecientos noventa y nueve", "1000" to "mil",
            "1.000" to "mil",
        )) {
            assertTrue(digits, wasUnderstood(words, listOf(digits)))
        }
        assertFalse(wasUnderstood("sesenta y siete", listOf("77")))
        assertFalse(wasUnderstood("cien", listOf("101")))
        assertFalse(wasUnderstood("setecientos", listOf("600")))
        assertFalse(wasUnderstood("mil", listOf("1001")))
        assertFalse(wasUnderstood("mil", listOf("100")))
    }

    @Test
    fun `a number that ends in one fits its noun`() {
        assertTrue(wasUnderstood("Luis tiene veintiún años.", listOf("Luis tiene 21 años")))
        assertTrue(wasUnderstood("Enero tiene treinta y un días.", listOf("enero tiene 31 días")))
        assertTrue(wasUnderstood("Treinta y una páginas.", listOf("31 páginas")))
        assertTrue(wasUnderstood("Quiero un café, por favor.", listOf("quiero 1 café por favor")))
    }

    @Test
    fun `hundreds fit their noun`() {
        assertTrue(wasUnderstood("En la biblioteca hay trescientas sillas.", listOf("en la biblioteca hay 300 sillas")))
        assertTrue(wasUnderstood("Una silla cuesta doscientos euros.", listOf("1 silla cuesta 200 euros")))
        assertTrue(wasUnderstood("Ciento una páginas.", listOf("101 páginas")))
    }

    @Test
    fun `each number in a sentence has its own form`() {
        assertTrue(
            wasUnderstood("Hay doscientos euros y trescientas sillas.", listOf("hay 200 euros y 300 sillas")),
        )
        assertTrue(wasUnderstood("Necesito una cuchara y un tenedor.", listOf("necesito 1 cuchara y 1 tenedor")))
        assertTrue(wasUnderstood("Doscientas una páginas y veintiún libros.", listOf("201 páginas y 21 libros")))
        assertFalse(wasUnderstood("Hay doscientos euros y trescientas sillas.", listOf("hay 300 euros y 200 sillas")))
        assertFalse(wasUnderstood("Hay doscientos euros.", listOf("hay 200 euros y 300 sillas")))
    }

    @Test
    fun `prices with a euro sign are the same words`() {
        assertTrue(wasUnderstood("El móvil cuesta doscientos euros.", listOf("el móvil cuesta 200 €")))
        assertTrue(wasUnderstood("El ordenador nuevo cuesta mil euros.", listOf("el ordenador nuevo cuesta 1.000€")))
        assertFalse(wasUnderstood("El móvil cuesta doscientos euros.", listOf("el móvil cuesta 300 €")))
    }

    @Test
    fun `times written as digits are the same words`() {
        assertTrue(wasUnderstood("Son las siete y media.", listOf("son las 7:30")))
        assertTrue(wasUnderstood("Las siete y cuarto", listOf("las 7:15")))
        assertTrue(wasUnderstood("Las ocho menos cuarto", listOf("las 7:45")))
        assertTrue(wasUnderstood("La película empieza a las ocho.", listOf("la película empieza a las 20:00")))
        assertTrue(wasUnderstood("Es la una menos diez.", listOf("es la 12:50")))
        assertTrue(wasUnderstood("Son las doce menos diez.", listOf("son las 23:50")))
        assertTrue(wasUnderstood("Son las doce y cuarto.", listOf("son las 0:15")))
        assertFalse(wasUnderstood("Son las siete y media.", listOf("son las 8:30")))
        // These are not times.
        assertFalse(wasUnderstood("Son las doce.", listOf("son las 24:00")))
        assertFalse(wasUnderstood("Son las tres y media.", listOf("son las 99:30")))
    }
}
