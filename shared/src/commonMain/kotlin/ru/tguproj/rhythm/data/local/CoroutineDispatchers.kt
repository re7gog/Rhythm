package ru.tguproj.rhythm.data.local

import kotlinx.coroutines.CoroutineDispatcher

expect val platformIoDispatcher: CoroutineDispatcher

data class CoroutineDispatchers(
    val io: CoroutineDispatcher,
    val mainImmediate: CoroutineDispatcher,
    val default: CoroutineDispatcher,
)
