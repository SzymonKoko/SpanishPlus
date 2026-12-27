package io.github.szymonkoko.spanishplus

import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.audio.DeviceVoice
import io.github.szymonkoko.spanishplus.domain.audio.Playback
import io.github.szymonkoko.spanishplus.domain.audio.Utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Plays real clips. It shows that Android decodes them to the end, not how they sound. */
@RunWith(AndroidJUnit4::class)
class AndroidSpeechPlayerTest {
    /** Since Android 15 only an app with a visible activity gets the audio focus. */
    @get:Rule
    val activity = ActivityScenarioRule(MainActivity::class.java)

    private val player = targetApp.speechPlayer
    private val catalog = runBlocking { targetApp.contentRepository.catalog() }
    private val hello = listOf((catalog.item("phrase.hola") as TextItem).utterance)
    private val dialogue = (catalog.item("dialogue.plans") as Dialogue).utterances

    private fun play(utterances: List<Utterance>, slow: Boolean = false) =
        onMainThread { player.play(utterances, slow) }

    private fun waitFor(playback: Playback) = runBlocking { withTimeout(10_000) { player.playback.first { it == playback } } }

    @After
    fun stop() = player.stopOnMainThread()

    @Test
    fun aClipPlaysToTheEndAtBothSpeeds() = listOf(false, true).forEach { slow ->
        play(hello, slow)
        waitFor(Playback.Playing(hello))
        waitFor(Playback.Idle)
    }

    @Test
    fun aNewRequestReplacesTheOldOne() {
        play(dialogue)
        waitFor(Playback.Playing(dialogue))
        play(hello)
        waitFor(Playback.Playing(hello))
        waitFor(Playback.Idle)
    }

    @Test
    fun aMissingClipIsReportedAndTheNextOnePlays() {
        val missing = listOf(Utterance("hola", AudioReference.Bundled("audio.missing")))
        play(missing)
        waitFor(Playback.Failed(missing))
        play(hello)
        waitFor(Playback.Playing(hello))
        waitFor(Playback.Idle)
    }

    /** The answer depends on the emulator image. What matters is that there is one and nothing waits forever. */
    @Test
    fun theSearchForADeviceVoiceEnds() {
        onMainThread(player::checkDeviceVoice)
        val voice = runBlocking {
            withTimeout(15_000) { player.deviceVoice.first { it != DeviceVoice.NOT_CHECKED && it != DeviceVoice.CHECKING } }
        }
        val text = listOf(Utterance("hola", AudioReference.Unavailable))
        play(text)
        if (voice == DeviceVoice.READY) {
            waitFor(Playback.Playing(text))
            waitFor(Playback.Idle)
        } else {
            waitFor(Playback.Failed(text))
        }
    }
}
