@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.wrapped

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.wrapped_home_body
import com.metrolist.shared.generated.resources.wrapped_home_card_dismissed
import com.metrolist.shared.generated.resources.wrapped_home_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.rememberArtworkShapeRotation
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.utils.toPolygonShape
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
internal fun wrappedToday(): LocalDate = produceState(Clock.System.todayIn(TimeZone.currentSystemDefault())) {
    while (true) {
        delay(60_000L)
        value = Clock.System.todayIn(TimeZone.currentSystemDefault())
    }
}.value

internal fun wrappedHomeCardPending(today: LocalDate): Boolean =
    today.month == Month.DECEMBER && Settings.shared.wrappedCardDismissedYear != today.year

internal fun wrappedHomeCardDue(today: LocalDate): Boolean = wrappedHomeCardPending(today) && today.day >= 3

@Composable
fun WrappedHomeCard(
    onClick: () -> Unit,
    onDismissed: (message: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = wrappedToday()
    var dismissed by remember(today.year) { mutableStateOf(false) }
    if (dismissed || !wrappedHomeCardDue(today)) return
    val message = stringResource(Res.string.wrapped_home_card_dismissed, today.year.toString())
    val state =
        remember {
            SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f })
        }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {},
        onDismiss = {
            Settings.shared.wrappedCardDismissedYear = today.year
            dismissed = true
            onDismissed(message)
        },
    ) {
        WrappedHomeCardContent(today.year.toString(), onClick)
    }
}

@Composable
private fun WrappedHomeCardContent(
    year: String,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val dark = c.surface.luminance() < 0.5f
    val container = if (dark) Color(0xFF14312B) else Color(0xFF22473C)
    val content = Color.White
    val badge = Color(0xFFBCFA6A)
    val onBadge = Color(0xFF10231B)
    val playback = LocalPlaybackController.current
    val isPlaying by remember(playback) { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsState(playback.state.value.isPlaying)
    val turn = rememberArtworkShapeRotation(spinning = isPlaying, motionEnabled = wrappedMotionEnabled())
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
    ) {
        Row(
            Modifier.background(Brush.linearGradient(listOf(container, Color(0xFF125942), Color(0xFF203346)))).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { rotationZ = turn.value }
                        .background(badge, MaterialShapes.SoftBurst.toPolygonShape()),
                )
                Text(year, color = onBadge, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.wrapped_home_title, year),
                    style = wrappedTitleStyle(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(Res.string.wrapped_home_body), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, null)
        }
    }
}
