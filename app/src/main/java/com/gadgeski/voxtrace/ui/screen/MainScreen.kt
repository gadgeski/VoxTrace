package com.gadgeski.voxtrace.ui.screen

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gadgeski.voxtrace.ImportState
import com.gadgeski.voxtrace.MediaFile
import com.gadgeski.voxtrace.PlaybackState
import com.gadgeski.voxtrace.R
import com.gadgeski.voxtrace.audio.Waveform
import com.gadgeski.voxtrace.ui.theme.VoxTraceTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val panelShape = RoundedCornerShape(16.dp)
private val buttonShape = RoundedCornerShape(12.dp)

@Composable
fun MainScreen(
    state: ImportState,
    waveform: Waveform,
    playback: PlaybackState,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenFile: () -> Unit,
) {
    var voice by rememberSaveable { mutableStateOf(true) }
    var noise by rememberSaveable { mutableStateOf(true) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Header()
                Spacer(Modifier.height(20.dp))
                WaveformPanel(state.file, waveform, playback, onSeek)
                Spacer(Modifier.height(14.dp))
                state.error?.let { message ->
                    Text(
                        stringResource(message),
                        Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onOpenFile, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    enabled = !state.loading, shape = buttonShape,
                ) {
                    Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(21.dp))
                    Spacer(Modifier.width(10.dp))
                    val action = when {
                        state.loading -> R.string.loading
                        state.file != null -> R.string.change_file
                        else -> R.string.open_file
                    }
                    Text(stringResource(action))
                }
                SectionTitle(R.string.processing)
                Surface(shape = panelShape) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Effect(R.drawable.ic_voice, R.string.voice, voice) { voice = it }
                        HorizontalDivider()
                        Effect(R.drawable.ic_noise, R.string.noise, noise) { noise = it }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {}, enabled = false, shape = buttonShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    ),
                ) {
                    Text(stringResource(R.string.process))
                }
                SectionTitle(R.string.compare)
                PlaybackPanel(
                    playback, state.file != null && !state.loading, onToggle, onSeek,
                )
            }
        }
    }
}

@Composable
private fun Header() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_noise), null, Modifier.size(34.dp), tint = colors.primary)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        Icon(painterResource(R.drawable.ic_shield), null, Modifier.size(16.dp), tint = colors.primary)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.local), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        stringResource(title), Modifier.padding(top = 22.dp, bottom = 10.dp),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun Effect(icon: Int, label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val colors = MaterialTheme.colorScheme
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = if (checked) colors.primary else colors.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun PlaybackPanel(
    playback: PlaybackState,
    enabled: Boolean,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).background(colors.surface, buttonShape).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(R.string.original, R.string.processed).forEach { label ->
                TextButton(
                    {}, Modifier.weight(1f), enabled = false, shape = buttonShape,
                    colors = ButtonDefaults.textButtonColors(
                        disabledContentColor = if (enabled && label == R.string.original) {
                            colors.primary
                        } else colors.onSurfaceVariant.copy(alpha = 0.8f),
                        disabledContainerColor = if (label == R.string.original) colors.surfaceVariant else colors.surface,
                    ),
                ) { Text(stringResource(label)) }
            }
        }
        Spacer(Modifier.width(12.dp))
        FilledIconButton(onToggle, Modifier.size(52.dp), enabled = enabled) {
            val action = when {
                playback.failed -> R.string.retry
                playback.playing -> R.string.pause
                else -> R.string.play
            }
            Icon(
                painterResource(if (playback.playing) R.drawable.ic_pause else R.drawable.ic_play),
                stringResource(action),
            )
        }
    }
    if (enabled) {
        if (playback.failed) {
            Text(
                stringResource(R.string.play_failed),
                Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.error,
            )
        } else {
            PlaybackTimeline(playback, onSeek)
        }
    }
    Spacer(Modifier.height(12.dp))
    OutlinedButton(
        onClick = {}, enabled = false, shape = buttonShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.8f),
        ),
    ) {
        Icon(painterResource(R.drawable.ic_download), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.save))
    }
}

@Composable
private fun PlaybackTimeline(playback: PlaybackState, onSeek: (Long) -> Unit) {
    val duration = playback.durationMs
    var preview by remember(duration) { mutableStateOf<Float?>(null) }
    val position = preview?.toLong() ?: playback.positionMs
    val description = stringResource(R.string.seek)
    val elapsed = formatDuration(position)
    Slider(
        value = position.toFloat(),
        onValueChange = { preview = it },
        onValueChangeFinished = {
            preview?.let { onSeek(it.toLong()) }
            preview = null
        },
        enabled = playback.seekable,
        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant),
        valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = description
            stateDescription = elapsed
        },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val label = MaterialTheme.typography.labelSmall
        Text(elapsed, style = label, color = MaterialTheme.colorScheme.primary)
        if (playback.buffering) Text(stringResource(R.string.preparing), style = label)
        Text(if (duration > 0) formatDuration(duration) else "--:--", style = label)
    }
}

