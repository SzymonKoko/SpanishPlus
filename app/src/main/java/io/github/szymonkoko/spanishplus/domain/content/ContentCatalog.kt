package io.github.szymonkoko.spanishplus.domain.content

/** All bundled content after validation. Read-only: learner progress is stored elsewhere by item ID. */
class ContentCatalog(
    /** Language tag of the Spanish variety used in canonical text, such as "es-ES". */
    val spanishLocale: String,
    val topics: List<Topic>,
    val vocabulary: List<VocabularyItem>,
    val phrases: List<Phrase>,
    val sentences: List<Sentence>,
    val grammarNotes: List<GrammarNote>,
    val dialogues: List<Dialogue>,
    val exercises: List<Exercise>,
    /** In learning-path order. */
    val lessons: List<Lesson>,
    val audioClips: List<AudioClip>,
    /** IDs of the exercises that make up the placement assessment, in the order they are asked. */
    val placement: List<String>,
) {
    val items: List<ContentItem> =
        vocabulary + phrases + sentences + grammarNotes + dialogues + exercises + lessons

    private val itemsById = items.associateBy { it.id }
    private val clipsById = audioClips.associateBy { it.id }

    val placementExercises: List<Exercise> = placement.mapNotNull { itemsById[it] as? Exercise }

    /** Null when the ID is unknown, for example progress saved by a newer app version. */
    fun item(id: String): ContentItem? = itemsById[id]

    fun audioClip(id: String): AudioClip? = clipsById[id]
}
