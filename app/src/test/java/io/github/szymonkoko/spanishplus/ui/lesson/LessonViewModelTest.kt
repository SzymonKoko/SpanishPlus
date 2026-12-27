package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.lesson.correctAnswer
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
import io.github.szymonkoko.spanishplus.domain.motivation.FakeLearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningKind
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakePlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.preferences.FakeUserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.review.FakeReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeTime
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.today
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LessonViewModelTest {
    private val catalog = bundledCatalog
    private val greetings = lesson("introductions-greetings")
    private val repository = FakeLessonProgressRepository()
    private val reviews = FakeReviewRepository()
    private val time = FakeTime()
    private val savedState = SavedStateHandle()
    private val log = FakeLearningLogRepository(reviews)
    private val preferences = FakeUserPreferencesRepository(UserPreferences(dailyGoalMinutes = 20))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        lessonId: String = greetings.id,
        due: DueReviewSource = DueReviewSource { emptyList() },
        state: SavedStateHandle = savedState,
    ) = LessonViewModel(
        lessonId,
        FakeContentRepository(catalog),
        FakePlacementRepository(PlacementState(startLessonId = greetings.id)),
        repository,
        preferences,
        due,
        reviews,
        log,
        time,
        state,
    ).also { viewModel ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    private val LessonViewModel.start get() = uiState.value as LessonUiState.Start
    private val LessonViewModel.step get() = uiState.value as LessonUiState.Step
    private val LessonViewModel.finished get() = uiState.value as LessonUiState.Finished

    /** Does one step. An [answer] of null is the correct one. */
    private fun LessonViewModel.doStep(answer: Answer? = null) {
        val step = step
        if (step.activity.kind == Activity.Kind.PRACTISE) {
            onAnswer(step.position, answer ?: correctAnswer(payloadOf(catalog, step.activity)!!))
        }
        onNext(step.position)
    }

    private fun LessonViewModel.goTo(contentId: String) {
        while (step.activity.contentId != contentId) doStep()
    }

    private fun LessonViewModel.finish() {
        while (uiState.value is LessonUiState.Step) doStep()
    }

    @Test
    fun `the daily goal is the default time and another choice changes the plan`() = runTest {
        val viewModel = viewModel("lesson.objects-with-me")
        assertEquals(20, viewModel.start.minutes)
        assertTrue(viewModel.start.plan.coversLesson)
        viewModel.onMinutesSelected(5)
        assertEquals(5, viewModel.start.minutes)
        assertFalse(viewModel.start.plan.coversLesson)
    }

    @Test
    fun `completing the session stores every result and opens the next lesson`() = runTest {
        val viewModel = viewModel()
        assertEquals(LessonStatus.NOT_STARTED, viewModel.start.status)
        viewModel.onStart()
        viewModel.finish()

        val stored = repository.progress.value
        assertTrue(stored.results.keys.containsAll(greetings.exercises))
        assertEquals(greetings.newItems.toSet(), stored.introduced)
        assertTrue(stored.results.values.all { it == Outcome.CORRECT })
        val finished = viewModel.finished
        assertEquals(LessonStatus.COMPLETED, finished.status)
        assertEquals(finished.answered, finished.correct)
        assertEquals("lesson.introductions-about-me", finished.next?.id)
    }

    @Test
    fun `an answer gets feedback before the session moves on`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        val step = viewModel.step
        assertNull(step.evaluation)

        viewModel.onNext(step.position)
        assertEquals("a step cannot be skipped", step.position, viewModel.step.position)
        viewModel.onAnswer(step.position, Answer.Typed(" "))
        assertNull("an empty answer is not checked", viewModel.step.evaluation)

        viewModel.onAnswer(step.position, Answer.Typed("llama"))
        assertEquals(Outcome.WRONG, viewModel.step.evaluation?.outcome)
        assertEquals(Answer.Typed("llama"), viewModel.step.answer)
        assertNotNull(viewModel.step.explanationPl)
        assertEquals(Outcome.WRONG, repository.progress.value.results["exercise.name-cloze"])

        viewModel.onAnswer(step.position, Answer.Typed("llamo"))
        assertEquals("the first answer counts", Outcome.WRONG, viewModel.step.evaluation?.outcome)
        viewModel.onNext(step.position)
        viewModel.onNext(step.position)
        assertEquals("a double tap moves one step", step.position + 1, viewModel.step.position)
    }

    @Test
    fun `a wrong answer comes back at the end without improving the stored result`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        viewModel.doStep(Answer.DontKnow)
        while (!viewModel.step.activity.retry) viewModel.doStep()
        assertEquals("exercise.name-cloze", viewModel.step.activity.contentId)
        viewModel.finish()
        assertEquals(Outcome.WRONG, repository.progress.value.results["exercise.name-cloze"])
        assertEquals(viewModel.finished.answered - 1, viewModel.finished.correct)
    }

    @Test
    fun `a recall card moves on after the self-assessment`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.nice-to-meet-you-recall")
        val position = viewModel.step.position
        viewModel.onAnswer(position, Answer.SelfAssessed(RecallRating.AGAIN))
        assertEquals(position + 1, viewModel.step.position)
        assertEquals(Outcome.WRONG, repository.progress.value.results["exercise.nice-to-meet-you-recall"])
    }

    @Test
    fun `closing the app in the middle continues with the rest of the lesson`() = runTest {
        viewModel().run {
            onStart()
            goTo("exercise.name-question-translate")
        }
        val reopened = viewModel(state = SavedStateHandle())
        assertEquals(LessonStatus.STARTED, reopened.start.status)
        val left = reopened.start.plan.activities.map { it.contentId }
        assertTrue("exercise.name-question-translate" in left)
        assertFalse("exercise.greetings-match" in left)
        reopened.onStart()
        reopened.finish()
        assertEquals(LessonStatus.COMPLETED, reopened.finished.status)
    }

    @Test
    fun `the exact step and feedback survive when Android restarts the process`() = runTest {
        val before = viewModel().run {
            onStart()
            goTo("exercise.name-cloze")
            onAnswer(step.position, Answer.Typed("llama"))
            step
        }
        assertEquals(before, viewModel().step)
    }

    @Test
    fun `failed saves keep every answer and are sent again with the next step`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        repository.writeError = IOException("No space left on device")
        viewModel.goTo("exercise.name-cloze")
        assertNotNull(viewModel.saveFailure.value)
        assertTrue(viewModel.step.unsaved)
        assertTrue(repository.progress.value.isEmpty)

        repository.writeError = null
        viewModel.doStep()
        assertNull(viewModel.saveFailure.value)
        assertFalse(viewModel.step.unsaved)
        assertTrue("exercise.greeting-morning-choice" in repository.progress.value.results)
        assertTrue("phrase.hola" in repository.progress.value.introduced)
    }

    @Test
    fun `a failed save at the end can be repeated and survives a process restart`() = runTest {
        repository.writeError = IOException("No space left on device")
        viewModel().run {
            onStart()
            finish()
            assertTrue(finished.unsaved)
            assertEquals("the screen counts unsaved answers", LessonStatus.COMPLETED, finished.status)
        }
        repository.writeError = null
        val restored = viewModel()
        assertFalse(restored.finished.unsaved)
        assertTrue(repository.progress.value.results.keys.containsAll(greetings.exercises))
    }

    @Test
    fun `due items from the review source open the session`() = runTest {
        val viewModel = viewModel(due = { listOf("word.agua") })
        viewModel.onStart()
        assertEquals("word.agua" to SessionPhase.REVIEW, viewModel.step.activity.run { contentId to phase })
        assertTrue(viewModel.step.content is StepContent.Recall)
        viewModel.doStep()
        assertEquals(Outcome.CORRECT, repository.progress.value.results["word.agua"])
    }

    @Test
    fun `everything learned in a lesson is due on the next day`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.finish()
        val learned = greetings.newItems.filter(catalog::canBeReviewed)
        assertEquals(learned.toSet(), reviews.items.value.map { it.itemId }.toSet())
        assertEquals(setOf(time.today() + 1), reviews.items.value.map { it.dueDay }.toSet())
        assertTrue("only recall cards are recorded", reviews.recorded.isNotEmpty())
        assertTrue(reviews.recorded.all { it.itemId in learned && !it.wasDue })
    }

    @Test
    fun `a recall exercise counts for its word and other exercises do not change the schedule`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        viewModel.doStep(Answer.DontKnow)
        assertTrue(reviews.recorded.isEmpty())
        viewModel.goTo("exercise.nice-to-meet-you-recall")
        val card = payloadOf(catalog, viewModel.step.activity) as ExercisePayload.RecallCard
        viewModel.doStep(Answer.SelfAssessed(RecallRating.HARD))
        assertEquals(RecallRating.HARD, reviews.item(card.itemId)?.lastRating)
    }

    @Test
    fun `a failed save of the schedule keeps the lesson result too until both are stored`() = runTest {
        reviews.writeError = IOException("No space left on device")
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.doStep()
        assertTrue(viewModel.step.unsaved)
        assertTrue(repository.progress.value.isEmpty)
        reviews.writeError = null
        viewModel.saveProgress()
        assertFalse(viewModel.step.unsaved)
        assertEquals(repository.progress.value.introduced, reviews.items.value.map { it.itemId }.toSet())
    }

    @Test
    fun `extras continue the session after it is finished`() = runTest {
        repository.add(completed(greetings, outcome = Outcome.WRONG))
        val viewModel = viewModel("lesson.introductions-about-me")
        viewModel.onStart()
        viewModel.finish()
        val count = viewModel.finished.extraCount
        assertTrue(count > 0)
        viewModel.onExtras()
        assertEquals(SessionPhase.EXTRA, viewModel.step.activity.phase)
        viewModel.finish()
        assertEquals(0, viewModel.finished.extraCount)
    }

    @Test
    fun `a session with content that no longer exists is planned again`() = runTest {
        viewModel().onStart()
        val key = savedState.keys().single()
        savedState[key] = savedState.get<String>(key)!!.replace("phrase.hola", "phrase.removed")
        assertTrue(viewModel().uiState.value is LessonUiState.Start)
    }

    /** The saved text as another app version could have left it. */
    private fun changeSavedState(change: (String) -> String) {
        val key = savedState.keys().single()
        savedState[key] = change(savedState.get<String>(key)!!)
    }

    @Test
    fun `an unreadable saved session starts again and keeps stored and unsaved answers`() = runTest {
        viewModel().run {
            onStart()
            doStep()
            repository.writeError = IOException("No space left on device")
            goTo("exercise.name-cloze")
            doStep()
        }
        val stored = repository.progress.value
        assertEquals(1, stored.introduced.size)
        // The phase of a step was renamed.
        changeSavedState { it.replace("NEW_MATERIAL", "RENAMED") }

        repository.writeError = null
        val restored = viewModel()
        assertEquals(LessonStatus.STARTED, restored.start.status)
        assertTrue(repository.progress.value.introduced.containsAll(stored.introduced))
        assertEquals(Outcome.CORRECT, repository.progress.value.results["exercise.name-cloze"])
        restored.onStart()
        assertEquals(0, restored.step.position)
    }

    @Test
    fun `saved text that is not a state at all starts again`() = runTest {
        listOf("", "{", "[]", "null", """{"unsaved":3,"old":1}""").forEach { text ->
            viewModel().onStart()
            changeSavedState { text }
            assertEquals(text, LessonStatus.NOT_STARTED, viewModel().start.status)
        }
    }

    @Test
    fun `a saved answer that no longer fits its exercise starts the session again`() = runTest {
        viewModel().run {
            onStart()
            goTo("exercise.name-cloze")
            onAnswer(step.position, Answer.Typed("llamo"))
        }
        changeSavedState { it.replace(""""type":"typed","text":"llamo"""", """"type":"chosen","index":0""") }
        assertEquals(LessonStatus.STARTED, viewModel().start.status)
    }

    @Test
    fun `every lesson can be completed from start to finish`() = runTest {
        catalog.lessons.forEach { lesson ->
            val viewModel = viewModel(lesson.id, state = SavedStateHandle())
            viewModel.onMinutesSelected(60)
            viewModel.onStart()
            viewModel.finish()
            assertEquals(lesson.id, LessonStatus.COMPLETED, viewModel.finished.status)
        }
        assertEquals(
            catalog.exercises.map { it.id }.toSet(),
            repository.progress.value.results.keys.filter { it.startsWith("exercise.") }.toSet(),
        )
        assertTrue(catalog.exercises.any { it.payload is ExercisePayload.Matching })
    }

    @Test
    fun `a lesson fills the goal with its planned time and remembers that it was completed`() = runTest {
        time.ticks = Duration.ofSeconds(10)
        val viewModel = viewModel()
        val planned = viewModel.start.plan.estimatedSeconds
        viewModel.onStart()
        viewModel.finish()
        val today = log.days.value.single()
        assertEquals(planned, today.goalSeconds)
        assertEquals(greetings.newItems.count(catalog::canBeReviewed), today.newItems)
        assertEquals("nothing was due", 0, today.reviews)
        assertEquals(viewModel.finished.answered, today.practice)
        assertEquals(today.practice, today.practiceCorrect)
        assertTrue(today.listeningCorrect > 0 && today.productionCorrect > 0)
        assertEquals(setOf(greetings.id), repository.progress.value.completed)
    }

    @Test
    fun `answering with I don't know until the end earns nothing but the new material`() = runTest {
        time.ticks = Duration.ofSeconds(10)
        val viewModel = viewModel()
        viewModel.onStart()
        while (viewModel.uiState.value is LessonUiState.Step) viewModel.doStep(Answer.DontKnow)
        assertEquals(0, log.xp)
        assertTrue(log.stored.all { (record, award) -> record.kind.isNew || award.goalSeconds == 0 })
    }

    @Test
    fun `a correction counts for the goal and not for points`() = runTest {
        time.ticks = Duration.ofSeconds(10)
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        viewModel.doStep(Answer.DontKnow)
        viewModel.finish()
        val awards = log.stored.filter { (record, _) -> record.contentId == "exercise.name-cloze" }.map { it.second }
        assertEquals(listOf(0, 25), awards.map { it.goalSeconds })
        assertEquals(listOf(0, 0), awards.map { it.xp })
    }

    @Test
    fun `material learned before the log existed is not new when it is shown again`() = runTest {
        val withNote = catalog.lessons.first { lesson -> lesson.newItems.any { !catalog.canBeReviewed(it) } }
        repository.add(completed(withNote))
        val viewModel = viewModel(withNote.id)
        viewModel.onMinutesSelected(30)
        viewModel.onStart()
        assertEquals(Activity.Kind.INTRODUCE, viewModel.step.activity.kind)
        viewModel.doStep()
        assertTrue(log.stored.none { (record, _) -> record.kind == LearningKind.NEW_NOTE })
    }

    @Test
    fun `when only the last store fails nothing is awarded twice`() = runTest {
        time.ticks = Duration.ofSeconds(10)
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        repository.writeError = IOException("No space left on device")
        viewModel.doStep()
        assertTrue(viewModel.step.unsaved)
        val earned = log.xp to log.goalSeconds
        repository.writeError = null
        viewModel.saveProgress()
        assertFalse(viewModel.step.unsaved)
        assertEquals(earned, log.xp to log.goalSeconds)
    }

    @Test
    fun `an award that could not be stored keeps its day and is not lost`() = runTest {
        val viewModel = viewModel()
        viewModel.onStart()
        viewModel.goTo("exercise.name-cloze")
        val today = time.today()
        val before = log.xp
        log.writeError = IOException("No space left on device")
        viewModel.doStep()
        assertTrue(viewModel.step.unsaved)
        time.plusDays(2)
        log.writeError = null
        val restored = viewModel()
        assertFalse(restored.step.unsaved)
        assertEquals(before + 10, log.xp)
        assertEquals(listOf(today), log.days.value.map { it.day })
        assertEquals(Outcome.CORRECT, repository.progress.value.results["exercise.name-cloze"])
    }

    @Test
    fun `nothing is stored before the learner does something`() = runTest {
        viewModel().onStart()
        assertEquals(LessonProgress(), repository.progress.value)
    }
}
