package com.metrolist.android.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.resume_on_bluetooth_connect
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource as sharedString
import com.metrolist.shared.settings.Settings as Preferences

private fun Context.openAudioSettings(action: String) {
    try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: RuntimeException) {
        Toast.makeText(this, R.string.bluetooth_missing, Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun AudioOutputs(casting: Boolean) {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AudioManager::class.java) }
    var paired by remember { mutableStateOf("") }
    DisposableEffect(manager) {
        fun refresh() {
            paired = manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().filter {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= 31 && (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
                    (Build.VERSION.SDK_INT >= 28 && it.type == AudioDeviceInfo.TYPE_HEARING_AID)
            }.map { it.productName.toString() }.distinct().joinToString()
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
        }
        manager?.registerAudioDeviceCallback(callback, null)
        refresh()
        onDispose { manager?.unregisterAudioDeviceCallback(callback) }
    }
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            if (Build.VERSION.SDK_INT >= 34) {
                AudioRow(MetrolistIcons.Outlined.Devices, stringResource(R.string.speaker_output),
                    stringResource(if (casting) R.string.output_cast else R.string.speaker_help), !casting) {
                    val opened = runCatching { MediaRouter2.getInstance(context).showSystemOutputSwitcher() }.getOrDefault(false)
                    if (!opened) context.openAudioSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                }
            }
            AudioRow(MetrolistIcons.Outlined.Headphones, stringResource(R.string.bluetooth_devices),
                paired.ifBlank { stringResource(R.string.bluetooth_help) }, true) {
                context.openAudioSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            }
            val enabled = Preferences.shared.resumeOnBluetoothConnect
            Row(Modifier.fillMaxWidth().toggleable(enabled, role = Role.Switch) {
                Preferences.shared.resumeOnBluetoothConnect = it
            }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(sharedString(Res.string.resume_on_bluetooth_connect), Modifier.weight(1f).padding(end = 12.dp),
                    style = MaterialTheme.typography.bodyMedium)
                Switch(checked = enabled, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun AudioRow(icon: ImageVector, title: String, subtitle: String, enabled: Boolean, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = action)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (enabled) Icon(MetrolistIcons.Outlined.ChevronRight, null)
    }
}
