package com.metrolist.desktop.window

import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState

internal fun setWindowPlacement(
    state: WindowState,
    placement: WindowPlacement,
    setNativePlacement: (WindowPlacement) -> Unit,
) {
    if (state.placement == WindowPlacement.Fullscreen && placement == WindowPlacement.Maximized) {
        setNativePlacement(WindowPlacement.Floating)
    }
    setNativePlacement(placement)
    state.placement = placement
}
