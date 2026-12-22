package com.metrolist.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import javax.swing.RootPaneContainer

@Composable
internal fun ClearWindowContentOnDispose(window: RootPaneContainer?) {
    if (window == null) return
    DisposableEffect(window) {
        onDispose {
            window.contentPane.removeAll()
        }
    }
}
