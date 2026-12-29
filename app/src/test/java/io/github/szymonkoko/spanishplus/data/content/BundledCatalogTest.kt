package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.SPANISH_LOCALE
import io.github.szymonkoko.spanishplus.domain.content.AudioOrigin
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import io.github.szymonkoko.spanishplus.domain.content.Skill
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
    fun `the course covers the planned topics`() {
        val expected = setOf(
            "introductions", "numbers", "verbs", "food", "objects", "questions",
            "family", "clothes", "calendar", "routine",
            "city", "shopping", "home", "weather-health",
        )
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
                ExercisePayload.Listening::class,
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

    /** The content validator already checks that a clip exists and says the text it is attached to. */
    @Test
    fun `everything in Spanish can be heard offline, and no clip is left over`() {
        val spoken = (catalog.vocabulary + catalog.phrases + catalog.sentences).map { it.audio } +
            catalog.dialogues.flatMap { it.lines }.map { it.audio }
        val used = spoken.map { (it as AudioReference.Bundled).clipId }.toSet()
        assertEquals(catalog.audioClips.map { it.id }.toSet(), used)
        val files = File(assets, "content/audio").listFiles().orEmpty().map { "content/audio/${it.name}" }
        assertEquals(catalog.audioClips.map { it.file }.sorted(), files.sorted())
    }

    /** All clips come from a speech synthesizer. Calling one a recording would mislead the learner. */
    @Test
    fun `synthetic clips are labelled as synthetic`() {
        assertEquals(setOf(AudioOrigin.SYNTHETIC), catalog.audioClips.map { it.origin }.toSet())
    }

    @Test
    fun `every lesson has listening practice`() {
        val withoutListening = catalog.lessons.filter { lesson ->
            lesson.exercises.none { (catalog.item(it) as Exercise).skill == Skill.LISTENING }
        }
        assertEquals(emptyList<String>(), withoutListening.map { it.id })
    }

    @Test
    fun `speech recognition uses the variety of the catalog`() = assertEquals(catalog.spanishLocale, SPANISH_LOCALE)
}
