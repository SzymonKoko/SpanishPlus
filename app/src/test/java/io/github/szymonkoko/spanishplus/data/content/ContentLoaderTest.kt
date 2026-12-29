package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.data.content.ContentProblem.Kind
import io.github.szymonkoko.spanishplus.domain.content.AudioClip
import io.github.szymonkoko.spanishplus.domain.content.AudioOrigin
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.GrammaticalGender
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Breaks one thing at a time in a small valid catalog and checks how it is reported. */
class ContentLoaderTest {
    private val assets = mutableMapOf(
        "content/manifest.json" to MANIFEST,
        "content/food.json" to FOOD,
        "content/practice.json" to PRACTICE,
    )

    private fun load(): ContentCatalog =
        ContentLoader { path -> assets[path]?.byteInputStream() ?: throw FileNotFoundException(path) }.load()

    private fun edit(file: String, old: String, new: String) {
        val text = assets.getValue("content/$file")
        assertEquals("\"$old\" must occur once in $file", 2, text.split(old).size)
        assets["content/$file"] = text.replace(old, new)
    }

    private fun problems() = assertThrows(InvalidContentException::class.java) { load() }.problems

    /** Expects exactly one problem, so that a mistake is not reported in confusing ways as well. */
    private fun assertProblem(kind: Kind, location: String, vararg messageParts: String) {
        val problem = problems().single()
        assertEquals(problem.toString(), kind to location, problem.kind to problem.location)
        messageParts.forEach { assertTrue(problem.toString(), it in problem.message) }
    }

    @Test
    fun `valid files become one catalog in manifest order`() {
        val catalog = load()
        assertEquals(listOf("lesson.food", "lesson.practice"), catalog.lessons.map { it.id })
        val water = catalog.item("word.agua") as VocabularyItem
        assertEquals("woda", water.pl)
        assertEquals(GrammaticalGender.FEMININE to "el", water.gender to water.article)
        assertEquals(AudioReference.Unavailable, water.audio)
        assertNull(catalog.item("word.unknown"))
    }

    // Files and structure

    @Test
    fun `malformed JSON is reported with the file name`() {
        edit("food.json", "\"schemaVersion\": 1,", "\"schemaVersion\": 1")
        assertProblem(Kind.UNREADABLE_FILE, "food.json")
    }

    @Test
    fun `file that is not UTF-8 is reported`() {
        edit("food.json", "\"speaker\": \"Ana\"", "\"speaker\": \"José\"")
        val loader = ContentLoader { path ->
            val saved = if (path == "content/food.json") Charsets.ISO_8859_1 else Charsets.UTF_8
            assets.getValue(path).byteInputStream(saved)
        }
        val problem = assertThrows(InvalidContentException::class.java) { loader.load() }.problems.single()
        assertEquals(Kind.UNREADABLE_FILE to "food.json", problem.kind to problem.location)
    }

    @Test
    fun `missing file is reported`() {
        assets -= "content/practice.json"
        assertProblem(Kind.UNREADABLE_FILE, "practice.json", "cannot be opened")
    }

    @Test
    fun `missing manifest is reported`() {
        assets -= "content/manifest.json"
        assertProblem(Kind.UNREADABLE_FILE, "manifest.json")
    }

    @Test
    fun `unknown field is reported instead of ignored`() {
        edit("food.json", "\"partOfSpeech\": \"noun\", \"gender\": \"masculine\"", "\"partOfSpech\": \"noun\"")
        assertProblem(Kind.UNREADABLE_FILE, "food.json", "partOfSpech")
    }

    @Test
    fun `newer schema version is reported as such`() {
        edit("food.json", "\"schemaVersion\": 1,", "\"schemaVersion\": 2, \"addedLater\": [],")
        assertProblem(Kind.UNSUPPORTED_SCHEMA_VERSION, "food.json", "2")
    }

    @Test
    fun `problems in several files are reported together`() {
        edit("food.json", "\"schemaVersion\": 1,", "")
        edit("practice.json", "\"schemaVersion\": 1,", "\"schemaVersion\": 9,")
        assertEquals(listOf("food.json", "practice.json"), problems().map { it.location })
    }

