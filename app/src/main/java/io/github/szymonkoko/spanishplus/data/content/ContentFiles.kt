package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.domain.content.AudioClip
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

/** Read before the rest of a file, so a version mismatch is reported as such. */
@Serializable
internal data class SchemaHeader(val schemaVersion: Int)

@Serializable
internal data class Manifest(
    val schemaVersion: Int,
    val spanishLocale: String,
    val topics: List<Topic>,
    /** Content file names in learning-path order. */
    val files: List<String>,
    /** IDs of the multiple-choice exercises asked in the placement assessment. */
    val placement: List<String> = emptyList(),
)

@Serializable
internal data class ContentFile(
    val schemaVersion: Int,
    val lessons: List<Lesson> = emptyList(),
    val vocabulary: List<VocabularyItem> = emptyList(),
    val phrases: List<Phrase> = emptyList(),
    val sentences: List<Sentence> = emptyList(),
    val grammarNotes: List<GrammarNote> = emptyList(),
    val dialogues: List<Dialogue> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
)
