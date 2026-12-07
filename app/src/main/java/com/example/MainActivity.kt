package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.example.ui.VocalTunerScreen
import com.example.ui.theme.PaperCream
import com.example.ui.theme.VocalTunerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = PaperCream.toArgb(),
                darkScrim = PaperCream.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = PaperCream.toArgb(),
                darkScrim = PaperCream.toArgb()
            )
        )
        setContent {
            VocalTunerTheme {
                VocalTunerScreen()
            }
        }
    }
}