    // IDs and references

    @Test
    fun `duplicate ID in another file is reported`() {
        edit("practice.json", "\"id\": \"sentence.extra\"", "\"id\": \"sentence.cafe\"")
        assertTrue(problems().any { it.kind == Kind.DUPLICATE_ID && it.location == "sentence.cafe" })
    }

    @Test
    fun `ID without the type prefix is reported`() {
        edit("practice.json", "\"id\": \"sentence.extra\"", "\"id\": \"extra\"")
        assertProblem(Kind.INVALID_VALUE, "extra", "sentence.")
    }

    @Test
    fun `broken references are reported with the item that contains them`() {
        edit("food.json", "\"examples\": [\"sentence.cafe\"]", "\"examples\": [\"sentence.gone\"]")
        assertProblem(Kind.BROKEN_REFERENCE, "word.cafe", "sentence.gone")
    }

    @Test
    fun `reference to the wrong kind of item is reported`() {
        edit("food.json", "\"examples\": [\"sentence.cafe\"]", "\"examples\": [\"word.agua\"]")
        assertProblem(Kind.BROKEN_REFERENCE, "word.cafe", "word.agua", "not a sentence or phrase")
    }

    @Test
    fun `unknown topic is reported`() {
        edit("practice.json", "\"topics\": [\"food\"], \"notePl\"", "\"topics\": [\"fod\"], \"notePl\"")
        assertProblem(Kind.BROKEN_REFERENCE, "sentence.extra", "fod")
    }

    @Test
    fun `lesson with a missing exercise is reported`() {
        edit("practice.json", "\"exercise.recall\", \"exercise.translate\"", "\"exercise.gone\", \"exercise.translate\"")
        assertProblem(Kind.BROKEN_REFERENCE, "lesson.practice", "exercise.gone")
    }

    @Test
    fun `practising an item before its lesson is reported`() {
        edit("manifest.json", "\"food.json\", \"practice.json\"", "\"practice.json\", \"food.json\"")
        val found = problems()
        assertTrue(found.all { it.kind == Kind.INVALID_VALUE })
        // The unit in food.json still has the lessons in the first order.
        assertTrue(found.all { "before a lesson introduces it" in it.message || "another order" in it.message })
        assertTrue(found.any { it.location == "exercise.recall" })
    }

    // Text

    @Test
    fun `absent translation is reported`() {
        edit("food.json", "\"pl\": \"kawa\", ", "")
        assertProblem(Kind.MISSING_TRANSLATION, "food.json", "'pl'", "vocabulary[1]")
    }

    @Test
    fun `blank translation is reported`() {
        edit("food.json", "\"pl\": \"kawa\"", "\"pl\": \" \"")
        assertProblem(Kind.MISSING_TRANSLATION, "word.cafe", "pl is blank")
    }

    @Test
    fun `missing translation of a dialogue line is reported`() {
        edit("food.json", "\"pl\": \"Kawę?\"", "\"pl\": \"\"")
        assertProblem(Kind.MISSING_TRANSLATION, "dialogue.cafe", "lines[0].pl")
    }

    @Test
    fun `Polish text in a Spanish field is reported`() {
        edit("practice.json", "\"es\": \"Agua, por favor.\"", "\"es\": \"Proszę wodę.\"")
        assertProblem(Kind.INVALID_VALUE, "sentence.extra", "Polish letters")
    }

    @Test
    fun `missing inverted question mark is reported`() {
        edit("food.json", "\"es\": \"¿Un café?\"", "\"es\": \"Un café?\"")
        assertProblem(Kind.INVALID_VALUE, "dialogue.cafe", "¿?")
    }

    @Test
    fun `accent stored as a separate character is reported`() {
        edit("food.json", "\"es\": \"café\"", "\"es\": \"cafe\u0301\"")
        assertProblem(Kind.INVALID_VALUE, "word.cafe", "NFC")
    }

