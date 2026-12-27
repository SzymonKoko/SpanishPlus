package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Validates the JSON files that ship with the app. A failure message lists every content problem. */
class BundledCatalogTest {
    private val assets = File("src/main/assets")
    private val catalog: ContentCatalog = ContentLoader { File(assets, it).inputStream() }.load()

    @Test
    fun `every file in the content directory is listed in the manifest`() {
        val manifest = File(assets, "content/$MANIFEST_NAME").readText()
        File(assets, "content").listFiles().orEmpty()
            .filter { it.extension == "json" && it.name != MANIFEST_NAME }
            .forEach { assertTrue("${it.name} is not in the manifest", "\"${it.name}\"" in manifest) }
    }

    @Test
    fun `the starter pack covers the planned topics`() {
        val expected = setOf("introductions", "numbers", "verbs", "food", "objects", "questions")
        assertEquals(expected, catalog.topics.map { it.id }.toSet())
        assertEquals(expected, catalog.lessons.flatMap { it.topics }.toSet())
        assertEquals(expected, catalog.vocabulary.flatMap { it.topics }.toSet())
    }

    @Test
    fun `every exercise format is used`() {
        assertEquals(
            setOf(
                ExercisePayload.RecallCard::class,
                ExercisePayload.Translation::class,
                ExercisePayload.Cloze::class,
                ExercisePayload.Matching::class,
                ExercisePayload.SentenceOrdering::class,
                ExercisePayload.MultipleChoice::class,
            ),
            catalog.exercises.map { it.payload::class }.toSet(),
        )
    }

    @Test
    fun `nothing is left out of the learning path`() {
        val reachable = catalog.lessons.flatMap { it.newItems + it.exercises }.toSet()
        val examples = catalog.vocabulary.flatMap { it.examples } +
            catalog.items.filterIsInstance<GrammarNote>().flatMap { it.examples }
        val orphans = catalog.items.map { it.id } - reachable - examples.toSet() - catalog.lessons.map { it.id }.toSet()
        assertEquals(emptyList<String>(), orphans)
    }

    @Test
    fun `everything a lesson introduces has an exercise`() {
        val practised = catalog.exercises.flatMap { it.practises }.toSet()
        assertEquals(emptyList<String>(), catalog.lessons.flatMap { it.newItems } - practised)
    }

    @Test
    fun `a cloze of a known sentence reproduces it exactly`() {
        val sentences = catalog.items.filterIsInstance<Sentence>().associateBy { it.es }
        val completed = catalog.items.filterIsInstance<Exercise>().mapNotNull { exercise ->
            (exercise.payload as? ExercisePayload.Cloze)?.let { cloze ->
                sentences[cloze.textEs.replace(ExercisePayload.Cloze.BLANK, cloze.acceptedAnswers.first())] to cloze
            }
        }.filter { (sentence, _) -> sentence != null }
        assertTrue(completed.isNotEmpty())
        completed.forEach { (sentence, cloze) -> assertEquals(sentence!!.pl, cloze.pl) }
    }

    /** No recordings exist yet. Replace this once issue #6 adds clips with a source and a license. */
    @Test
    fun `audio is marked unavailable until recordings are added`() {
        assertTrue(catalog.audioClips.isEmpty())
        val spoken = (catalog.vocabulary + catalog.phrases + catalog.sentences).map { it.audio } +
            catalog.dialogues.flatMap { it.lines }.map { it.audio }
        assertEquals(setOf(AudioReference.Unavailable), spoken.toSet())
    }
}
