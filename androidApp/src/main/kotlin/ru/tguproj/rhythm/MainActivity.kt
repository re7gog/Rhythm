package ru.tguproj.rhythm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appGraph = (application as RhythmApplication).appGraph
        setContent {
            App(appGraph = appGraph)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    AppContent()
}
