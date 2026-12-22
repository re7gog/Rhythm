package ru.tguproj.rhythm

import androidx.compose.ui.window.ComposeUIViewController
import ru.tguproj.rhythm.di.AppGraph
import ru.tguproj.rhythm.di.createAppGraph

private val iosAppGraph: AppGraph by lazy { createAppGraph() }

fun MainViewController() = ComposeUIViewController {
    App(appGraph = iosAppGraph)
}
