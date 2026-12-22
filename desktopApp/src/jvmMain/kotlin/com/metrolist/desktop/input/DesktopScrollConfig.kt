@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.metrolist.desktop.input

import androidx.compose.foundation.gestures.LocalScrollConfig
import androidx.compose.foundation.gestures.ScrollConfig
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.utils.WheelStep
import com.metrolist.shared.ui.utils.isSmoothWheelClaimed
import com.metrolist.shared.utils.OsUtil
import java.awt.event.MouseWheelEvent

private val WHEEL_LINE_HEIGHT = (100f / 3f).dp

private val PointerEvent.lineWheelEvent: MouseWheelEvent?
    get() =
        (awtEventOrNull as? MouseWheelEvent)?.takeIf {
            type != PointerEventType.PanMove && it.scrollType == MouseWheelEvent.WHEEL_UNIT_SCROLL
        }

internal fun desktopSmoothWheelStep(): WheelStep? =
    if (OsUtil.isWindows) {
        WheelStep { event -> event.lineWheelEvent?.let { it.scrollAmount * WHEEL_LINE_HEIGHT.toPx() } }
    } else {
        null
    }

@Composable
internal fun desktopScrollConfig(): ProvidedValue<*> {
    val platformConfig = LocalScrollConfig.current
    val config = remember(platformConfig) { if (OsUtil.isWindows) FixedStepWheelScrollConfig(platformConfig) else platformConfig }
    return LocalScrollConfig provides config
}

internal class FixedStepWheelScrollConfig(
    private val platformConfig: ScrollConfig,
) : ScrollConfig by platformConfig {
    override fun Density.calculateMouseWheelScroll(
        event: PointerEvent,
        bounds: IntSize,
    ): Offset {
        if (isSmoothWheelClaimed(event)) return Offset.Zero
        val wheel = event.lineWheelEvent ?: return platformConfig.platformWheelScroll(this, event, bounds)
        val delta = event.changes.fold(Offset.Zero) { sum, change -> sum + change.scrollDelta }
        return delta * -(wheel.scrollAmount * WHEEL_LINE_HEIGHT.toPx())
    }
}

private fun ScrollConfig.platformWheelScroll(
    density: Density,
    event: PointerEvent,
    bounds: IntSize,
): Offset = density.calculateMouseWheelScroll(event, bounds)