    @Test
    fun `noun without gender and article with the wrong gender are reported`() {
        edit("food.json", "\"gender\": \"feminine\", \"article\": \"el\"", "\"article\": \"el\"")
        edit("food.json", "\"gender\": \"masculine\", \"article\": \"el\"", "\"gender\": \"masculine\", \"article\": \"la\"")
        assertEquals(
            listOf(Kind.INVALID_VALUE to "word.agua", Kind.INVALID_VALUE to "word.cafe"),
            problems().map { it.kind to it.location },
        )
    }

    // Exercises

    @Test
    fun `unknown exercise type is reported`() {
        edit("practice.json", "\"type\": \"recall-card\"", "\"type\": \"crossword\"")
        assertProblem(Kind.UNREADABLE_FILE, "practice.json", "crossword", "exercises[0].payload")
    }

    @Test
    fun `payload without a required field is reported`() {
        edit("practice.json", ", \"correctIndex\": 1", "")
        assertProblem(Kind.UNREADABLE_FILE, "practice.json", "correctIndex")
    }

    @Test
    fun `recall card for an item it does not practise is reported`() {
        edit("practice.json", "\"itemId\": \"word.agua\"", "\"itemId\": \"word.cafe\"")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.recall", "practises")
    }

    @Test
    fun `translation without answers is reported`() {
        edit("practice.json", "\"acceptedAnswers\": [\"agua\", \"el agua\"]", "\"acceptedAnswers\": []")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.translate", "acceptedAnswers is empty")
    }

    @Test
    fun `answers that differ only in case or punctuation are reported`() {
        edit("practice.json", "[\"agua\", \"el agua\"]", "[\"agua\", \"Agua.\"]")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.translate", "duplicates")
    }

    @Test
    fun `cloze without exactly one blank is reported`() {
        edit("practice.json", "Quiero ___ café.", "Quiero un café.")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.cloze", "exactly one")
    }

    @Test
    fun `matching with too few items is reported`() {
        edit("practice.json", "\"itemIds\": [\"word.agua\", \"word.cafe\", \"phrase.gracias\"]", "\"itemIds\": [\"word.agua\"]")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.match", "at least 3")
    }

    @Test
    fun `ambiguous matching is reported`() {
        edit("food.json", "\"pl\": \"kawa\"", "\"pl\": \"woda\"")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.match", "ambiguous")
    }

    @Test
    fun `ordering tokens that do not form the sentence are reported`() {
        edit("practice.json", "\"tokens\": [\"un\", \"café\", \"por favor\"]", "\"tokens\": [\"un\", \"cafe\", \"por favor\"]")
        val found = problems()
        assertTrue(found.any { it.kind == Kind.INVALID_EXERCISE && "do not form" in it.message })
        assertTrue(found.all { it.location == "exercise.order" })
    }

    @Test
    fun `alternative order with other tokens is reported`() {
        edit("practice.json", "[[\"por favor\", \"un\", \"café\"]]", "[[\"por favor\", \"café\"]]")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.order", "alternativeOrders")
    }

    @Test
    fun `correct answer outside the choices is reported`() {
        edit("practice.json", "\"correctIndex\": 1", "\"correctIndex\": 3")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.choice", "correctIndex 3")
    }

    @Test
    fun `repeated choice is reported`() {
        edit("practice.json", "[\"Mleko\", \"Kawę\", \"Wodę\"]", "[\"Kawę\", \"Kawę\", \"Wodę\"]")
        assertProblem(Kind.INVALID_EXERCISE, "exercise.choice", "duplicates")
    }

    // Units

    @Test
    fun `lesson without a unit is reported`() {
        edit("food.json", "\"lesson.food\", \"lesson.practice\"", "\"lesson.food\"")
        val found = problems()
        assertTrue(found.any { it.location == "lesson.practice" && "not in any unit" in it.message })
    }

    @Test
    fun `lesson in a unit twice is reported`() {
        edit("food.json", "\"lesson.food\", \"lesson.practice\"", "\"lesson.food\", \"lesson.practice\", \"lesson.food\"")
        assertProblem(Kind.INVALID_VALUE, "lesson.food", "more than once")
    }

