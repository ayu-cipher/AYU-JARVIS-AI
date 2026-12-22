package com.example

import com.example.ai.JarvisToolDeclarations
import com.example.core.SecureKeyStore
import com.example.voice.AudioCaptureManager
import com.example.wakeword.WakeWordDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisCoreUnitTest {

    @Test
    fun wakeWord_matchesExactPhraseAndExtractsCommand() {
        val remainder = WakeWordDetector.matchWakePhrase(
            spoken = "Hello AYU Jarvis open YouTube and search Python tutorials",
            configuredPhrase = "Hello AYU Jarvis"
        )
        assertNotNull(remainder)
        assertEquals("open youtube and search python tutorials", remainder)
    }

    @Test
    fun wakeWord_matchesCustomPhraseCaseInsensitive() {
        val remainder = WakeWordDetector.matchWakePhrase(
            spoken = "Hey, computer check battery level",
            configuredPhrase = "hey computer"
        )
        assertEquals("check battery level", remainder)
    }

    @Test
    fun wakeWord_returnsNullWhenPhraseMissing() {
        val remainder = WakeWordDetector.matchWakePhrase(
            spoken = "Open Chrome browser",
            configuredPhrase = "Hello AYU Jarvis"
        )
        assertNull(remainder)
    }

    @Test
    fun keyMask_hidesMiddleCharacters() {
        val masked = SecureKeyStore.maskKey("AIzaSyDUMMY1234567890TEST")
        assertTrue(masked.startsWith("AIza"))
        assertTrue(masked.endsWith("TEST"))
        assertTrue(masked.contains("••••••••"))
    }

    @Test
    fun toolDeclarations_includesExpectedAndroidActions() {
        val decls = JarvisToolDeclarations.buildFunctionDeclarationsJson()
        assertTrue(decls.length() >= 10)
        val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }
        assertTrue(names.contains(JarvisToolDeclarations.ACTION_OPEN_APP))
        assertTrue(names.contains(JarvisToolDeclarations.ACTION_YOUTUBE_SEARCH))
        assertTrue(names.contains(JarvisToolDeclarations.ACTION_CHECK_BATTERY))
        assertTrue(names.contains(JarvisToolDeclarations.ACTION_TOGGLE_FLASHLIGHT))
        assertTrue(names.contains(JarvisToolDeclarations.ACTION_NAVIGATE_SYSTEM))
    }

    @Test
    fun pcmRms_returnsZeroForSilence() {
        val silence = ByteArray(320)
        assertEquals(0f, AudioCaptureManager.computePcmRms(silence, silence.size), 0.0001f)
    }
}
