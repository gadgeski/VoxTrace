package com.gadgeski.voxtrace

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.gadgeski.voxtrace.ui.screen.MainScreen
import com.gadgeski.voxtrace.ui.theme.VoxTraceTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[ImportViewModel::class.java] }
    private val playback by lazy { ViewModelProvider(this)[PlaybackViewModel::class.java] }
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) model.open(it.data?.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    model.state.collect { imported ->
                        if (imported.loading) playback.release()
                        else imported.file?.let(playback::load)
                    }
                } finally {
                    playback.release()
                }
            }
        }
        setContent {
            VoxTraceTheme {
                MainScreen(
                    state = model.state.collectAsState().value,
                    waveform = model.waveform.collectAsState().value,
                    playback = playback.state.collectAsState().value,
                    onToggle = playback::toggle,
                    onSeek = playback::seek,
                    onOpenFile = ::pickFile,
                )
            }
        }
    }

    private fun pickFile() {
        playback.pause()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("audio/*", "video/*"))
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        }
        try {
            picker.launch(intent)
        } catch (_: ActivityNotFoundException) {
            model.pickerUnavailable()
        }
    }
}
