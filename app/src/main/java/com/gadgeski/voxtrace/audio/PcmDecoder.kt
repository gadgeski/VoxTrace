package com.gadgeski.voxtrace.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class PcmFormat(val rate: Int, val channels: Int, val encoding: Int) {
    init {
        require(rate > 0 && channels > 0)
    }
}

private fun MediaFormat.pcm() = PcmFormat(
    getInteger(MediaFormat.KEY_SAMPLE_RATE),
    getInteger(MediaFormat.KEY_CHANNEL_COUNT),
    if (containsKey(MediaFormat.KEY_PCM_ENCODING)) getInteger(MediaFormat.KEY_PCM_ENCODING)
    else AudioFormat.ENCODING_PCM_16BIT,
)

// The buffer belongs to the decoder and is valid only during consume().
internal suspend fun decodePcm(
    context: Context,
    uri: Uri,
    consume: suspend (ByteBuffer, PcmFormat, Long) -> Unit,
) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        val track = (0 until extractor.trackCount).first {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        }
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
        if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
            val pcm = format.pcm()
            var buffer = ByteBuffer.allocateDirect(64 * 1024).order(ByteOrder.nativeOrder())
            while (extractor.sampleTime >= 0) {
                currentCoroutineContext().ensureActive()
                val size = extractor.sampleSize
                require(size in 0..MAX_PACKET_BYTES)
                if (size > buffer.capacity()) {
                    buffer = ByteBuffer.allocateDirect(size.toInt()).order(ByteOrder.nativeOrder())
                }
                buffer.clear()
                val bytes = extractor.readSampleData(buffer, 0)
                if (bytes < 0) break
                buffer.position(0).limit(bytes)
                consume(buffer, pcm, extractor.sampleTime)
                if (!extractor.advance()) break
            }
        } else {
            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                codec.decode(extractor, consume)
            } finally {
                codec.release()
            }
        }
    } finally {
        extractor.release()
    }
}

private const val MAX_PACKET_BYTES = 4L * 1024 * 1024
private const val WAIT_US = 10_000L

private suspend fun MediaCodec.decode(
    extractor: MediaExtractor,
    consume: suspend (ByteBuffer, PcmFormat, Long) -> Unit,
) {
    val info = MediaCodec.BufferInfo()
    var inputEnded = false
    var pcm: PcmFormat? = null
    var idleCycles = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        var fed = false
        if (!inputEnded) {
            val index = dequeueInputBuffer(0)
            if (index >= 0) {
                val buffer = requireNotNull(getInputBuffer(index))
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) {
                    queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputEnded = true
                } else {
                    queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
                fed = true
            }
        }
        val index = dequeueOutputBuffer(info, if (fed) 0 else WAIT_US)
        when {
            index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> pcm = outputFormat.pcm()
            index >= 0 -> {
                try {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        val buffer = requireNotNull(getOutputBuffer(index))
                        buffer.position(info.offset).limit(info.offset + info.size)
                        consume(buffer.order(ByteOrder.nativeOrder()), pcm ?: outputFormat.pcm(), info.presentationTimeUs)
                    }
                } finally {
                    releaseOutputBuffer(index, false)
                }
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
        idleCycles = if (!fed && index == MediaCodec.INFO_TRY_AGAIN_LATER) idleCycles + 1 else 0
        check(idleCycles < 1000) { "Decoder stalled" }
    }
}
