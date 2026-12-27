package io.github.szymonkoko.spanishplus

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import io.github.szymonkoko.spanishplus.ui.SpanishPlusApp
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.theme.SpanishPlusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The volume keys change the volume of the lessons also when nothing is playing.
        volumeControlStream = AudioManager.STREAM_MUSIC
        val app = application as SpanishPlusApplication
        setContent {
            SpanishPlusTheme {
                CompositionLocalProvider(LocalSpeechPlayer provides app.speechPlayer) {
                    SpanishPlusApp(
                        userPreferencesRepository = app.userPreferencesRepository,
                        contentRepository = app.contentRepository,
                        placementRepository = app.placementRepository,
                        lessonProgressRepository = app.lessonProgressRepository,
                        reviewRepository = app.reviewRepository,
                        reviewSchedule = app.reviewSchedule,
                        learningLogRepository = app.learningLogRepository,
                        time = app.time,
                        speechRecognition = app.speechRecognition,
                    )
                }
            }
        }
    }
}
