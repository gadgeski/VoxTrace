package com.gadgeski.voxtrace.audio

import android.media.AudioFormat
import java.nio.ByteBuffer
import kotlin.math.abs

sealed interface Waveform {
    data object Empty : Waveform
    data class Loading(val percent: Int?) : Waveform

    data class Ready(val peaks: FloatArray) : Waveform {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Ready) return false

            return peaks.contentEquals(other.peaks)
        }

        override fun hashCode(): Int {
            return peaks.contentHashCode()
        }
    }

    data object Failed : Waveform
}

// Keep at most 16 KiB of peaks. If duration is unknown or too short, merge
// adjacent intervals in place. Timestamps retain silent gaps in video tracks.
internal class PeakCollector(durationMs: Long?) {
    private val peaks = FloatArray(4096)
    private val durationUs = durationMs?.takeIf { it in 1..Long.MAX_VALUE / 1_000_000 }?.times(1000L) ?: 0L
    private var intervalUs = maxOf(1L, (durationUs + peaks.lastIndex) / peaks.size)
    private var endUs = 0L

    val percent: Int?
        get() = if (durationUs > 0) (100.0 * endUs / durationUs).toInt().coerceIn(0, 99) else null

    fun consume(buffer: ByteBuffer, format: PcmFormat, timeUs: Long) {
        val frameBytes = format.channels * when (format.encoding) {
            AudioFormat.ENCODING_PCM_8BIT -> 1
            AudioFormat.ENCODING_PCM_16BIT -> 2
            AudioFormat.ENCODING_PCM_FLOAT -> 4
            else -> error("Unsupported PCM encoding")
        }
        val frames = buffer.remaining() / frameBytes
        if (frames == 0) return
        require(timeUs < Long.MAX_VALUE / 1024)
        val start = timeUs.coerceAtLeast(0L)
        endUs = maxOf(endUs, start + (frames * 1_000_000L + format.rate - 1) / format.rate)
        while (endUs > intervalUs * peaks.size) {
            for (i in 0 until peaks.size / 2) peaks[i] = maxOf(peaks[2 * i], peaks[2 * i + 1])
            peaks.fill(0f, peaks.size / 2)
            intervalUs *= 2
        }
        var frame = 0
        while (frame < frames) {
            val index = ((start + frame * 1_000_000L / format.rate) / intervalUs).toInt()
            val untilBoundary = (index + 1) * intervalUs - start
            val next = minOf(frames.toLong(), (untilBoundary * format.rate + 999_999) / 1_000_000).toInt()
            var peak = peaks[index]
            repeat((next - frame) * format.channels) {
                val amplitude = when (format.encoding) {
                    AudioFormat.ENCODING_PCM_8BIT -> abs((buffer.get().toInt() and 255) - 128) / 128f
                    AudioFormat.ENCODING_PCM_16BIT -> abs(buffer.short.toInt()) / 32768f
                    else -> abs(buffer.float)
                }
                if (amplitude > peak) peak = amplitude.coerceAtMost(1f)
            }
            peaks[index] = peak
            frame = next
        }
    }

    fun finish(): FloatArray {
        check(endUs > 0)
        val count = (maxOf(durationUs, endUs) + intervalUs - 1) / intervalUs
        return peaks.copyOf(count.toInt())
    }
}
