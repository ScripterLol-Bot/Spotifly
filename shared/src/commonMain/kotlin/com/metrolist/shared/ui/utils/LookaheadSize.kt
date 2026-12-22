package com.metrolist.shared.ui.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.approachLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrain

fun Modifier.measureAtLookaheadSize(): Modifier =
    approachLayout(isMeasurementApproachInProgress = { false }) { measurable, constraints ->
        val placeable = measurable.measure(Constraints.fixed(lookaheadSize.width, lookaheadSize.height))
        val size = constraints.constrain(lookaheadSize)
        layout(size.width, size.height) { placeable.place(0, 0) }
    }
