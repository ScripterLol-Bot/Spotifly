/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.awt.Image
import java.awt.Taskbar

internal object MacDockIcon {
    private val lock = Any()
    private var image: Image? = null

    fun set(
        painter: Painter,
        density: Density,
        layoutDirection: LayoutDirection,
    ) {
        synchronized(lock) {
            runCatching {
                val newImage = painter.toAwtImage(density, layoutDirection)
                image = newImage
                apply(newImage)
            }.onFailure(::logFailure)
        }
    }

    fun restore() {
        synchronized(lock) {
            val current = image ?: return
            runCatching { apply(current) }.onFailure(::logFailure)
        }
    }

    private fun apply(image: Image) {
        if (Taskbar.isTaskbarSupported()) {
            val taskbar = Taskbar.getTaskbar()
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                taskbar.setIconImage(image)
            }
        }
    }

    private fun logFailure(error: Throwable) {
        AppLogger.warning("Main", "Failed to update macOS Dock icon", error)
    }
}
