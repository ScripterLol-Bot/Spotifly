package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons as Icons
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val green = Color(0xFF28DB70)
private val paper = Color(0xFF111111)
private val panel = Color(0xFF242424)
private val gray = Color(0xFFBDBDBD)

@Composable
private fun Control(icon: ImageVector, label: String, color: Color = Color.White, action: () -> Unit) {
    val tint by animateColorAsState(color, tween(180))
    IconButton(onClick = action) { Icon(icon, label, Modifier.size(25.dp), tint = tint) }
}

@Composable
private fun Line(value: String, bold: Boolean = false, secondary: Boolean = false, modifier: Modifier = Modifier) {
    Text(value, modifier, color = if (secondary) gray else Color.White,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = if (secondary) 14.sp else 16.sp, lineHeight = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun FeedRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically, content)
}

@Composable
private fun Section(title: String, background: Color = panel, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(background).animateContentSize(tween(250)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Line(title, bold = true)
        content()
    }
}

@Composable
internal fun SpotiflyTrackFeed(
    modifier: Modifier,
    model: PlayerViewModel,
    state: PlayerViewModel.PlayerUiState,
    playing: Boolean,
    loading: Boolean,
    timer: Boolean,
    close: () -> Unit,
    menu: () -> Unit,
    queue: () -> Unit,
    sleep: () -> Unit,
    artist: (String) -> Unit,
    album: (String) -> Unit,
    cast: (() -> Unit)?,
    video: (() -> Unit)?,
    slider: @Composable () -> Unit,
    cover: @Composable (Modifier) -> Unit,
) {
    val song = state.currentSong ?: return
    val names = song.artists.joinToString { it.name }
    val scroll = rememberScrollState()
    LaunchedEffect(song.id) { scroll.scrollTo(0) }
    val tint by animateColorAsState(lerp(paper, state.gradientColors.firstOrNull() ?: state.dominantColor, 0.38f).copy(alpha = 1f), tween(450))
    val position = model.currentPosition.collectWhilePlayerActive(LocalPlayerContentActive.current)
    val lines = state.lyrics
    val index by remember(lines, state.lyricsOffsetMs, position) {
        derivedStateOf {
            LyricsUtils.findCurrentLineIndex(lines, LyricsUtils.lyricsPositionForOffset(position.value, state.lyricsOffsetMs)).coerceAtLeast(0)
        }
    }
    val preview = remember(lines) { lines.mapIndexedNotNull { i, line -> line.text.takeIf { it.isNotBlank() }?.let { i to it } } }
    val activeLine = remember(preview, index) {
        val match = preview.binarySearchBy(index) { it.first }
        if (match >= 0) match else (-match - 1).coerceAtMost(preview.lastIndex).coerceAtLeast(0)
    }
    val lyrics = { model.setLyricsVisible(true) }
    val save = @Composable {
        IconButton(onClick = { model.toggleLike() }) {
            val liked = song.isLiked
            Box(Modifier.size(26.dp).then(if (liked) Modifier.background(green, CircleShape) else Modifier.border(2.dp, Color.White, CircleShape)),
                contentAlignment = Alignment.Center) {
                Icon(if (liked) Icons.Filled.Check else Icons.Filled.Add, if (liked) "Unlike" else "Like",
                    Modifier.size(20.dp), tint = if (liked) paper else Color.White)
            }
        }
    }
    val play = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow
    val playLabel = if (playing) "Pause" else "Play"
    var controlsEnd by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val pinned by remember { derivedStateOf { scroll.value >= controlsEnd } }
    BoxWithConstraints(modifier.background(paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val artWidth = minOf(maxWidth * .81f, maxHeight * .45f).coerceAtLeast(144.dp)
        val scope = rememberCoroutineScope()
        val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 160.dp.roundToPx() }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Column(Modifier.fillMaxWidth().onSizeChanged { controlsEnd = (it.height - threshold).coerceAtLeast(1) }
                .background(Brush.verticalGradient(listOf(tint, paper))).padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                FeedRow {
                    Control(Icons.Outlined.KeyboardArrowDown, "Collapse", action = close)
                    Column(Modifier.weight(1f).clickable(onClick = queue).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Line(if (state.queueTitle.isNullOrBlank()) "Now playing" else "Playing from", secondary = true)
                        Line(state.queueTitle?.takeIf { it.isNotBlank() } ?: song.album ?: names, bold = true)
                    }
                    Control(Icons.Filled.MoreVert, "More options", action = menu)
                }
                Spacer(Modifier.height(6.dp))
                cover(Modifier.size(artWidth))
                Column(Modifier.padding(horizontal = 10.dp)) {
                    if (Settings.shared.showLyricsOnPlayer && preview.isNotEmpty()) {
                        AnimatedContent(
                            targetState = preview[activeLine].second,
                            modifier = Modifier.fillMaxWidth().clickable(onClick = lyrics).padding(vertical = 18.dp),
                            transitionSpec = {
                                (slideInVertically { it / 2 } + fadeIn(tween(220))) togetherWith
                                    (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                            },
                        ) { line ->
                            Text(line, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    } else Spacer(Modifier.height(22.dp))
                    FeedRow {
                        Column(Modifier.weight(1f)) {
                            Text(song.title, Modifier.basicMarquee().clickable(enabled = song.albumId != null) { song.albumId?.let(album) },
                                color = Color.White, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Line(names, secondary = true, modifier = Modifier.clickable { song.artists.firstOrNull()?.id?.let(artist) })
                        }
                        save()
                    }
                    slider()
                }
                FeedRow {
                    Control(Icons.Filled.Shuffle, "Shuffle", if (state.isShuffleOn) green else Color.White) { model.toggleShuffle() }
                    Control(Icons.Rounded.SkipPrevious, "Previous") { model.previous() }
                    IconButton(onClick = { model.togglePlayPause() }, modifier = Modifier.size(62.dp).background(Color.White, CircleShape)) {
                        if (loading) CircularProgressIndicator(Modifier.size(26.dp), color = paper, strokeWidth = 3.dp)
                        else AnimatedContent(playing, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(90)) }) { active ->
                            Icon(if (active) Icons.Filled.Pause else Icons.Filled.PlayArrow, playLabel, Modifier.size(37.dp), tint = paper)
                        }
                    }
                    Control(Icons.Rounded.SkipNext, "Next") { model.next() }
                    Control(Icons.Filled.Bedtime, "Sleep timer", if (timer) green else Color.White, sleep)
                }
                Spacer(Modifier.height(6.dp))
                FeedRow {
                    cast?.let { Control(Icons.Outlined.Devices, "Audio output and devices", action = it) }
                    video?.let { Control(Icons.Outlined.SmartDisplay, "Video", action = it) }
                    Control(if (state.repeatMode == 1) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        "Repeat", if (state.repeatMode != 0) green else Color.White) { model.toggleRepeat() }
                    Control(Icons.Filled.Share, "Share") { model.shareSong() }
                    Control(Icons.AutoMirrored.Filled.QueueMusic, "Queue", action = queue)
                }
            }
            Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Section("Lyrics preview", lerp(tint, state.dominantColor, .13f)) {
                    if (preview.isEmpty()) Line(if (state.isLyricsLoading) "Loading lyrics…" else "Find lyrics for this track")
                    else key(song.id, preview) {
                        val list = rememberLazyListState(initialFirstVisibleItemIndex = activeLine)
                        LaunchedEffect(activeLine) {
                            if (kotlin.math.abs(list.firstVisibleItemIndex - activeLine) > 5) {
                                list.scrollToItem(activeLine)
                            } else {
                                list.animateScrollToItem(activeLine)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(212.dp),
                            state = list,
                            userScrollEnabled = false,
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            contentPadding = PaddingValues(bottom = 190.dp),
                        ) {
                            items(preview.size, key = { preview[it].first }) { i ->
                                val ink by animateColorAsState(Color.White.copy(alpha = if (i == activeLine) 1f else .65f), tween(260))
                                Text(preview[i].second, color = ink, fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp, lineHeight = 28.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Button(onClick = lyrics, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) {
                        Text("Show lyrics", fontWeight = FontWeight.Bold)
                    }
                }
                ArtistPanel(song, artist)
                Section("Credits") {
                    song.artists.forEach { person ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = person.id != null) { person.id?.let(artist) }) {
                            Line(person.name)
                            Line("Artist", secondary = true)
                        }
                    }
                    state.lyricsSongwriters.distinct().forEach {
                        Column { Line(it); Line("Songwriter", secondary = true) }
                    }
                    song.album?.let { title ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = song.albumId != null) { song.albumId?.let(album) }) {
                            Line(title)
                            Line("Album", secondary = true)
                        }
                    }
                }
                Section("Up next") {
                    val start = state.currentQueueIndex + 1
                    for (i in start until minOf(start + 3, state.queueItems.size, state.queueEntryKeys.size)) {
                        val item = state.queueItems[i]
                        val key = state.queueEntryKeys[i]
                        Row(Modifier.fillMaxWidth().clickable { model.playQueueEntry(key) }, verticalAlignment = Alignment.CenterVertically) {
                            item.thumbnail?.let { AsyncImage(url = it, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(5.dp))) }
                            Column(Modifier.padding(start = 10.dp)) { Line(item.title); Line(item.artists, secondary = true) }
                        }
                    }
                    TextButton(onClick = queue) { Text("Open queue", color = green) }
                }
            }
        }
        AnimatedVisibility(
            visible = pinned,
            enter = slideInVertically(tween(240)) { -it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(130)),
        ) {
            Column(Modifier.fillMaxWidth().background(lerp(paper, tint, .5f))) {
                FeedRow {
                    Column(Modifier.weight(1f).clickable { scope.launch { scroll.animateScrollTo(0) } }.padding(14.dp)) {
                        Line(song.title)
                        Line(names, secondary = true)
                    }
                    save()
                    Control(play, playLabel) { model.togglePlayPause() }
                }
                val total = state.duration.takeIf { it > 0 } ?: song.duration ?: 0L
                Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .18f))) {
                    if (total > 0 && !state.isLive) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((position.value.toFloat() / total).coerceIn(0f, 1f)).background(Color.White))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistPanel(song: PlayerViewModel.SongUiModel, open: (String) -> Unit) {
    val lead = song.artists.firstOrNull() ?: return
    val id = lead.id
    var details by remember(id) { mutableStateOf<ArtistItem?>(null) }
    val active = LocalPlayerContentActive.current
    LaunchedEffect(id, active) {
        if (active && !id.isNullOrBlank() && !song.isLocal && details == null) {
            details = try {
                withContext(Dispatchers.Default) {
                    GlobalYouTubeRepository.instance.getArtist(id).sections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(panel)
        .clickable(enabled = id != null) { id?.let(open) }) {
        Box(Modifier.fillMaxWidth()) {
            (details?.banner ?: details?.thumbnail ?: lead.thumbnail)?.let {
                AsyncImage(url = it, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.65f))
            }
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .64f), Color.Transparent))).padding(16.dp)) {
                Line("About the artist", bold = true)
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FeedRow {
                Line(lead.name, bold = true, modifier = Modifier.weight(1f))
                if (id != null) Line("View artist", secondary = true)
            }
            details?.monthlyListeners?.let { Line(it, secondary = true) }
            details?.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = gray, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
