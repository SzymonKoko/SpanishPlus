package io.github.szymonkoko.spanishplus.domain.content

/** All bundled content, which the unit tests validated. Read-only: learner progress is stored elsewhere by item ID. */
class ContentCatalog(
    /** Language tag of the Spanish variety used in canonical text, such as "es-ES". */
    val spanishLocale: String,
    val topics: List<Topic>,
    /** In learning-path order. */
    val units: List<CourseUnit>,
    val vocabulary: List<VocabularyItem>,
    val phrases: List<Phrase>,
    val sentences: List<Sentence>,
    val grammarNotes: List<GrammarNote>,
    val dialogues: List<Dialogue>,
    val exercises: List<Exercise>,
    /** In learning-path order. */
    val lessons: List<Lesson>,
    val audioClips: List<AudioClip>,
    /** IDs of the exercises that the placement test may ask, in path order. */
    val placement: List<String>,
) {
    val items: List<ContentItem> =
        vocabulary + phrases + sentences + grammarNotes + dialogues + exercises + lessons

    private val itemsById = items.associateBy { it.id }
    private val clipsById = audioClips.associateBy { it.id }

    private val unitsByLesson = units.flatMap { unit -> unit.lessons.map { it to unit } }.toMap()

    /** For each of [units], the exercises that the placement test may ask about it. */
    val placementByUnit: List<List<Exercise>> by lazy {
        val lessonsByExercise = lessons.flatMap { lesson -> lesson.exercises.map { it to lesson.id } }.toMap()
        val exercises = placement.mapNotNull { itemsById[it] as? Exercise }
            .groupBy { unitsByLesson[lessonsByExercise[it.id]] }
        units.map { exercises[it].orEmpty() }
    }

    /** Null when the ID is unknown, for example progress saved by a newer app version. */
    fun item(id: String): ContentItem? = itemsById[id]

    fun unitOf(lessonId: String): CourseUnit? = unitsByLesson[lessonId]

    fun audioClip(id: String): AudioClip? = clipsById[id]
}
