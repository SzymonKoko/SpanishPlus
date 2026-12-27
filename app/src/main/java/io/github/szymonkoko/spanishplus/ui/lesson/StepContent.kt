package io.github.szymonkoko.spanishplus.ui.lesson

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.isComplete
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
import kotlin.random.Random

/** Everything one screen of a session shows, looked up in the catalog and shuffled. One type per layout. */
sealed interface StepContent {
    data class NewItem(val item: ContentItem, val examples: List<TextItem>) : StepContent

    data class Recall(val item: TextItem, val direction: TranslationDirection) : StepContent

    data class Translation(val payload: ExercisePayload.Translation) : StepContent

    data class Cloze(val payload: ExercisePayload.Cloze) : StepContent

    /** The same items twice, each time in a different order. */
    data class Matching(
        val payload: ExercisePayload.Matching,
        val spanish: List<TextItem>,
        val polish: List<TextItem>,
    ) : StepContent

    data class Ordering(
        val payload: ExercisePayload.SentenceOrdering,
        val sentence: Sentence,
        val tokens: List<String>,
    ) : StepContent

    data class Choice(
        val payload: ExercisePayload.MultipleChoice,
        val dialogue: Dialogue?,
        /** Indexes into the choices, in display order. */
        val order: List<Int>,
    ) : StepContent

    data class Listening(
        val payload: ExercisePayload.Listening,
        /** The word, phrase, sentence, or dialogue to hear. */
        val item: ContentItem,
        /** Indexes into the choices, in display order. */
        val order: List<Int>,
    ) : StepContent
}

/** The same [seed] always gives the same order, so nothing moves after a rotation. */
fun stepContent(catalog: ContentCatalog, activity: Activity, seed: Int): StepContent {
    // Not the hash of the whole activity: enum hashes change when Android restarts the process.
    val random = Random(seed xor activity.contentId.hashCode() xor activity.retry.hashCode())
    return when (val payload = payloadOf(catalog, activity)) {
        null -> {
            val item = checkNotNull(catalog.item(activity.contentId))
            StepContent.NewItem(item, examplesOf(item).mapNotNull { catalog.item(it) as? TextItem })
        }
        is ExercisePayload.RecallCard ->
            StepContent.Recall(catalog.item(payload.itemId) as TextItem, payload.direction)
        is ExercisePayload.Translation -> StepContent.Translation(payload)
        is ExercisePayload.Cloze -> StepContent.Cloze(payload)
        is ExercisePayload.Matching -> {
            val items = payload.itemIds.map { catalog.item(it) as TextItem }
            StepContent.Matching(payload, spanish = items.shuffled(random), polish = items.shuffled(random))
        }
        is ExercisePayload.SentenceOrdering -> StepContent.Ordering(
            payload = payload,
            sentence = catalog.item(payload.sentenceId) as Sentence,
            tokens = scrambled(payload, random),
        )
        is ExercisePayload.MultipleChoice -> StepContent.Choice(
            payload = payload,
            dialogue = payload.dialogueId?.let { catalog.item(it) as? Dialogue },
            order = payload.choices.indices.shuffled(random),
        )
        is ExercisePayload.Listening -> StepContent.Listening(
            payload = payload,
            item = checkNotNull(catalog.item(payload.itemId)),
            order = payload.choices.indices.shuffled(random),
        )
    }
}

private fun examplesOf(item: ContentItem): List<String> = when (item) {
    is VocabularyItem -> item.examples
    is GrammarNote -> item.examples
    else -> emptyList()
}

/** Never shows an order that is already a correct answer. */
private fun scrambled(ordering: ExercisePayload.SentenceOrdering, random: Random): List<String> {
    val correct = ordering.alternativeOrders + listOf(ordering.tokens)
    repeat(20) {
        val shuffled = ordering.tokens.shuffled(random)
        if (shuffled !in correct) return shuffled
    }
    // Practically unreachable with at least three tokens.
    return ordering.tokens.reversed()
}

/** Whether there is enough to check. A new item or a recall card has nothing to enter. */
fun isComplete(content: StepContent, answer: Answer): Boolean = when (content) {
    is StepContent.Translation -> isComplete(content.payload, answer)
    is StepContent.Cloze -> isComplete(content.payload, answer)
    is StepContent.Matching -> isComplete(content.payload, answer)
    is StepContent.Ordering -> isComplete(content.payload, answer)
    is StepContent.Choice -> isComplete(content.payload, answer)
    is StepContent.Listening -> isComplete(content.payload, answer)
    is StepContent.NewItem, is StepContent.Recall -> false
}
