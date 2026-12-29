package io.github.szymonkoko.spanishplus

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import io.github.szymonkoko.spanishplus.data.content.AssetContentRepository
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.data.review.ReviewDatabase
import io.github.szymonkoko.spanishplus.data.review.RoomReviewRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.today
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/**
 * Replaces the progress in the measuring app with that of a learner who completed the first lessons. The
 * extras "lessons" and "days" set how many, and over how many days 100 answers a day were given.
 * It also logs how long the content takes to load. The results are in the log under the tag "Seed".
 */
class SeedActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lessons = intent.getIntExtra("lessons", 0)
        val days = intent.getIntExtra("days", 0)
        thread {
            runBlocking {
                measureLoading()
                seed(application as SpanishPlusApplication, lessons, days)
            }
            Log.i("Seed", "done: $lessons lessons, $days days")
            runOnUiThread(::finishAndRemoveTask)
        }
    }

    private suspend fun seed(app: SpanishPlusApplication, lessonCount: Int, days: Int) {
        val catalog = app.contentRepository.catalog()
        val today = app.time.today()
        val done = catalog.lessons.take(lessonCount)
        val items = done.flatMap { it.newItems }
        val words = items.filter(catalog::canBeReviewed)
        val database = (app.reviewRepository as RoomReviewRepository).database
        database.clearAllTables()
        app.lessonProgressDataStore.updateData {
            LessonProgress(
                introduced = items.toSet(),
                results = (done.flatMap { it.exercises } + words).associateWith { Outcome.CORRECT },
                completed = done.map { it.id }.toSet(),
            )
        }
        app.placementRepository.startFrom(catalog.lessons.first().id)
        // Intervals from 1 to 60 days. About a third of the items are due.
        app.reviewRepository.addMissing(
            words.mapIndexed { index, id ->
                val interval = 1 + index % 60
                ReviewItem(id, today - 90, today - index % 90, today - index % 90 + interval, streak = 3)
            },
        )
        if (words.isNotEmpty()) addHistory(database, words, today, days)
    }

    /** Written directly, because storing tens of thousands of answers one by one would take minutes. */
    private fun addHistory(database: ReviewDatabase, words: List<String>, today: Long, days: Int) {
        val db = database.openHelper.writableDatabase
        db.beginTransaction()
        for (day in today - days until today) {
            for (index in 0 until minOf(ANSWERS_PER_DAY, words.size)) {
                val id = words[((day * ANSWERS_PER_DAY + index) % words.size).toInt()]
                val at = day * DAY_MILLIS + index
                db.execSQL("INSERT INTO review_history VALUES (?, ?, ?, 'GOOD', 1)", arrayOf(id, at, day))
                db.execSQL("INSERT INTO learning_log VALUES (?, ?, ?, 'RECALL', 1, 1, 15, 5)", arrayOf(id, at, day))
            }
        }
        db.setTransactionSuccessful()
        db.endTransaction()
    }

    /** The catalog of the running app stays in memory, so each of these is a second copy. */
    private suspend fun measureLoading() = repeat(5) {
        val runtime = Runtime.getRuntime()
        runtime.gc()
        val before = runtime.totalMemory() - runtime.freeMemory()
        val start = SystemClock.elapsedRealtime()
        val catalog = AssetContentRepository(assets).catalog()
        val millis = SystemClock.elapsedRealtime() - start
        runtime.gc()
        val kilobytes = (runtime.totalMemory() - runtime.freeMemory() - before) / 1024
        Log.i("Seed", "loaded ${catalog.lessons.size} lessons in $millis ms, $kilobytes KB on the heap")
    }

    private companion object {
        const val ANSWERS_PER_DAY = 100
        const val DAY_MILLIS = 86_400_000L
    }
}
