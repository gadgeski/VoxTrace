package com.gadgeski.voxtrace

import android.content.ContentValues
import android.provider.MediaStore
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import com.gadgeski.voxtrace.audio.Waveform
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaybackTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun control(label: Int) =
        compose.onNodeWithContentDescription(compose.activity.getString(label)).performScrollTo()

    @Test
    fun playPauseSeekRecreateReplayAndReplace() {
        val resolver = compose.activity.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "VoxTrace-test.wav")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values))
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { it.write(silentWav()) }
            val playback = compose.runOnIdle {
                val models = ViewModelProvider(compose.activity)
                models[ImportViewModel::class.java].open(uri)
                models[PlaybackViewModel::class.java]
            }
            val waveform = compose.runOnIdle {
                ViewModelProvider(compose.activity)[ImportViewModel::class.java].waveform
            }
            compose.waitUntil(15_000) { waveform.value is Waveform.Ready }
            val silent = waveform.value as Waveform.Ready
            assertTrue(silent.peaks.isNotEmpty() && silent.peaks.all { it == 0f })
            val state = playback.state
            compose.waitUntil(15_000) { state.value.seekable }
            assertEquals(30_000L, state.value.durationMs)
            control(R.string.play).performClick()
            compose.waitUntil(10_000) { state.value.positionMs > 250 }
            control(R.string.pause).performClick()
            compose.waitUntil(5_000) { !state.value.playing }
            control(R.string.seek).performSemanticsAction(SemanticsActions.SetProgress) { it(12_000f) }
            compose.waitUntil(5_000) { state.value.positionMs in 11_900..12_100 }
            compose.activityRule.scenario.recreate()
            compose.waitUntil(10_000) { state.value.seekable && !state.value.buffering }
            assertTrue(waveform.value === silent)
            assertFalse(state.value.playing)
            assertEquals(12_000L, state.value.positionMs)
            compose.runOnIdle { playback.seek(29_500) }
            control(R.string.play).performClick()
            compose.waitUntil(10_000) { !state.value.playing && state.value.positionMs == 30_000L }
            control(R.string.play).performClick()
            compose.waitUntil(10_000) { state.value.playing && state.value.positionMs in 200..10_000 }
            compose.runOnIdle { ViewModelProvider(compose.activity)[ImportViewModel::class.java].open(uri) }
            compose.waitUntil(10_000) { state.value.seekable && state.value.positionMs == 0L }
            assertFalse(state.value.playing)
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    // 30 seconds of mono PCM16 silence at 8 kHz.
    private fun silentWav(): ByteArray {
        val bytes = 30 * 8_000 * 2
        return ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + bytes)
            put("WAVEfmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(8_000)
            putInt(16_000)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(bytes)
        }.array()
    }
}
