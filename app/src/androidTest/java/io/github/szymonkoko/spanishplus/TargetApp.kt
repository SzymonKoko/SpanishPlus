package io.github.szymonkoko.spanishplus

import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.domain.audio.SpeechPlayer

/** The running app, also before a test has an activity. */
internal val targetApp: SpanishPlusApplication
    get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SpanishPlusApplication

internal fun onMainThread(action: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(action)

internal fun SpeechPlayer.stopOnMainThread() = onMainThread(::stop)
