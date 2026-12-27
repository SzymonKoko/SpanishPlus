package io.github.szymonkoko.spanishplus.domain.audio

import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceVoiceTest {
    private fun voice(tag: String, needsNetwork: Boolean = false, installed: Boolean = true) =
        VoiceInfo(tag, needsNetwork, installed)

    private fun found(vararg voices: VoiceInfo) = deviceVoiceFor("es-ES", voices.toList())

    @Test
    fun `an installed offline voice for the exact variety is ready`() {
        assertEquals(DeviceVoice.READY, found(voice("pl-PL"), voice("es-ES", needsNetwork = true), voice("es-ES")))
    }

    @Test
    fun `a voice that needs a server is never used silently`() {
        assertEquals(DeviceVoice.NEEDS_NETWORK, found(voice("es-ES", needsNetwork = true)))
    }

    @Test
    fun `another variety, a missing download, or no voice at all is not enough`() {
        assertEquals(DeviceVoice.NOT_INSTALLED, found(voice("es-US"), voice("es-MX")))
        assertEquals(DeviceVoice.NOT_INSTALLED, found(voice("es-ES", installed = false)))
        assertEquals(DeviceVoice.NOT_INSTALLED, found())
    }

    @Test
    fun `clips play on every phone, other text only with a ready voice`() {
        val clip = Utterance("hola", AudioReference.Bundled("audio.hola"))
        val text = Utterance("adiós", AudioReference.Unavailable)
        DeviceVoice.entries.forEach { voice ->
            assertTrue("$voice", voice.canPlay(listOf(clip)))
            assertEquals("$voice", voice == DeviceVoice.READY, voice.canPlay(listOf(clip, text)))
            assertFalse("$voice", voice.canPlay(emptyList()))
        }
    }
}
