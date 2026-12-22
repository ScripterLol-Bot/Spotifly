@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.player.asStaticShape
import com.metrolist.shared.ui.theme.morphSafe

internal fun ToggleButtonShapes.withStaticCorners(): ToggleButtonShapes =
    copy(
        shape = shape.asStaticShape(),
        pressedShape = pressedShape.asStaticShape(),
        checkedShape = checkedShape.asStaticShape(),
    )

@Composable
internal fun playerGroupButtonShapes(
    leading: Boolean,
    trailing: Boolean,
): ToggleButtonShapes =
    when {
        leading && trailing -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes(
                shape = CircleShape,
                pressedShape = CircleShape,
                checkedShape = CircleShape,
            )
        }

        leading -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes()
        }

        trailing -> {
            ButtonGroupDefaults.connectedTrailingButtonShapes()
        }

        else -> {
            ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
    }.morphSafe()

internal fun playerGroupButtonWidth(height: Dp): Dp = height + 8.dp

@Composable
fun PlayerGroupToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leading: Boolean,
    trailing: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val monochrome = usesAdaptiveMonochromePlayerControls()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue =
            when {
                !checked -> playerInactiveControlContainerColor()
                monochrome -> playerAccentContainerColor()
                else -> MaterialTheme.colorScheme.secondary
            },
        animationSpec = colorSpec,
    )
    val contentColor by animateColorAsState(
        targetValue =
            when {
                !checked -> playerControlContentColor()
                monochrome -> playerOnAccentContentColor()
                else -> MaterialTheme.colorScheme.onSecondary
            },
        animationSpec = colorSpec,
    )
    key(leading, trailing) {
        ToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier.height(height),
            enabled = enabled,
            shapes = playerGroupButtonShapes(leading, trailing),
            colors =
                ToggleButtonDefaults.colors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                    checkedContainerColor = containerColor,
                    checkedContentColor = contentColor,
                ),
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}
