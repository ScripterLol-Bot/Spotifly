package com.metrolist.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add
import com.metrolist.shared.generated.resources.create_playlist
import com.metrolist.shared.ui.navigation.Screen
import org.jetbrains.compose.resources.stringResource

internal val LocalSpotiflyProfile = compositionLocalOf<(@Composable (Modifier) -> Unit)?> { null }
internal val LocalPlaylistRequest = compositionLocalOf<MutableState<Boolean>?> { null }

@Composable
internal fun SpotiflyPhoneLayout(
    modifier: Modifier,
    screens: List<Screen>,
    selected: Screen,
    visible: Boolean,
    onSelect: (Screen) -> Unit,
    onHeight: (Dp) -> Unit,
    itemModifier: (Screen) -> Modifier,
    content: @Composable () -> Unit,
) {
    val request = remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val base = if (dark) Color.Black else Color.White
    val ink = if (dark) Color.White else Color.Black
    val muted = if (dark) Color(0xFFBBBBBB) else Color(0xFF484848)
    val fade = remember(base) {
        Brush.verticalGradient(
            0f to base.copy(alpha = 0.25f),
            0.19f to base.copy(alpha = 0.78f),
            0.55f to base.copy(alpha = 0.96f),
            1f to base,
        )
    }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalPlaylistRequest provides request,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            content = content,
        )
        Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { onHeight(with(density) { it.height.toDp() }) }) {
            if (visible) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(fade).navigationBarsPadding()
                        .padding(horizontal = 2.dp).selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (screen in screens + Screen.History) {
                        val active = screen == selected
                        val icon = (if (active) screen.iconFilled else screen.icon) ?: screen.icon ?: continue
                        val label = screen.labelRes ?: continue
                        PhoneAction(
                            icon, stringResource(label), if (active) ink else muted,
                            itemModifier(screen).selectable(active, role = Role.Tab) { onSelect(screen) },
                            active,
                        )
                    }
                    if (Screen.Library in screens) {
                        val create = stringResource(Res.string.create_playlist)
                        PhoneAction(
                            SpotiflyIcons.add, stringResource(Res.string.add), muted,
                            Modifier.clickable(onClickLabel = create, role = Role.Button) {
                                request.value = true
                                if (selected != Screen.Library) onSelect(Screen.Library)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.PhoneAction(icon: ImageVector, label: String, tint: Color, action: Modifier, active: Boolean = false) {
    val ms = if (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled()) 180 else 0
    val emphasis = animateFloatAsState(if (active) 1f else 0f, tween(ms), label = "Selected tab")
    val color = animateColorAsState(tint, tween(ms), label = "Tab color")
    Column(
        modifier = Modifier.weight(1f).then(action).heightIn(min = 62.dp).padding(top = 9.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(25.dp).graphicsLayer {
            scaleX = 1f + emphasis.value * .07f
            scaleY = scaleX
            translationY = -1.dp.toPx() * emphasis.value
        }, tint = color.value)
        Text(label, color = color.value, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