@Composable
private fun WaveformPanel(
    file: MediaFile?,
    waveform: Waveform,
    playback: PlaybackState,
    onSeek: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.labelSmall
    Surface(Modifier.border(1.dp, colors.outlineVariant, panelShape), shape = panelShape) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.waveform), Modifier.weight(1f), color = colors.primary, style = label)
                val status = when (waveform) {
                    Waveform.Empty -> stringResource(R.string.sample)
                    is Waveform.Loading -> waveform.percent?.let { stringResource(R.string.wave_progress, it) }
                        ?: stringResource(R.string.analyzing)
                    Waveform.Failed -> stringResource(R.string.wave_failed)
                    is Waveform.Ready -> if (playback.seekable) stringResource(R.string.wave_seek) else ""
                }
                Text(status, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            WaveformCanvas(
                waveform, playback, onSeek,
                Modifier.fillMaxWidth().padding(vertical = 12.dp).height(96.dp),
            )
            if (file != null) {
                FileDetails(file)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("00:00", style = label)
                    Text("--:--", style = label, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun FileDetails(file: MediaFile) {
    val context = LocalContext.current
    val duration = file.durationMs?.let { formatDuration(it) }
        ?: stringResource(R.string.unknown_duration)
    val size = file.sizeBytes?.let { Formatter.formatFileSize(context, it) }
        ?: stringResource(R.string.unknown_size)
    val type = stringResource(if (file.isVideo) R.string.video else R.string.audio)
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            file.name ?: stringResource(R.string.unknown_name),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.media_info, type, duration, size),
            Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

internal fun formatDuration(milliseconds: Long): String {
    val seconds = milliseconds / 1000
    val minutes = seconds / 60
    return if (minutes >= 60) {
        String.format(Locale.ROOT, "%d:%02d:%02d", minutes / 60, minutes % 60, seconds % 60)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds % 60)
    }
}

@Composable
private fun WaveformCanvas(
    waveform: Waveform,
    playback: PlaybackState,
    onSeek: (Long) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val duration = playback.durationMs
    val seek = if (waveform is Waveform.Ready && playback.seekable && duration > 0) {
        Modifier.pointerInput(duration, onSeek) {
            detectTapGestures { offset ->
                onSeek((offset.x / size.width * duration).toLong())
            }
        }
    } else Modifier
    Canvas(modifier.then(seek)) {
        val grid = colors.outlineVariant.copy(alpha = 0.65f)
        for (i in 0..12) {
            val x = size.width * i / 12
            drawLine(grid, Offset(x, 0f), Offset(x, size.height))
        }
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(grid, Offset(0f, y), Offset(size.width, y))
        }
        val progress = if (duration > 0) (playback.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
        if (waveform is Waveform.Ready) {
            val peaks = waveform.peaks
            val bars = (size.width / 2.5.dp.toPx()).toInt().coerceIn(1, peaks.size)
            repeat(bars) { i ->
                var peak = 0f
                for (j in i * peaks.size / bars until (i + 1) * peaks.size / bars) {
                    peak = maxOf(peak, peaks[j])
                }
                val t = (i + 0.5f) / bars
                val x = t * size.width
                val h = center.y * 0.95f * kotlin.math.sqrt(peak)
                drawLine(
                    colors.primary.copy(alpha = if (t < progress) 1f else 0.55f),
                    Offset(x, center.y - h), Offset(x, center.y + h),
                    1.6.dp.toPx(), StrokeCap.Round,
                )
            }
            val cursor = size.width * progress
            drawLine(colors.onSurface, Offset(cursor, 0f), Offset(cursor, size.height), 1.5.dp.toPx())
            return@Canvas
        }
        if (waveform != Waveform.Empty) {
            drawLine(grid, Offset(0f, center.y), Offset(size.width, center.y))
            if (waveform is Waveform.Loading && waveform.percent != null) {
                drawLine(colors.primary, Offset(0f, center.y), Offset(size.width * waveform.percent / 100, center.y), 2.dp.toPx())
            }
            return@Canvas
        }
        val brush = Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.35f), colors.primary,
            colors.primary, colors.primary.copy(alpha = 0.35f)))
        val count = (size.width / 3.dp.toPx()).toInt().coerceAtLeast(1)
        repeat(count) { index ->
            val t = (index + 0.5f) / count
            val x = t * size.width
            val envelope = abs(sin(t * 16f) * sin(t * 3.14f))
            val height = center.y * (0.04f + envelope * (0.32f + 0.6f * abs(sin(index * 7.1f))))
            drawLine(brush, Offset(x, center.y - height), Offset(x, center.y + height), 1.6.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Preview(locale = "ja", widthDp = 390, heightDp = 844)
@Composable
private fun MainScreenPreview() {
    VoxTraceTheme { MainScreen(ImportState(), Waveform.Empty, PlaybackState(), {}, {}, {}) }
}
