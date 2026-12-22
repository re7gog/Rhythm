package ru.tguproj.rhythm

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.ApplicationLifecycle
import ru.tguproj.rhythm.di.AppGraph
import ru.tguproj.rhythm.di.createAppGraph

private val iosAppGraph: AppGraph by lazy { createAppGraph() }

fun MainViewController() = ComposeUIViewController {
    val rootComponent = remember {
        iosAppGraph.rootComponentFactory.create(
            componentContext = DefaultComponentContext(lifecycle = ApplicationLifecycle()),
        )
    }
    App(rootComponent = rootComponent)
}
