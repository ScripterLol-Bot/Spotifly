package com.metrolist.android.spotifyimport

import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.metrolist.shared.spotifyimport.SpotifyImportManager.*
import org.json.JSONObject
import java.io.InputStream
import java.net.URI

internal fun spotifyPlaylistId(input: String): String? {
    val value = input.trim()
    if (value.length > 4096) return null
    val id = Regex("[A-Za-z0-9]{22}")
    if (value.startsWith("spotify:playlist:")) return value.removePrefix("spotify:playlist:").takeIf(id::matches)
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (uri.scheme != "https" || !uri.rawAuthority.equals("open.spotify.com", true)) return null
    val path = uri.rawPath.trim('/').replaceFirst(Regex("^(intl-[a-zA-Z-]+|user/[^/]+)/"), "")
    return path.takeIf { it.startsWith("playlist/") }?.removePrefix("playlist/")?.takeIf(id::matches)
}

internal fun readSpotifyExport(input: InputStream): LoadedPlaylists {
    val reader = input.bufferedReader()
    val json = StringBuilder()
    val chunk = CharArray(8192)
    while (true) {
        val count = reader.read(chunk)
        if (count < 0) break
        check(json.length + count <= 12 * 1024 * 1024) { "Choose a smaller playlist JSON file." }
        json.append(chunk, 0, count)
    }
    val playlists = try {
        JSONObject(json.toString().removePrefix("\uFEFF")).getJSONArray("playlists")
    } catch (_: org.json.JSONException) {
        error("Choose a Playlist JSON file from your Spotify data export.")
    }
    val loaded = mutableListOf<LoadedPlaylist>()
    val skipped = mutableListOf<PlaylistFailure>()
    for (i in 0 until playlists.length()) {
        val entry = playlists.optJSONObject(i) ?: continue
        val name = entry.optString("name").trim().ifBlank { "Playlist " + (i + 1) }
        val items = entry.optJSONArray("items")
        val tracks = mutableListOf<ImportTrack>()
        for (j in 0 until (items?.length() ?: 0)) {
            val song = items?.optJSONObject(j)?.optJSONObject("track") ?: continue
            if (song.isNull("trackName")) continue
            val title = song.optString("trackName").trim()
            if (title.isNotEmpty()) tracks += ImportTrack(title, song.optString("artistName").takeUnless { song.isNull("artistName") }.orEmpty(), song.optString("albumName").takeUnless { song.isNull("albumName") }.orEmpty())
        }
        if (tracks.isEmpty()) skipped += PlaylistFailure(name, "No songs")
        else loaded += LoadedPlaylist("spotify:export:$i", name, null, tracks, false)
    }
    check(loaded.isNotEmpty()) { "No songs found. Choose a Playlist JSON from your Spotify data export." }
    return LoadedPlaylists(loaded, skipped.size, skipped)
}

@Composable
internal fun SpotifyTransferDialog(onLink: (String) -> Unit, onFile: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    var link by rememberSaveable { mutableStateOf("") }
    val id = remember(link) { spotifyPlaylistId(link) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Import from Spotify") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("In Spotify, open a public playlist and choose Share > Copy link. Review the songs before adding them to your library.")
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Playlist link or URI") },
                    singleLine = true,
                    isError = link.isNotBlank() && id == null,
                    trailingIcon = {
                        TextButton(onClick = {
                            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                            if (clip != null && clip.itemCount > 0) link = clip.getItemAt(0).text?.toString().orEmpty()
                        }) { Text("Paste") }
                    },
                )
                AnimatedVisibility(link.isNotBlank() && id == null) {
                    Text("Use an open.spotify.com playlist link or spotify:playlist: URI.", color = MaterialTheme.colorScheme.error)
                }
                HorizontalDivider()
                Text("Private playlists", style = MaterialTheme.typography.titleSmall)
                Text("Choose a Playlist JSON from your Spotify data export. All playlists in the file will be reviewed together.")
                OutlinedButton(onClick = onFile, modifier = Modifier.fillMaxWidth()) { Text("Choose JSON file") }
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        confirmButton = {
            Button(
                enabled = id != null,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1ED760), contentColor = Color.Black),
                onClick = { if (id != null) onLink("https://open.spotify.com/playlist/$id") },
            ) { Text("Review") }
        },
    )
}