    @Test
    fun `unit with an unknown lesson is reported`() {
        edit("food.json", "\"lesson.practice\"]", "\"lesson.practice\", \"lesson.gone\"]")
        assertProblem(Kind.BROKEN_REFERENCE, "unit.food", "lesson.gone")
    }

    @Test
    fun `unit in another order than the lessons is reported`() {
        edit("food.json", "\"lesson.food\", \"lesson.practice\"", "\"lesson.practice\", \"lesson.food\"")
        assertProblem(Kind.INVALID_VALUE, "manifest.json", "another order")
    }

    @Test
    fun `lesson with another level than its unit is reported`() {
        edit("practice.json", "\"titlePl\": \"Ćwiczenia\", \"cefr\": \"pre-A1\"", "\"titlePl\": \"Ćwiczenia\", \"cefr\": \"B2\"")
        assertProblem(Kind.INVALID_VALUE, "unit.food", "lesson.practice", "another level")
    }

    @Test
    fun `unit with a lower level than the one before is reported`() {
        edit("food.json", "\"cefr\": \"pre-A1\", \"lessons\": [\"lesson.food\", \"lesson.practice\"] }",
            "\"cefr\": \"A1\", \"lessons\": [\"lesson.food\"] }, " +
                "{ \"id\": \"unit.more\", \"titlePl\": \"Dalej\", \"cefr\": \"pre-A1\", \"lessons\": [\"lesson.practice\"] }")
        assertTrue(problems().any { it.location == "unit.more" && "lower level" in it.message })
    }

    // Placement

    @Test
    fun `placement exercises are grouped by unit in order`() {
        val questions = load().placementByUnit.single().map { it.id }
        assertEquals(listOf("exercise.choice", "exercise.choice-raz", "exercise.choice-dwa", "exercise.choice-trzy"), questions)
    }

    @Test
    fun `unit with too few placement exercises is reported`() {
        edit("practice.json", PLACEMENT, "\"placement\": [\"exercise.choice\", \"exercise.choice-raz\"]")
        assertProblem(Kind.INVALID_VALUE, "unit.food", "at least 3")
    }

    @Test
    fun `placement that needs listening is reported`() {
        addListening()
        edit("practice.json", PLACEMENT, "\"placement\": [\"exercise.choice\", \"exercise.choice-raz\", \"exercise.choice-dwa\"]")
        load()
        edit("practice.json", "\"exercise.choice-raz\", \"exercise.choice-dwa\"]", "\"exercise.choice-raz\"]")
        assertTrue(problems().any { "without listening" in it.message })
    }

    @Test
    fun `placement with an unknown exercise is reported`() {
        edit("practice.json", "\"placement\": [\"exercise.choice\"", "\"placement\": [\"exercise.gone\"")
        assertProblem(Kind.BROKEN_REFERENCE, "placement", "exercise.gone")
    }

    @Test
    fun `placement with an item that is not an exercise is reported`() {
        edit("practice.json", "\"placement\": [\"exercise.choice\"", "\"placement\": [\"word.agua\"")
        assertProblem(Kind.BROKEN_REFERENCE, "placement", "word.agua", "not an exercise")
    }

    @Test
    fun `placement with another exercise type is reported`() {
        edit("practice.json", "\"placement\": [\"exercise.choice\"", "\"placement\": [\"exercise.translate\"")
        assertProblem(Kind.INVALID_EXERCISE, "placement", "exercise.translate", "has no choices")
    }

    @Test
    fun `repeated placement exercise is reported`() {
        edit("practice.json", "\"placement\": [\"exercise.choice\"", "\"placement\": [\"exercise.choice\", \"exercise.choice\"")
        assertProblem(Kind.INVALID_VALUE, "placement", "more than once")
    }

    @Test
    fun `placement exercise that no lesson uses is reported`() {
        edit("practice.json", ", \"exercise.choice\"] }", "] }")
        assertProblem(Kind.INVALID_VALUE, "placement", "exercise.choice", "no lesson uses")
    }

    // Audio

