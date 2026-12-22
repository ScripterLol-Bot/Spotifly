package com.metrolist.shared.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun TransitionButton(onPlayer: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    val settings = Settings.shared
    val enabled = settings.crossfadeEnabled
    val title = stringResource(Res.string.crossfade)
    val seconds = settings.transitionSeconds
    val accent = if (onPlayer) Color(0xFF1ED760) else MaterialTheme.colorScheme.primary
    IconButton(onClick = { open = true }) {
        Icon(MetrolistIcons.Outlined.Tune, if (enabled) "$title · ${seconds}s" else title,
            tint = if (enabled) accent else if (onPlayer) Color.White else MaterialTheme.colorScheme.onSurface)
    }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = {
            Row(Modifier.fillMaxWidth().toggleable(enabled, role = Role.Switch) { settings.crossfadeEnabled = it },
                verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = null)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.track_transition_fade_desc))
                val outgoing = MaterialTheme.colorScheme.onSurface
                val incoming = MaterialTheme.colorScheme.primary
                Canvas(Modifier.fillMaxWidth().padding(vertical = 18.dp).height(54.dp)) {
                    val overlap = (seconds / 10f) * .8f
                    for (i in 0..60) {
                        val t = i / 60f
                        val progress = if (enabled) (t - .5f) / overlap + .5f else if (t < .5f) 0f else 1f
                        val (a, b) = playbackCrossfadeGains(progress)
                        val x = size.width * t
                        val h = size.height * (.58f + (i * 17 % 11) * .038f)
                        drawLine(outgoing, Offset(x, size.height), Offset(x, size.height - h * a), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(incoming, Offset(x, 0f), Offset(x, h * b * .68f), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.crossfade_duration), Modifier.weight(1f))
                    Text("${seconds}s", style = MaterialTheme.typography.titleMedium)
                }
                Slider(value = seconds.toFloat(), onValueChange = {
                    settings.crossfadeDuration = it.roundToInt().coerceIn(1, 10).toFloat()
                }, enabled = enabled, valueRange = 1f..10f, steps = 8)
                Row(Modifier.fillMaxWidth().toggleable(settings.crossfadeGapless, enabled = enabled, role = Role.Switch) {
                    settings.crossfadeGapless = it
                }, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.crossfade_gapless), Modifier.weight(1f))
                    Switch(checked = settings.crossfadeGapless, onCheckedChange = null, enabled = enabled)
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(Res.string.done)) } },
    )
}
