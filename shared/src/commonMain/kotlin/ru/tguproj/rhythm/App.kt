package ru.tguproj.rhythm

import androidx.compose.runtime.Composable
import ru.tguproj.rhythm.ui.root.RootComponent
import ru.tguproj.rhythm.ui.root.RootScreen

@Composable
fun App(rootComponent: RootComponent) {
    RootScreen(component = rootComponent)
}
