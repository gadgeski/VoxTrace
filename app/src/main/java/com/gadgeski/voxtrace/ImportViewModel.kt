package com.gadgeski.voxtrace

import android.app.Application
import android.content.ContentResolver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gadgeski.voxtrace.audio.PeakCollector
import com.gadgeski.voxtrace.audio.Waveform
import com.gadgeski.voxtrace.audio.decodePcm
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MediaFile(
    val uri: Uri,
    val name: String?,
    val sizeBytes: Long?,
    val durationMs: Long?,
    val isVideo: Boolean,
)

data class ImportState(
    val file: MediaFile? = null,
    val loading: Boolean = false,
    val error: Int? = null,
)

class ImportViewModel(application: Application) : AndroidViewModel(application) {
    private val resolver = application.contentResolver
    private val mutableState = MutableStateFlow(ImportState())
    val state = mutableState.asStateFlow()

    private val mutableWaveform =
        MutableStateFlow<Waveform>(Waveform.Empty)
    val waveform = mutableWaveform.asStateFlow()
    private var analysis: Job? = null

    private fun analyze(file: MediaFile) {
        analysis?.cancel()
        mutableWaveform.value = Waveform.Loading(null)
        analysis = flow {
            val collector = PeakCollector(file.durationMs)
            var lastPercent: Int? = null
            decodePcm(getApplication(), file.uri) { buffer, format, timeUs ->
                collector.consume(buffer, format, timeUs)
                val percent = collector.percent
                if (percent != lastPercent) {
                    lastPercent = percent
                    emit(Waveform.Loading(percent))
                }
            }
            emit(Waveform.Ready(collector.finish()))
        }.flowOn(Dispatchers.IO)
            .catch { error ->
                if (error !is Exception || error is CancellationException) throw error
                emit(Waveform.Failed)
            }
            .onEach { mutableWaveform.value = it }
            .launchIn(viewModelScope)
    }

    fun pickerUnavailable() {
        mutableState.value = state.value.copy(error = R.string.no_picker)
    }

    fun open(uri: Uri?) {
        val previous = state.value
        if (previous.loading) return
        if (uri == null || uri.scheme != ContentResolver.SCHEME_CONTENT) {
            mutableState.value = previous.copy(error = R.string.read_failed)
            return
        }
        mutableState.value = previous.copy(loading = true, error = null)
        viewModelScope.launch {
            mutableState.value = try {
                val file = withContext(Dispatchers.IO) { readMedia(resolver, uri) }
                analyze(file)
                ImportState(file = file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = when (e) {
                    is MissingAudio -> R.string.no_audio
                    is SecurityException, is IOException -> R.string.read_failed
                    else -> R.string.unsupported
                }
                previous.copy(error = message)
            }
        }
    }
}

private class MissingAudio : Exception()

private fun readMedia(resolver: ContentResolver, uri: Uri): MediaFile {
    var name: String? = null
    var size: Long? = null
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    resolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) name = cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }

    // Inspect the actual tracks without copying the entire file into memory.
    val descriptor = resolver.openAssetFileDescriptor(uri, "r") ?: throw IOException()
    descriptor.use { source ->
        val reader = MediaMetadataRetriever()
        try {
            if (source.declaredLength < 0) {
                reader.setDataSource(source.fileDescriptor)
            } else {
                reader.setDataSource(source.fileDescriptor, source.startOffset, source.declaredLength)
            }
            val video = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            if (reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != "yes") {
                if (video) throw MissingAudio()
                throw IllegalArgumentException("No media tracks")
            }
            val duration = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.takeIf { it >= 0 }
            return MediaFile(
                uri, name, size?.takeIf { it >= 0 } ?: source.length.takeIf { it >= 0 },
                duration, video,
            )
        } finally {
            reader.release()
        }
    }
}
