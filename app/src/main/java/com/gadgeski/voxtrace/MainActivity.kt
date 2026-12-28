package com.gadgeski.voxtrace

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gadgeski.voxtrace.ui.screen.MainScreen
import com.gadgeski.voxtrace.ui.theme.VoxTraceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)
        setContent {
            VoxTraceTheme {
                MainScreen(onOpenFile = {
                    Toast.makeText(this, R.string.open_pending, Toast.LENGTH_SHORT).show()
                })
            }
        }
    }
}
