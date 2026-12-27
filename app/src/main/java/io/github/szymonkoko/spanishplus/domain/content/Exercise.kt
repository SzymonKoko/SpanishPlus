package io.github.szymonkoko.spanishplus.domain.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Exercise(
    override val id: String,
    override val cefr: CefrLevel,
    override val topics: List<String>,
    val skill: Skill,
    /** IDs of the words, phrases, grammar notes, and dialogues that an answer gives evidence about. */
    val practises: List<String>,
    /** Shown after an attempt. */
    val explanationPl: String? = null,
    val payload: ExercisePayload,
) : ContentItem

@Serializable
enum class Skill {
    @SerialName("vocabulary") VOCABULARY,
    @SerialName("grammar") GRAMMAR,
    @SerialName("reading") READING,

    /** Only for [ExercisePayload.Listening], and only when everything the exercise practises has bundled audio. */
    @SerialName("listening") LISTENING,
}

@Serializable
enum class Language {
    @SerialName("es") SPANISH,
    @SerialName("pl") POLISH,
}

@Serializable
enum class TranslationDirection {
    @SerialName("pl-to-es") POLISH_TO_SPANISH,
    @SerialName("es-to-pl") SPANISH_TO_POLISH,
}

/** A question with exactly one correct answer among a few. */
interface ChoicePayload {
    val promptPl: String
    val promptEs: String? get() = null
    val choicesLanguage: Language
    val choices: List<String>
    val correctIndex: Int
}

/** The data an exercise type needs. Rendering and answer evaluation live elsewhere. */
@Serializable
sealed interface ExercisePayload {

    /** Recall the other side of a word or phrase, then self-assess. */
    @Serializable
    @SerialName("recall-card")
    data class RecallCard(
        val itemId: String,
        val direction: TranslationDirection,
    ) : ExercisePayload

    /** Type a translation. The first accepted answer is the one to show as correct. */
    @Serializable
    @SerialName("translation")
    data class Translation(
        val direction: TranslationDirection,
        val prompt: String,
        val acceptedAnswers: List<String>,
    ) : ExercisePayload

    /** Fill the single [BLANK] in [textEs]. The first accepted answer is the one to show as correct. */
    @Serializable
    @SerialName("cloze")
    data class Cloze(
        val textEs: String,
        val pl: String,
        val acceptedAnswers: List<String>,
        /** Dictionary form of the missing word, shown as a hint. */
        val baseFormEs: String? = null,
    ) : ExercisePayload {
        companion object {
            const val BLANK = "___"
        }
    }

    /** Match the Spanish and Polish sides of words or phrases. */
    @Serializable
    @SerialName("matching")
    data class Matching(val itemIds: List<String>) : ExercisePayload

    /**
     * Rebuild a sentence from [tokens], which are listed in the correct order and must be shuffled
     * for display. [alternativeOrders] lists other natural orders of the same tokens.
     */
    @Serializable
    @SerialName("sentence-ordering")
    data class SentenceOrdering(
        val sentenceId: String,
        val tokens: List<String>,
        val alternativeOrders: List<List<String>> = emptyList(),
    ) : ExercisePayload

    /** Pick one answer. With [dialogueId], the dialogue is shown before the question. */
    @Serializable
    @SerialName("multiple-choice")
    data class MultipleChoice(
        override val promptPl: String,
        override val promptEs: String? = null,
        val dialogueId: String? = null,
        override val choicesLanguage: Language,
        override val choices: List<String>,
        override val correctIndex: Int,
    ) : ExercisePayload, ChoicePayload

    /**
     * Hear a word, phrase, sentence, or dialogue and pick one answer. The text is not shown before the
     * attempt, unless the learner asks for it because they cannot listen.
     */
    @Serializable
    @SerialName("listening")
    data class Listening(
        val itemId: String,
        override val promptPl: String,
        override val choicesLanguage: Language,
        override val choices: List<String>,
        override val correctIndex: Int,
    ) : ExercisePayload, ChoicePayload
}
