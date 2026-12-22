package ru.tguproj.rhythm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.arkivanov.decompose.retainedComponent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appGraph = (application as RhythmApplication).appGraph
        val rootComponent = retainedComponent { componentContext ->
            appGraph.rootComponentFactory.create(componentContext)
        }

        setContent {
            App(rootComponent = rootComponent)
        }
    }
}