    @Test
    fun `listening exercise without audio is reported`() {
        addListening()
        edit("food.json", WATER_CLIP, UNAVAILABLE)
        val problems = problems()
        assertEquals(setOf(Kind.INVALID_EXERCISE to "exercise.choice"), problems.map { it.kind to it.location }.toSet())
        assertTrue(problems.toString(), problems.all { "bundled audio" in it.message })
    }

    @Test
    fun `listening exercise with a clip is valid, also in the placement test`() {
        addListening()
        assertEquals(LISTENING_ID, load().placementByUnit.single().first().id)
    }

    @Test
    fun `listening skill without anything to hear is reported`() {
        addListening()
        edit("practice.json", "\"type\": \"listening\", \"itemId\": \"word.agua\"", "\"type\": \"multiple-choice\"")
        assertProblem(Kind.INVALID_EXERCISE, LISTENING_ID, "belong together")
    }

    @Test
    fun `listening type under another skill is reported`() {
        addListening()
        edit("practice.json", "\"skill\": \"listening\"", "\"skill\": \"reading\"")
        assertProblem(Kind.INVALID_EXERCISE, LISTENING_ID, "belong together")
    }

    @Test
    fun `listening to something that cannot be said is reported`() {
        addListening()
        edit("practice.json", "\"itemId\": \"word.agua\", \"promptPl\"", "\"itemId\": \"word.unknown\", \"promptPl\"")
        assertProblem(Kind.BROKEN_REFERENCE, LISTENING_ID, "word.unknown")
    }

    @Test
    fun `listening to a word that is not practised is reported`() {
        addListening()
        edit("food.json", "\"examples\": [\"sentence.cafe\"], $UNAVAILABLE", "\"examples\": [\"sentence.cafe\"], $WATER_CLIP")
        edit("practice.json", "\"skill\": \"listening\", \"practises\": [\"word.agua\"]", "\"skill\": \"listening\", \"practises\": [\"word.cafe\"]")
        val messages = problems().map { it.message }
        assertTrue(messages.toString(), messages.any { "\"word.agua\" is not listed in practises" in it })
    }

    @Test
    fun `listening choices are checked like other choices`() {
        addListening()
        edit("practice.json", "\"choices\": [\"woda\", \"kawa\", \"mleko\"], \"correctIndex\": 0", "\"choices\": [\"woda\", \"kawa\", \"mleko\"], \"correctIndex\": 3")
        assertProblem(Kind.INVALID_EXERCISE, LISTENING_ID, "correctIndex")
    }

    @Test
    fun `clip that says an older version of the text is reported`() {
        addListening()
        edit("food.json", "\"es\": \"agua\"", "\"es\": \"aguas\"")
        assertProblem(Kind.INVALID_VALUE, "word.agua", "says \"agua\"")
    }

    /** Turns the question about the dialogue into a question about the sound of a word. */
    private fun addListening() {
        addClip(license = "CC0-1.0")
        assets["content/audio/agua.ogg"] = "sound"
        edit("food.json", "\"examples\": [\"phrase.gracias\"], $UNAVAILABLE", "\"examples\": [\"phrase.gracias\"], $WATER_CLIP")
        edit("practice.json", "\"skill\": \"reading\", \"practises\": [\"dialogue.cafe\"]", "\"skill\": \"listening\", \"practises\": [\"word.agua\"]")
        edit("practice.json", "\"type\": \"multiple-choice\", \"promptPl\": \"Co proponuje Ana?\", \"dialogueId\": \"dialogue.cafe\"", "\"type\": \"listening\", \"itemId\": \"word.agua\", \"promptPl\": \"Co słyszysz?\"")
        edit("practice.json", "\"choices\": [\"Mleko\", \"Kawę\", \"Wodę\"], \"correctIndex\": 1", "\"choices\": [\"woda\", \"kawa\", \"mleko\"], \"correctIndex\": 0")
    }

    @Test
    fun `reference to an unknown clip is reported`() {
        edit("practice.json", "\"audio\": { \"type\": \"unavailable\" }", "\"audio\": { \"type\": \"bundled\", \"clipId\": \"audio.agua\" }")
        assertProblem(Kind.BROKEN_REFERENCE, "sentence.extra", "audio.agua")
    }

