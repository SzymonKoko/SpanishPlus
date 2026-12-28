package io.github.szymonkoko.spanishplus.domain.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Bundled learning content. The property names are the JSON field names, documented in
 * docs/CONTENT_FORMAT.md. A property without a default value is a required JSON field.
 */

/** Anything with a stable ID that learner progress may refer to. IDs are never changed or reused. */
sealed interface ContentItem {
    val id: String
    val cefr: CefrLevel
    val topics: List<String>
}

/** Spanish text with its Polish translation. */
sealed interface TextItem : ContentItem {
    val es: String
    val pl: String
    val audio: AudioReference
}

/** An approximate difficulty hint, not a certified CEFR rating. In the order of the course. */
@Serializable
enum class CefrLevel {
    @SerialName("pre-A1") PRE_A1,
    @SerialName("A1") A1,
    @SerialName("A2") A2,
    @SerialName("B1") B1,
    @SerialName("B2") B2,
}

@Serializable
data class Topic(val id: String, val titlePl: String)

@Serializable
data class VocabularyItem(
    override val id: String,
    /** Dictionary form without an article: singular noun, masculine adjective, or infinitive. */
    override val es: String,
    override val pl: String,
    val partOfSpeech: PartOfSpeech,
    /** Required for nouns, absent for everything else. */
    val gender: GrammaticalGender? = null,
    /** Definite article, required for nouns. It can differ from the gender: "el agua" is feminine. */
    val article: String? = null,
    /** Feminine counterpart of [es], such as "amiga" or "nueva", when there is one. */
    val feminineEs: String? = null,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    /** IDs of sentences or phrases that show the word in use. */
    val examples: List<String>,
    val notePl: String? = null,
    val regionalVariants: List<RegionalVariant> = emptyList(),
    override val audio: AudioReference,
) : TextItem

@Serializable
enum class PartOfSpeech {
    @SerialName("noun") NOUN,
    @SerialName("verb") VERB,
    @SerialName("adjective") ADJECTIVE,
    @SerialName("adverb") ADVERB,
    @SerialName("pronoun") PRONOUN,
    @SerialName("preposition") PREPOSITION,
    @SerialName("conjunction") CONJUNCTION,
    @SerialName("numeral") NUMERAL,
    @SerialName("interrogative") INTERROGATIVE,
}

@Serializable
enum class GrammaticalGender {
    @SerialName("masculine") MASCULINE,
    @SerialName("feminine") FEMININE,
}

/** What people say instead of the canonical text elsewhere. */
@Serializable
data class RegionalVariant(val es: String, val region: Region, val notePl: String? = null)

@Serializable
enum class Region {
    @SerialName("spain") SPAIN,
    @SerialName("latin-america") LATIN_AMERICA,
}

/** A fixed expression worth learning as a whole. "…" marks a slot the learner fills in. */
@Serializable
data class Phrase(
    override val id: String,
    override val es: String,
    override val pl: String,
    val register: Register = Register.NEUTRAL,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    val notePl: String? = null,
    val regionalVariants: List<RegionalVariant> = emptyList(),
    override val audio: AudioReference,
) : TextItem

@Serializable
enum class Register {
    @SerialName("neutral") NEUTRAL,

    /** Addresses someone as "tú". */
    @SerialName("informal") INFORMAL,

    /** Addresses someone as "usted". */
    @SerialName("formal") FORMAL,
}

/** An example sentence. It supports words and grammar notes and is not introduced on its own. */
@Serializable
data class Sentence(
    override val id: String,
    override val es: String,
    override val pl: String,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    val notePl: String? = null,
    override val audio: AudioReference,
) : TextItem

@Serializable
data class GrammarNote(
    override val id: String,
    val titlePl: String,
    val bodyPl: String,
    /** Optional overview, such as the forms of a verb. */
    val table: List<GrammarRow> = emptyList(),
    override val cefr: CefrLevel,
    override val topics: List<String>,
    /** IDs of sentences or phrases that illustrate the note. */
    val examples: List<String>,
) : ContentItem

/** [label] is a pronoun or a short Polish description. */
@Serializable
data class GrammarRow(val label: String, val es: String, val pl: String)

@Serializable
data class Dialogue(
    override val id: String,
    val titlePl: String,
    val situationPl: String,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    val lines: List<DialogueLine>,
) : ContentItem

@Serializable
data class DialogueLine(
    val speaker: String,
    val es: String,
    val pl: String,
    val audio: AudioReference,
)

/** Always stated in the content, so missing audio is a visible decision and not an oversight. */
@Serializable
sealed interface AudioReference {
    @Serializable
    @SerialName("unavailable")
    data object Unavailable : AudioReference

    @Serializable
    @SerialName("bundled")
    data class Bundled(val clipId: String) : AudioReference
}

@Serializable
data class AudioClip(
    val id: String,
    /** Path inside the app assets, such as "content/audio/hola.ogg". */
    val file: String,
    /** Exactly what is said. A clip whose item was corrected later no longer matches and is reported. */
    val es: String,
    val origin: AudioOrigin,
    /** Speaker or voice, and where the clip comes from. */
    val attribution: String,
    val license: String,
)

@Serializable
enum class AudioOrigin {
    @SerialName("human-recording") HUMAN_RECORDING,
    @SerialName("synthetic") SYNTHETIC,
}

/** A few lessons about one subject. Units follow the order of the path, and all lessons have the level of their unit. */
@Serializable
data class CourseUnit(
    val id: String,
    val titlePl: String,
    val cefr: CefrLevel,
    /** Lesson IDs in path order. Every lesson is in exactly one unit. */
    val lessons: List<String>,
)

/** One step of the learning path. The path follows the order of lessons in the catalog. */
@Serializable
data class Lesson(
    override val id: String,
    val titlePl: String,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    /** IDs of the words, phrases, grammar notes, and dialogues introduced here, in order. */
    val newItems: List<String>,
    val exercises: List<String>,
) : ContentItem
