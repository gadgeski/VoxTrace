package com.gadgeski.voxtrace

import android.media.AudioFormat
import com.gadgeski.voxtrace.audio.PcmFormat
import com.gadgeski.voxtrace.audio.PeakCollector
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeakCollectorTest {
    private val mono = PcmFormat(8000, 1, AudioFormat.ENCODING_PCM_16BIT)

    @Test
    fun rightChannelAndNegativeFullScaleArePreserved() {
        val collector = PeakCollector(1000)
        val bytes = ByteBuffer.allocate(8000 * 4)
        bytes.putShort(4000 * 4 + 2, Short.MIN_VALUE)
        collector.consume(bytes, mono.copy(channels = 2), 0)
        val peaks = collector.finish()
        assertEquals(1f, peaks.max(), 0f)
        assertEquals(1, peaks.count { it > 0 })
        assertTrue(kotlin.math.abs(peaks.size / 2 - peaks.indexOfFirst { it == 1f }) <= 1)
    }

    @Test
    fun gapsAndPeaksSurviveCompactionWithoutDuration() {
        val collector = PeakCollector(null)
        val bytes = ByteBuffer.allocate(2).putShort(0, 16384)
        collector.consume(bytes, mono, 0)
        bytes.rewind()
        collector.consume(bytes, mono, 14_400_000_000L)
        val peaks = collector.finish()
        assertTrue(peaks.size in 2..4096)
        assertEquals(0.5f, peaks.first(), 0f)
        assertEquals(0.5f, peaks.last(), 0f)
        assertEquals(2, peaks.count { it != 0f })
    }

    @Test
    fun floatingPointAndUnsignedPcmAreNormalized() {
        val collector = PeakCollector(2000)
        collector.consume(ByteBuffer.wrap(byteArrayOf(-128, 64)), mono.copy(encoding = AudioFormat.ENCODING_PCM_8BIT), 0)
        collector.consume(ByteBuffer.allocate(4).putFloat(0, -0.75f), mono.copy(encoding = AudioFormat.ENCODING_PCM_FLOAT), 1_000_000)
        val peaks = collector.finish()
        assertEquals(0.5f, peaks.first(), 0f)
        assertEquals(0.75f, peaks.max(), 0f)
        assertEquals(50, collector.percent)
    }
}