    @Test
    fun `audio cannot be left unstated`() {
        edit("practice.json", ", \"audio\": { \"type\": \"unavailable\" }", "")
        assertProblem(Kind.UNREADABLE_FILE, "practice.json", "'audio'")
    }

    @Test
    fun `clip needs a bundled file`() {
        addClip(license = "CC0-1.0")
        assertProblem(Kind.BROKEN_REFERENCE, "audio.agua", "content/audio/agua.ogg")
    }

    @Test
    fun `clip needs a license`() {
        addClip(license = "")
        assets["content/audio/agua.ogg"] = "sound"
        assertProblem(Kind.INVALID_VALUE, "audio.agua", "license")
    }

    @Test
    fun `complete clip can be looked up`() {
        addClip(license = "CC0-1.0")
        assets["content/audio/agua.ogg"] = "sound"
        assertEquals(
            AudioClip("audio.agua", "content/audio/agua.ogg", "agua", AudioOrigin.HUMAN_RECORDING, "Test speaker", "CC0-1.0"),
            load().audioClip("audio.agua"),
        )
    }

    private fun addClip(license: String) = edit(
        "practice.json",
        "\"schemaVersion\": 1,",
        """"schemaVersion": 1, "audioClips": [{ "id": "audio.agua", "file": "content/audio/agua.ogg",
            "es": "agua", "origin": "human-recording", "attribution": "Test speaker", "license": "$license" }],""",
    )

