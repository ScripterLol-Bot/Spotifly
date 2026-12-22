/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val MetrolistShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(20.dp),
    ).run {
        copy(
            extraSmall = extraSmall.morphSafe(),
            small = small.morphSafe(),
            medium = medium.morphSafe(),
            large = large.morphSafe(),
            extraLarge = extraLarge.morphSafe(),
            largeIncreased = largeIncreased.morphSafe(),
            extraLargeIncreased = extraLargeIncreased.morphSafe(),
            extraExtraLarge = extraExtraLarge.morphSafe(),
        )
    }

private val EnhancedSmallThumbnailShape = RoundedCornerShape(3.dp)
private val EnhancedThumbnailShape = RoundedCornerShape(5.dp)
private val EnhancedAlbumArtShape = RoundedCornerShape(6.dp)

object ComponentShapes {
    val CardShape = RoundedCornerShape(6.dp)
    val BottomSheetShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    val SmallThumbnailShape = EnhancedSmallThumbnailShape
    val ThumbnailShape = EnhancedThumbnailShape
    val AlbumArtShape = EnhancedAlbumArtShape
    val MenuExteriorShape = RoundedCornerShape(16.dp)
    val MenuGroupShape = RoundedCornerShape(10.dp)
    val MenuItemShape = RoundedCornerShape(8.dp)
    val SearchExteriorCornerRadius = 6.dp
    val SearchItemCornerRadius = 6.dp
}

fun gridCellShape(): RoundedCornerShape = EnhancedThumbnailShape

fun gridCellInset(): Dp = 4.dp
