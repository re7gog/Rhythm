package ru.tguproj.rhythm.ui

/**
 * Multiplatform base class for Compose UI tests.
 * On Android host tests this runs under Robolectric (no emulator required);
 * on iOS tests it runs with Compose Multiplatform's Skiko test harness.
 */
expect abstract class ComposeUiTestBase()
