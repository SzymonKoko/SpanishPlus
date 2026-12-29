package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.data.content.ContentProblem.Kind
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.GrammaticalGender
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.PartOfSpeech
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.RegionalVariant
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.comparable
import io.github.szymonkoko.spanishplus.domain.placement.DECIDING_ANSWERS
import java.text.Normalizer

/** Checks the rules that the JSON structure alone cannot express. It cannot judge the language itself. */
internal class ContentValidator(
    private val catalog: ContentCatalog,
    private val assetExists: (String) -> Boolean,
) {
    private val problems = mutableListOf<ContentProblem>()
    private val topicIds = catalog.topics.map { it.id }.toSet()

    fun validate(): List<ContentProblem> {
        checkIds()
        catalog.topics.forEach { polish(it.id, "titlePl", it.titlePl) }
        catalog.items.forEach(::checkItem)
        checkAudioClips()
        checkLearningPath()
        checkUnits()
        checkPlacement()
        return problems
    }

    private fun report(kind: Kind, location: String, message: String) {
        problems += ContentProblem(kind, location, message)
    }

    private fun checkIds() {
        val ids = catalog.items.map { it.id } + catalog.units.map { it.id } + catalog.audioClips.map { it.id }
        (duplicates(ids) + duplicates(catalog.topics.map { it.id })).forEach {
            report(Kind.DUPLICATE_ID, it, "the ID is used more than once")
        }
        catalog.items.forEach { checkIdFormat(it.id, prefixOf(it)) }
        catalog.units.forEach { checkIdFormat(it.id, "unit") }
        catalog.audioClips.forEach { checkIdFormat(it.id, "audio") }
    }

    private fun prefixOf(item: ContentItem) = when (item) {
        is VocabularyItem -> "word"
        is Phrase -> "phrase"
        is Sentence -> "sentence"
        is GrammarNote -> "grammar"
        is Dialogue -> "dialogue"
        is Exercise -> "exercise"
        is Lesson -> "lesson"
    }

    private fun checkIdFormat(id: String, prefix: String) {
        val slug = id.removePrefix("$prefix.")
        if (slug == id || !SLUG.matches(slug)) {
            report(Kind.INVALID_VALUE, id, "the ID must look like \"$prefix.lower-case-ascii\"")
        }
    }

    private fun checkItem(item: ContentItem) {
        if (item.topics.isEmpty()) report(Kind.INVALID_VALUE, item.id, "topics is empty")
        item.topics.filterNot { it in topicIds }.forEach {
            report(Kind.BROKEN_REFERENCE, item.id, "topic \"$it\" is not in the manifest")
        }
        if (item is TextItem) {
            spanish(item.id, "es", item.es)
            polish(item.id, "pl", item.pl)
            checkAudioReference(item.id, item.es, item.audio)
        }
        when (item) {
            is VocabularyItem -> checkVocabulary(item)
            is Phrase -> {
                item.notePl?.let { polish(item.id, "notePl", it) }
                checkVariants(item.id, item.regionalVariants)
            }
            is Sentence -> item.notePl?.let { polish(item.id, "notePl", it) }
            is GrammarNote -> checkGrammarNote(item)
            is Dialogue -> checkDialogue(item)
            is Exercise -> checkExercise(item)
            is Lesson -> checkLesson(item)
        }
    }

    // Text

    private fun polish(id: String, field: String, text: String) {
        if (text.isBlank()) report(Kind.MISSING_TRANSLATION, id, "$field is blank") else checkText(id, field, text)
    }

    private fun spanish(id: String, field: String, text: String) {
        if (text.isBlank()) return report(Kind.INVALID_VALUE, id, "$field is blank")
        checkText(id, field, text)
        if (POLISH_ONLY_LETTERS.containsMatchIn(text)) {
            report(Kind.INVALID_VALUE, id, "$field contains Polish letters: \"$text\"")
        }
        if (text.count { it == '¿' } != text.count { it == '?' } ||
            text.count { it == '¡' } != text.count { it == '!' }
        ) {
            report(Kind.INVALID_VALUE, id, "$field has unpaired ¿? or ¡!: \"$text\"")
        }
    }

    private fun checkText(id: String, field: String, text: String) {
        if (text != text.trim()) report(Kind.INVALID_VALUE, id, "$field starts or ends with a space")
        // Two encodings of "é" look the same but would not compare as equal answers.
        if (!Normalizer.isNormalized(text, Normalizer.Form.NFC) || '\uFFFD' in text) {
            report(Kind.INVALID_VALUE, id, "$field is not clean NFC-normalized UTF-8 text")
        }
    }

    // Vocabulary, grammar, dialogues

    private fun checkVocabulary(word: VocabularyItem) {
        word.feminineEs?.let { spanish(word.id, "feminineEs", it) }
        word.notePl?.let { polish(word.id, "notePl", it) }
        checkVariants(word.id, word.regionalVariants)
        checkExamples(word.id, word.examples)

        if (word.partOfSpeech != PartOfSpeech.NOUN) {
            if (word.gender != null || word.article != null) {
                report(Kind.INVALID_VALUE, word.id, "only nouns have a gender and an article")
            }
            return
        }
        val allowedArticles = when (word.gender) {
            GrammaticalGender.MASCULINE -> setOf("el", "los")
            GrammaticalGender.FEMININE ->
                if (STARTS_WITH_A.containsMatchIn(word.es)) setOf("la", "las", "el") else setOf("la", "las")
            null -> return report(Kind.INVALID_VALUE, word.id, "a noun needs a gender")
        }
        if (word.article !in allowedArticles) {
            report(Kind.INVALID_VALUE, word.id, "article ${word.article} does not fit the gender")
        }
    }

    private fun checkVariants(id: String, variants: List<RegionalVariant>) = variants.forEach { variant ->
        spanish(id, "regionalVariants.es", variant.es)
        variant.notePl?.let { polish(id, "regionalVariants.notePl", it) }
    }

    private fun checkExamples(id: String, examples: List<String>) {
        if (examples.isEmpty()) report(Kind.INVALID_VALUE, id, "examples is empty")
        examples.forEach {
            reference(id, "examples", it, "a sentence or phrase") { item -> item is Sentence || item is Phrase }
        }
    }

    private fun checkGrammarNote(note: GrammarNote) {
        polish(note.id, "titlePl", note.titlePl)
        polish(note.id, "bodyPl", note.bodyPl)
        checkExamples(note.id, note.examples)
        note.table.forEach { row ->
            if (row.label.isBlank()) report(Kind.INVALID_VALUE, note.id, "table.label is blank")
            spanish(note.id, "table.es", row.es)
            polish(note.id, "table.pl", row.pl)
        }
    }

    private fun checkDialogue(dialogue: Dialogue) {
        polish(dialogue.id, "titlePl", dialogue.titlePl)
        polish(dialogue.id, "situationPl", dialogue.situationPl)
        if (dialogue.lines.size < 2) report(Kind.INVALID_VALUE, dialogue.id, "a dialogue needs at least two lines")
        dialogue.lines.forEachIndexed { index, line ->
            if (line.speaker.isBlank()) report(Kind.INVALID_VALUE, dialogue.id, "lines[$index].speaker is blank")
            spanish(dialogue.id, "lines[$index].es", line.es)
            polish(dialogue.id, "lines[$index].pl", line.pl)
            checkAudioReference(dialogue.id, line.es, line.audio)
        }
    }

    // Audio

    private fun checkAudioReference(id: String, text: String, audio: AudioReference) {
        if (audio !is AudioReference.Bundled) return
        val clip = catalog.audioClip(audio.clipId)
        if (clip == null) {
            report(Kind.BROKEN_REFERENCE, id, "audio clip \"${audio.clipId}\" does not exist")
        } else if (clip.es != text) {
            report(Kind.INVALID_VALUE, id, "audio clip \"${clip.id}\" says \"${clip.es}\", not \"$text\"")
        }
    }

    private fun checkAudioClips() = catalog.audioClips.forEach { clip ->
        if (!assetExists(clip.file)) {
            report(Kind.BROKEN_REFERENCE, clip.id, "audio file \"${clip.file}\" is not bundled")
        }
        if (clip.attribution.isBlank() || clip.license.isBlank()) {
            report(Kind.INVALID_VALUE, clip.id, "attribution and license are required")
        }
    }

    private fun hasBundledAudio(item: ContentItem?) = when (item) {
        is TextItem -> item.audio is AudioReference.Bundled
        is Dialogue -> item.lines.all { it.audio is AudioReference.Bundled }
        else -> false
    }

    // Exercises

    private fun checkExercise(exercise: Exercise) {
        exercise.explanationPl?.let { polish(exercise.id, "explanationPl", it) }
        if (exercise.practises.isEmpty()) invalid(exercise, "practises is empty")
        exercise.practises.forEach {
            reference(exercise.id, "practises", it, "a word, phrase, grammar note, or dialogue", ::isTeachable)
        }
        if (exercise.skill == Skill.LISTENING && !exercise.practises.all { hasBundledAudio(catalog.item(it)) }) {
            invalid(exercise, "a listening exercise needs bundled audio for everything it practises")
        }
        // Otherwise a result would say something about listening although nothing was played, or the opposite.
        if ((exercise.skill == Skill.LISTENING) != (exercise.payload is ExercisePayload.Listening)) {
            invalid(exercise, "the listening skill and the listening type belong together")
        }
        when (val payload = exercise.payload) {
            is ExercisePayload.RecallCard -> checkPractisedItem(exercise, payload.itemId)
            is ExercisePayload.Translation -> {
                val (from, to) = when (payload.direction) {
                    TranslationDirection.POLISH_TO_SPANISH -> Language.POLISH to Language.SPANISH
                    TranslationDirection.SPANISH_TO_POLISH -> Language.SPANISH to Language.POLISH
                }
                text(exercise, "prompt", payload.prompt, from)
                checkAnswers(exercise, payload.acceptedAnswers, to)
            }
            is ExercisePayload.Cloze -> checkCloze(exercise, payload)
            is ExercisePayload.Matching -> checkMatching(exercise, payload)
            is ExercisePayload.SentenceOrdering -> checkOrdering(exercise, payload)
            is ExercisePayload.MultipleChoice -> {
                payload.dialogueId?.let {
                    reference(exercise.id, "dialogueId", it, "a dialogue") { item -> item is Dialogue }
                }
                checkChoices(exercise, payload)
            }
            is ExercisePayload.Listening -> checkListening(exercise, payload)
        }
    }

    private fun invalid(exercise: Exercise, message: String) = report(Kind.INVALID_EXERCISE, exercise.id, message)

    private fun text(exercise: Exercise, field: String, text: String, language: Language) = when {
        text.isBlank() -> invalid(exercise, "$field is blank")
        language == Language.SPANISH -> spanish(exercise.id, field, text)
        else -> polish(exercise.id, field, text)
    }

    private fun checkAnswers(exercise: Exercise, answers: List<String>, language: Language) {
        if (answers.isEmpty()) invalid(exercise, "acceptedAnswers is empty")
        if (duplicates(answers.map(::comparable)).isNotEmpty()) invalid(exercise, "acceptedAnswers contains duplicates")
        answers.forEach { text(exercise, "acceptedAnswers", it, language) }
    }

    private fun checkPractisedItem(exercise: Exercise, itemId: String) {
        reference(exercise.id, "itemId", itemId, "a word or phrase") { it is VocabularyItem || it is Phrase }
        if (itemId !in exercise.practises) invalid(exercise, "\"$itemId\" is not listed in practises")
    }

    private fun checkCloze(exercise: Exercise, cloze: ExercisePayload.Cloze) {
        text(exercise, "textEs", cloze.textEs, Language.SPANISH)
        polish(exercise.id, "pl", cloze.pl)
        cloze.baseFormEs?.let { text(exercise, "baseFormEs", it, Language.SPANISH) }
        checkAnswers(exercise, cloze.acceptedAnswers, Language.SPANISH)
        if (cloze.textEs.split(ExercisePayload.Cloze.BLANK).size != 2) {
            invalid(exercise, "textEs must contain exactly one ${ExercisePayload.Cloze.BLANK}")
        }
    }

    private fun checkMatching(exercise: Exercise, matching: ExercisePayload.Matching) {
        matching.itemIds.forEach { checkPractisedItem(exercise, it) }
        if (matching.itemIds.size < MIN_CHOICES) invalid(exercise, "matching needs at least $MIN_CHOICES items")
        val items = matching.itemIds.mapNotNull { catalog.item(it) as? TextItem }
        if (duplicates(items.map { it.es }).isNotEmpty() || duplicates(items.map { it.pl }).isNotEmpty()) {
            invalid(exercise, "two items share the same Spanish or Polish text, so the match is ambiguous")
        }
    }

    private fun checkOrdering(exercise: Exercise, ordering: ExercisePayload.SentenceOrdering) {
        reference(exercise.id, "sentenceId", ordering.sentenceId, "a sentence") { it is Sentence }
        val tokens = ordering.tokens
        if (tokens.size < MIN_CHOICES) invalid(exercise, "ordering needs at least $MIN_CHOICES tokens")
        tokens.forEach { text(exercise, "tokens", it, Language.SPANISH) }
        val sentence = catalog.item(ordering.sentenceId) as? Sentence
        if (sentence != null && comparable(tokens.joinToString(" ")) != comparable(sentence.es)) {
            invalid(exercise, "tokens do not form the sentence \"${sentence.es}\"")
        }
        val orders = ordering.alternativeOrders + listOf(tokens)
        if (orders.distinct().size != orders.size || orders.any { it.sorted() != tokens.sorted() }) {
            invalid(exercise, "each of alternativeOrders must be a different order of the same tokens")
        }
    }

    /** Without a clip the exercise could not be done on a phone that has no Spanish voice. */
    private fun checkListening(exercise: Exercise, listening: ExercisePayload.Listening) {
        reference(exercise.id, "itemId", listening.itemId, "a word, phrase, sentence, or dialogue") {
            it is TextItem || it is Dialogue
        }
        val item = catalog.item(listening.itemId)
        if (item != null && !hasBundledAudio(item)) invalid(exercise, "\"${item.id}\" has no bundled audio")
        // A sentence is never introduced, so it cannot be listed there.
        if (item != null && isTeachable(item) && item.id !in exercise.practises) {
            invalid(exercise, "\"${item.id}\" is not listed in practises")
        }
        checkChoices(exercise, listening)
    }

    private fun checkChoices(exercise: Exercise, question: ChoicePayload) {
        polish(exercise.id, "promptPl", question.promptPl)
        question.promptEs?.let { text(exercise, "promptEs", it, Language.SPANISH) }
        question.choices.forEach { text(exercise, "choices", it, question.choicesLanguage) }
        if (question.choices.size < MIN_CHOICES) invalid(exercise, "a question needs at least $MIN_CHOICES choices")
        if (duplicates(question.choices.map(::comparable)).isNotEmpty()) {
            invalid(exercise, "choices contains duplicates")
        }
        if (question.correctIndex !in question.choices.indices) {
            invalid(exercise, "correctIndex ${question.correctIndex} is outside choices")
        }
    }

    // Lessons

    private fun checkLesson(lesson: Lesson) {
        polish(lesson.id, "titlePl", lesson.titlePl)
        if (lesson.newItems.isEmpty()) report(Kind.INVALID_VALUE, lesson.id, "newItems is empty")
        if (lesson.exercises.isEmpty()) report(Kind.INVALID_VALUE, lesson.id, "exercises is empty")
        lesson.newItems.forEach {
            reference(lesson.id, "newItems", it, "a word, phrase, grammar note, or dialogue", ::isTeachable)
        }
        lesson.exercises.forEach { reference(lesson.id, "exercises", it, "an exercise") { item -> item is Exercise } }
    }

    /** Material is introduced once, before or in the lesson that first practises it. */
    private fun checkLearningPath() {
        duplicates(catalog.lessons.flatMap { it.newItems + it.exercises }).forEach {
            report(Kind.INVALID_VALUE, it, "appears in lessons more than once")
        }
        val introduced = mutableSetOf<String>()
        catalog.lessons.forEach { lesson ->
            introduced += lesson.newItems
            lesson.exercises.mapNotNull { catalog.item(it) as? Exercise }.forEach { exercise ->
                (exercise.practises - introduced).forEach {
                    report(Kind.INVALID_VALUE, exercise.id, "practises \"$it\" before a lesson introduces it")
                }
            }
        }
    }

    /** The path shows lessons by unit and units by level, so the three orders must agree. */
    private fun checkUnits() {
        catalog.units.forEach { unit ->
            polish(unit.id, "titlePl", unit.titlePl)
            if (unit.lessons.isEmpty()) report(Kind.INVALID_VALUE, unit.id, "lessons is empty")
            unit.lessons.forEach { id ->
                reference(unit.id, "lessons", id, "a lesson") { it is Lesson }
                val level = (catalog.item(id) as? Lesson)?.cefr ?: return@forEach
                if (level != unit.cefr) report(Kind.INVALID_VALUE, unit.id, "\"$id\" has another level than the unit")
            }
        }
        catalog.units.zipWithNext().filter { (first, second) -> first.cefr > second.cefr }.forEach { (_, unit) ->
            report(Kind.INVALID_VALUE, unit.id, "the unit has a lower level than the one before it")
        }
        val inUnits = catalog.units.flatMap { it.lessons }
        (catalog.lessons.map { it.id } - inUnits.toSet()).forEach {
            report(Kind.INVALID_VALUE, it, "the lesson is not in any unit")
        }
        duplicates(inUnits).forEach { report(Kind.INVALID_VALUE, it, "the lesson is in units more than once") }
        val known = inUnits.distinct().filter { catalog.item(it) is Lesson }
        if (known != catalog.lessons.map { it.id }.filter { it in known }) {
            report(Kind.INVALID_VALUE, MANIFEST_NAME, "units list the lessons in another order than the files")
        }
    }

    /** The assessment compares a picked choice, so it can use only exercises with choices. */
    private fun checkPlacement() {
        val location = "placement"
        catalog.units.zip(catalog.placementByUnit).forEach { (unit, questions) ->
            if (questions.size < MIN_PLACEMENT_QUESTIONS) {
                report(Kind.INVALID_VALUE, unit.id, "placement needs at least $MIN_PLACEMENT_QUESTIONS questions")
            }
            // Someone who cannot listen now still needs two right answers to show that they know the unit.
            if (questions.count { it.skill != Skill.LISTENING } < DECIDING_ANSWERS) {
                report(Kind.INVALID_VALUE, unit.id, "placement needs $DECIDING_ANSWERS questions without listening")
            }
        }
        duplicates(catalog.placement).forEach {
            report(Kind.INVALID_VALUE, location, "placement lists \"$it\" more than once")
        }
        val inLessons = catalog.lessons.flatMap { it.exercises }.toSet()
        catalog.placement.distinct().forEach { id ->
            val exercise = catalog.item(id)
            if (exercise !is Exercise) {
                reference(location, "placement", id, "an exercise") { false }
            } else if (exercise.payload !is ChoicePayload) {
                report(Kind.INVALID_EXERCISE, location, "placement lists \"$id\", which has no choices")
            } else if (id !in inLessons) {
                report(Kind.INVALID_VALUE, location, "placement lists \"$id\", which no lesson uses")
            }
        }
    }

    // Helpers

    private fun isTeachable(item: ContentItem) =
        item is VocabularyItem || item is Phrase || item is GrammarNote || item is Dialogue

    private fun reference(
        id: String,
        field: String,
        target: String,
        expected: String,
        accept: (ContentItem) -> Boolean,
    ) {
        val item = catalog.item(target)
        if (item == null) {
            report(Kind.BROKEN_REFERENCE, id, "$field points to \"$target\", which does not exist")
        } else if (!accept(item)) {
            report(Kind.BROKEN_REFERENCE, id, "$field points to \"$target\", which is not $expected")
        }
    }

    private fun duplicates(values: List<String>): Set<String> =
        values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

    private companion object {
        const val MIN_CHOICES = 3
        const val MIN_PLACEMENT_QUESTIONS = 3
        val SLUG = Regex("[a-z0-9]+(-[a-z0-9]+)*")
        val POLISH_ONLY_LETTERS = Regex("[ąćęłńśźżĄĆĘŁŃŚŹŻ]")
        val STARTS_WITH_A = Regex("^h?[aá]", RegexOption.IGNORE_CASE)
    }
}
