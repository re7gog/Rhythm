package ru.tguproj.rhythm

import android.app.Application
import ru.tguproj.rhythm.di.AppGraph
import ru.tguproj.rhythm.di.createAppGraph

class RhythmApplication : Application() {
    val appGraph: AppGraph by lazy(LazyThreadSafetyMode.NONE) {
        createAppGraph(this)
    }
}
