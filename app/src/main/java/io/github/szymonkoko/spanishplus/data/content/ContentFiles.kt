package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.domain.content.AudioClip
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import io.github.szymonkoko.spanishplus.domain.content.Topic
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import kotlinx.serialization.Serializable

/** Increase when a format change makes existing content files invalid or changes their meaning. */
internal const val SUPPORTED_SCHEMA_VERSION = 1

internal const val CONTENT_DIRECTORY = "content"
internal const val MANIFEST_NAME = "manifest.json"

@Serializable
internal data class Manifest(
    val schemaVersion: Int,
    val spanishLocale: String,
    val topics: List<Topic>,
    /** Content file names in learning-path order. */
    val files: List<String>,
)

@Serializable
internal data class ContentFile(
    val schemaVersion: Int,
    val units: List<CourseUnit> = emptyList(),
    /** IDs of exercises with choices that the placement test may ask. */
    val placement: List<String> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val vocabulary: List<VocabularyItem> = emptyList(),
    val phrases: List<Phrase> = emptyList(),
    val sentences: List<Sentence> = emptyList(),
    val grammarNotes: List<GrammarNote> = emptyList(),
    val dialogues: List<Dialogue> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
)

/** Puts the files together in learning-path order. */
internal fun catalogOf(manifest: Manifest, files: List<ContentFile>) = ContentCatalog(
    spanishLocale = manifest.spanishLocale,
    topics = manifest.topics,
    units = files.flatMap { it.units },
    vocabulary = files.flatMap { it.vocabulary },
    phrases = files.flatMap { it.phrases },
    sentences = files.flatMap { it.sentences },
    grammarNotes = files.flatMap { it.grammarNotes },
    dialogues = files.flatMap { it.dialogues },
    exercises = files.flatMap { it.exercises },
    lessons = files.flatMap { it.lessons },
    audioClips = files.flatMap { it.audioClips },
    placement = files.flatMap { it.placement },
)
