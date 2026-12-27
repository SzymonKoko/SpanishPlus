package io.github.szymonkoko.spanishplus.domain.audio

import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.DialogueLine
import io.github.szymonkoko.spanishplus.domain.content.TextItem

/** Spanish text that can be heard. */
data class Utterance(val text: String, val audio: AudioReference) {
    val isBundled: Boolean get() = audio is AudioReference.Bundled
}

val TextItem.utterance: Utterance get() = Utterance(es, audio)

val DialogueLine.utterance: Utterance get() = Utterance(es, audio)

val Dialogue.utterances: List<Utterance> get() = lines.map { it.utterance }

/** What is said in a word, phrase, sentence, or dialogue, in order. Empty for anything else. */
fun ContentCatalog.utterancesOf(itemId: String): List<Utterance> = when (val item = item(itemId)) {
    is TextItem -> listOf(item.utterance)
    is Dialogue -> item.utterances
    else -> emptyList()
}
