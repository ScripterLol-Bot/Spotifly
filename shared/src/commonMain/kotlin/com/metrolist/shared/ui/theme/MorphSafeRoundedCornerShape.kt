/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp

class MorphSafeRoundedCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = MorphSafeRoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline =
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) {
            Outline.Rectangle(size.toRect())
        } else {
            val ltr = layoutDirection == LayoutDirection.Ltr
            Outline.Rounded(
                RoundRect(
                    rect = size.toRect(),
                    topLeft = CornerRadius(if (ltr) topStart else topEnd),
                    topRight = CornerRadius(if (ltr) topEnd else topStart),
                    bottomRight = CornerRadius(if (ltr) bottomEnd else bottomStart),
                    bottomLeft = CornerRadius(if (ltr) bottomStart else bottomEnd),
                ),
            )
        }

    override fun lerp(
        other: Any?,
        t: Float,
    ): Any? {
        val stop: CornerBasedShape =
            when (other) {
                is MorphSafeRoundedCornerShape -> other

                is RoundedCornerShape -> other

                null, RectangleShape -> ZeroCorners

                else -> return null
            }
        return MorphSafeRoundedCornerShape(
            topStart = NonNegativeLerpCornerSize(topStart, stop.topStart, t),
            topEnd = NonNegativeLerpCornerSize(topEnd, stop.topEnd, t),
            bottomEnd = NonNegativeLerpCornerSize(bottomEnd, stop.bottomEnd, t),
            bottomStart = NonNegativeLerpCornerSize(bottomStart, stop.bottomStart, t),
        )
    }

    override fun equals(other: Any?): Boolean =
        this === other ||
            (
                other is MorphSafeRoundedCornerShape &&
                    topStart == other.topStart &&
                    topEnd == other.topEnd &&
                    bottomEnd == other.bottomEnd &&
                    bottomStart == other.bottomStart
            )

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        return result
    }

    override fun toString(): String =
        "MorphSafeRoundedCornerShape(topStart = $topStart, topEnd = $topEnd, bottomEnd = $bottomEnd, " +
            "bottomStart = $bottomStart)"
}

private val ZeroCorners = RoundedCornerShape(0f)

private data class NonNegativeLerpCornerSize(
    val start: CornerSize,
    val stop: CornerSize,
    val fraction: Float,
) : CornerSize {
    override fun toPx(
        shapeSize: Size,
        density: Density,
    ): Float = lerp(start.toPx(shapeSize, density), stop.toPx(shapeSize, density), fraction).coerceAtLeast(0f)
}

fun Shape.morphSafe(): Shape =
    if (this is RoundedCornerShape) MorphSafeRoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart) else this

fun CornerBasedShape.morphSafe(): CornerBasedShape =
    if (this is RoundedCornerShape) MorphSafeRoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart) else this

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun ToggleButtonShapes.morphSafe(): ToggleButtonShapes =
    copy(shape = shape.morphSafe(), pressedShape = pressedShape.morphSafe(), checkedShape = checkedShape.morphSafe())
