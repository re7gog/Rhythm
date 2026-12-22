package ru.tguproj.rhythm

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.ApplicationLifecycle
import ru.tguproj.rhythm.di.IosAppContainer

fun MainViewController() = ComposeUIViewController {
    val rootComponent = remember {
        IosAppContainer.appGraph.rootComponentFactory.create(
            componentContext = DefaultComponentContext(lifecycle = ApplicationLifecycle()),
        )
    }
    App(rootComponent = rootComponent)
}