    private companion object {
        const val LISTENING_ID = "exercise.choice"
        const val UNAVAILABLE = "\"audio\": { \"type\": \"unavailable\" }"
        const val WATER_CLIP = "\"audio\": { \"type\": \"bundled\", \"clipId\": \"audio.agua\" }"

        const val PLACEMENT =
            "\"placement\": [\"exercise.choice\", \"exercise.choice-raz\", \"exercise.choice-dwa\", \"exercise.choice-trzy\"]"

        const val MANIFEST = """{
  "schemaVersion": 1,
  "spanishLocale": "es-ES",
  "topics": [{ "id": "food", "titlePl": "Jedzenie" }],
  "files": ["food.json", "practice.json"]
}"""

        const val FOOD = """{
  "schemaVersion": 1,
  "units": [{ "id": "unit.food", "titlePl": "Jedzenie", "cefr": "pre-A1", "lessons": ["lesson.food", "lesson.practice"] }],
  "lessons": [
    { "id": "lesson.food", "titlePl": "Jedzenie", "cefr": "pre-A1", "topics": ["food"],
      "newItems": ["word.agua", "word.cafe", "phrase.gracias", "dialogue.cafe"], "exercises": ["exercise.match"] }
  ],
  "vocabulary": [
    { "id": "word.agua", "es": "agua", "pl": "woda", "partOfSpeech": "noun", "gender": "feminine", "article": "el",
      "cefr": "pre-A1", "topics": ["food"], "examples": ["phrase.gracias"], "audio": { "type": "unavailable" } },
    { "id": "word.cafe", "es": "café", "pl": "kawa", "partOfSpeech": "noun", "gender": "masculine", "article": "el",
      "cefr": "pre-A1", "topics": ["food"], "examples": ["sentence.cafe"], "audio": { "type": "unavailable" } }
  ],
  "phrases": [
    { "id": "phrase.gracias", "es": "Gracias", "pl": "Dziękuję", "cefr": "pre-A1", "topics": ["food"],
      "audio": { "type": "unavailable" } }
  ],
  "sentences": [
    { "id": "sentence.cafe", "es": "Un café, por favor.", "pl": "Poproszę kawę.", "cefr": "pre-A1", "topics": ["food"],
      "audio": { "type": "unavailable" } }
  ],
  "dialogues": [
    { "id": "dialogue.cafe", "titlePl": "Kawa", "situationPl": "W kawiarni.", "cefr": "pre-A1", "topics": ["food"],
      "lines": [
        { "speaker": "Ana", "es": "¿Un café?", "pl": "Kawę?", "audio": { "type": "unavailable" } },
        { "speaker": "Adam", "es": "Sí, gracias.", "pl": "Tak, dziękuję.", "audio": { "type": "unavailable" } }
      ] }
  ],
  "exercises": []
}"""

        const val PRACTICE = """{
  "schemaVersion": 1,
  "placement": ["exercise.choice", "exercise.choice-raz", "exercise.choice-dwa", "exercise.choice-trzy"],
  "lessons": [
    { "id": "lesson.practice", "titlePl": "Ćwiczenia", "cefr": "pre-A1", "topics": ["food"],
      "newItems": ["grammar.un"],
      "exercises": ["exercise.recall", "exercise.translate", "exercise.cloze", "exercise.order",
        "exercise.choice-raz", "exercise.choice-dwa", "exercise.choice-trzy", "exercise.choice"] }
  ],
  "sentences": [
    { "id": "sentence.extra", "es": "Agua, por favor.", "pl": "Poproszę wodę.", "cefr": "pre-A1", "topics": ["food"], "notePl": "Uwaga.", "audio": { "type": "unavailable" } }
  ],
  "grammarNotes": [
    { "id": "grammar.un", "titlePl": "Rodzajnik", "bodyPl": "Opis.", "cefr": "pre-A1", "topics": ["food"],
      "examples": ["sentence.cafe"] }
  ],
  "exercises": [
    { "id": "exercise.recall", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary", "practises": ["word.agua"],
      "payload": { "type": "recall-card", "itemId": "word.agua", "direction": "pl-to-es" } },
    { "id": "exercise.translate", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary", "practises": ["word.agua"],
      "payload": { "type": "translation", "direction": "pl-to-es", "prompt": "woda", "acceptedAnswers": ["agua", "el agua"] } },
    { "id": "exercise.cloze", "cefr": "pre-A1", "topics": ["food"], "skill": "grammar", "practises": ["grammar.un"],
      "payload": { "type": "cloze", "textEs": "Quiero ___ café.", "pl": "Poproszę kawę.", "acceptedAnswers": ["un"] } },
    { "id": "exercise.match", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary",
      "practises": ["word.agua", "word.cafe", "phrase.gracias"],
      "payload": { "type": "matching", "itemIds": ["word.agua", "word.cafe", "phrase.gracias"] } },
    { "id": "exercise.order", "cefr": "pre-A1", "topics": ["food"], "skill": "grammar", "practises": ["word.cafe"],
      "payload": { "type": "sentence-ordering", "sentenceId": "sentence.cafe",
        "tokens": ["un", "café", "por favor"], "alternativeOrders": [["por favor", "un", "café"]] } },
    { "id": "exercise.choice-raz", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary", "practises": ["word.agua"],
      "payload": { "type": "multiple-choice", "promptPl": "Co to znaczy?", "choicesLanguage": "pl", "choices": ["woda", "sok", "raz"], "correctIndex": 0 } },
    { "id": "exercise.choice-dwa", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary", "practises": ["word.agua"],
      "payload": { "type": "multiple-choice", "promptPl": "Co to znaczy?", "choicesLanguage": "pl", "choices": ["woda", "sok", "dwa"], "correctIndex": 0 } },
    { "id": "exercise.choice-trzy", "cefr": "pre-A1", "topics": ["food"], "skill": "vocabulary", "practises": ["word.agua"],
      "payload": { "type": "multiple-choice", "promptPl": "Co to znaczy?", "choicesLanguage": "pl", "choices": ["woda", "sok", "trzy"], "correctIndex": 0 } },
    { "id": "exercise.choice", "cefr": "pre-A1", "topics": ["food"], "skill": "reading", "practises": ["dialogue.cafe"],
      "payload": { "type": "multiple-choice", "promptPl": "Co proponuje Ana?", "dialogueId": "dialogue.cafe",
        "choicesLanguage": "pl", "choices": ["Mleko", "Kawę", "Wodę"], "correctIndex": 1 } }
  ]
}"""
    }
}
