package com.metrolist.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
internal fun RecentRotation(
    songs: List<SongItem>,
    starter: Boolean,
    nowPlaying: String?,
    play: (SongItem) -> Unit,
    menu: (SongItem) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (starter) R.string.start_listening else R.string.your_recent_rotation), Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (songs.size > 6) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) MetrolistIcons.Outlined.KeyboardArrowUp else MetrolistIcons.Outlined.KeyboardArrowDown,
                        stringResource(if (expanded) R.string.rotation_less else R.string.rotation_more))
                }
            }
        }
        val columns = if (songs.size == 1 || LocalDensity.current.fontScale > 1.25f) 1 else 2
        for (pair in songs.take(if (expanded) 12 else 6).chunked(columns)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (song in pair) {
                    val active = nowPlaying == song.id
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(5.dp))
                        .background(if (active) colors.primaryContainer else colors.surfaceContainerHigh)
                        .combinedClickable(onClick = { play(song) }, onLongClick = { menu(song) }),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                            Icon(MetrolistIcons.Filled.MusicNote, null, tint = colors.onSurfaceVariant)
                            song.thumbnail?.let {
                                AsyncImage(url = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                        Text(song.title, modifier = Modifier.padding(horizontal = 8.dp), maxLines = 2,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp,
                            color = if (active) colors.onPrimaryContainer else colors.onSurface, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun RotationArtists(artists: List<ArtistItem>, open: (String) -> Unit, menu: (ArtistItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)) {
        Text(stringResource(R.string.artists_for_you), modifier = Modifier.padding(start = 16.dp, bottom = 14.dp),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(artists, key = { it.id }) { person ->
                Column(Modifier.width(86.dp).combinedClickable(onClick = { open(person.id) }, onLongClick = { menu(person) }),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(url = person.thumbnail.orEmpty(), contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
                    Text(person.title, Modifier.padding(top = 7.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
