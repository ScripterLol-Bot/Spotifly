package com.metrolist.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.spotifly_mix_caption
import com.metrolist.shared.generated.resources.spotifly_play_mix
import com.metrolist.shared.generated.resources.spotifly_similar_mix
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isNonMusicalVideo
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenHomeItems
import com.metrolist.shared.settings.HomeContentFilter
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.player.TransitionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

private fun SongItem.artistKeys() = artists.mapNotNull {
    it.id?.takeIf(String::isNotBlank) ?: it.name.trim().lowercase().takeIf(String::isNotBlank)
}

internal fun rankSimilarSongs(
    recent: List<SongItem>,
    related: List<List<SongItem>>,
    catalog: List<SongItem>,
): List<SongItem> {
    val played = recent.mapTo(hashSetOf()) { it.id }
    val scores = mutableMapOf<String, Int>()
    val pool = linkedMapOf<String, SongItem>()
    val artists = mutableMapOf<String, Int>()
    recent.forEachIndexed { index, song ->
        for (key in song.artistKeys()) artists[key] = (artists[key] ?: 0) + 12 - index
    }
    related.forEachIndexed { index, tracks ->
        tracks.distinctBy { it.id }.take(20).forEachIndexed { position, track ->
            pool[track.id] = track
            scores[track.id] = (scores[track.id] ?: 0) + (6 - index) * 6 + 20 - position
        }
    }
    for (song in catalog) pool.putIfAbsent(song.id, song)
    val ranked = pool.values.mapNotNull { song ->
        if (song.id.isBlank() || song.id in played || song.isPodcast || song.isNonMusicalVideo || song.isUnavailable) return@mapNotNull null
        val affinity = song.artistKeys().maxOfOrNull { artists[it] ?: 0 } ?: 0
        val score = (scores[song.id] ?: 0) + affinity * 2
        if (score > 0) song to score else null
    }.sortedByDescending { it.second }
    val counts = mutableMapOf<String, Int>()
    val titles = mutableSetOf<Pair<String, String>>()
    return ranked.mapNotNull { (track, _) ->
        val artist = track.artistKeys().firstOrNull() ?: track.id
        val count = counts[artist] ?: 0
        if (count >= 2 || !titles.add(artist to track.title.trim().lowercase())) return@mapNotNull null
        counts[artist] = count + 1
        track
    }.take(12)
}

@Composable
internal fun rememberSimilarMix(database: MusicDatabase, recent: List<SongItem>, catalog: List<SongItem>): List<SongItem> {
    if (recent.isEmpty()) return emptyList()
    val blockedVersion by BlockedContent.version.collectAsStateWithLifecycle()
    val hidden = HiddenHomeItems.all()
    val blocks = BlockedContent.feedSnapshot()
    val mix by remember(database, recent, catalog, blockedVersion, hidden, blocks) {
        database.invalidationTracker.createFlow("related_song_map").map {
            val filter = HomeContentFilter(hidden)
            fun available(items: List<SongItem>) = items.filterNot { blocks.isBlocked(it) || filter.hides(it) }
            val seeds = available(recent)
            val related = seeds.take(5).map { seed ->
                available(database.dao().relatedSongs(seed.id).map { it.toSongItem() })
            }
            rankSimilarSongs(seeds, related, available(catalog))
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    return mix
}

@Composable
internal fun SimilarMix(
    tracks: List<SongItem>,
    activeId: String?,
    play: (Int, String) -> Unit,
    menu: (SongItem) -> Unit,
) {
    val title = stringResource(Res.string.spotifly_similar_mix)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.spotifly_mix_caption), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            TransitionButton(onPlayer = false)
            IconButton(onClick = { play(0, title) }) {
                Box(Modifier.size(40.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.spotifly_play_mix), tint = colors.onPrimary)
                }
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(tracks, key = { _, song -> song.id }) { index, song ->
                Column(Modifier.width(132.dp).combinedClickable(onClick = { play(index, title) }, onLongClick = { menu(song) })) {
                    AsyncImage(url = song.thumbnail.orEmpty(), contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(132.dp).clip(RoundedCornerShape(5.dp)).background(colors.surfaceContainerHigh))
                    Text(song.title, Modifier.padding(top = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = if (song.id == activeId) colors.primary else colors.onSurface)
                    Text(song.artists.joinToString { it.name }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
