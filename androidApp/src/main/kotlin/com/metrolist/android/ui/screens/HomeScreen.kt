/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.metrolist.android.ui.LocalSpotiflyProfile
import com.metrolist.android.ui.component.TabTopBarHeight
import com.metrolist.shared.db.recentRotation
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.generated.resources.all
import com.metrolist.shared.generated.resources.devtools_title
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.quick_picks
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.SongListItem
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalStartupPresentation
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.tabContentTopPadding
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.MediaMenuBottomSheet
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.home_load_failed
import com.metrolist.shared.generated.resources.home_offline_empty
import com.metrolist.shared.generated.resources.no_playable_items
import com.metrolist.shared.generated.resources.pin_to_speed_dial
import com.metrolist.shared.generated.resources.player_not_ready
import com.metrolist.shared.generated.resources.recognize_music
import com.metrolist.shared.generated.resources.refresh
import com.metrolist.shared.generated.resources.refreshing
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.generated.resources.unpin_from_speed_dial
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isAvailableOffline
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.HomeLoadingPlaceholder
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.localizedYouTubeRequestError
import com.metrolist.shared.ui.menu.MediaMenuModel
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.HomeShelf
import com.metrolist.shared.ui.screens.homeContentText
import com.metrolist.shared.ui.tv.RequestTvFocus
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.wrapped.WrappedHomeCard
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private val AlwaysEnabledHomeItem: (YTItem) -> Boolean = { true }

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun HomeScreen(
    onListenTogether: () -> Unit,
    onDevtools: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String, String?) -> Unit = { _, _ -> },
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToRecognition: () -> Unit = {},
    onNavigateToWrapped: () -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onNavigateToVideoBrowse: (String, String?, String) -> Unit = onNavigateToBrowse,
    onNavigateToHomeSection: (HomeShelf) -> Unit = {},
    onNavigateToLibrary: (LibraryFilterType?) -> Unit = {},
    scrollToTopEvents: Flow<Long> = emptyFlow(),
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>(),
) {
    val playerNotReadyText = stringResource(Res.string.player_not_ready)
    val noPlayableItemsText = stringResource(Res.string.no_playable_items)
    val shuffleText = stringResource(Res.string.shuffle)

    val rootActive = LocalRootContentActive.current
    val context = LocalContext.current
    val uiState by viewModel.shared.uiState.collectAsStateWithLifecycle()
    val startupPresentation = LocalStartupPresentation.current
    SideEffect { startupPresentation?.homeCacheReady = !uiState.isRestoringCache }
    val playerConnection = LocalPlayerConnection.current
    val currentSong = playerConnection?.currentSong?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }
    val isPlaying = playerConnection?.isPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val database: MusicDatabase = koinInject()
    val scope = rememberCoroutineScope()
    val networkState by PlaybackNetworkStateStore.state.collectAsStateWithLifecycle()
    val isOffline = !networkState.connected
    val cachedSongIds by remember(database, isOffline) {
        if (isOffline) {
            database
                .dao()
                .cachedAudioIds()
                .map { it.toSet() }
                .distinctUntilChanged()
        } else {
            emptyFlow()
        }
    }.collectAsStateWithLifecycle(initialValue = emptySet())
    val isHomeItemEnabled: (YTItem) -> Boolean =
        remember(isOffline, cachedSongIds) {
            if (!isOffline) {
                AlwaysEnabledHomeItem
            } else {
                { item -> item.isAvailableOffline(cachedSongIds) }
            }
        }

    val listState = rememberLazyListState()

    var lastScrollToTopEvent by rememberSaveable { mutableLongStateOf(-1L) }
    LaunchedEffect(scrollToTopEvents) {
        scrollToTopEvents.collect { event ->
            if (event != lastScrollToTopEvent) {
                lastScrollToTopEvent = event
                listState.scrollToItem(0)
            }
        }
    }

    var selectedMenuItem by remember { mutableStateOf<YTItem?>(null) }
    var showSpeedDialSurpriseMenu by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val showTopRefreshIndicator = isRefreshing || uiState.isRefreshing
    val isTv = LocalIsTv.current
    val selectedChip = uiState.selectedChip

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val enablePullToRefresh = !isTv
    val profile = LocalSpotiflyProfile.current
    val topPadding = tabContentTopPadding() - if (profile != null) TabTopBarHeight else 0.dp
    val rotation by remember(database, rootActive, profile != null, selectedChip) {
        if (profile != null && rootActive && selectedChip == null) {
            database.recentRotation()
        } else {
            flowOf(emptyList<SongItem>())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val showPersonal = profile != null && selectedChip == null
    val recent = remember(rotation, isHomeItemEnabled, showPersonal) {
        if (showPersonal) rotation.filter(isHomeItemEnabled) else emptyList()
    }
    val catalog = remember(uiState, showPersonal) {
        if (showPersonal) uiState.loadedHomeSongs() else emptyList()
    }
    val mix = rememberSimilarMix(database, recent, catalog).filter(isHomeItemEnabled)
    val suggestions = remember(catalog, recent, isHomeItemEnabled, mix, showPersonal) {
        if (!showPersonal) emptyList()
        else catalog.filter(isHomeItemEnabled).filterNot { item ->
            recent.any { it.id == item.id } || mix.any { it.id == item.id }
        }.take(9)
    }
    val tiles = recent.ifEmpty { suggestions.take(6) }
    val picks = if (recent.isEmpty()) suggestions.drop(6) else suggestions.take(3)
    val performers = remember(uiState, showPersonal, isOffline) {
        if (!showPersonal || isOffline) emptyList()
        else (uiState.similarRecommendations.map { it.artist } +
            (uiState.sections + uiState.data.orEmpty()).flatMap { it.items.filterIsInstance<ArtistItem>() } +
            uiState.loadedHomeSongs().flatMap { track ->
                track.artists.mapNotNull { person ->
                    person.id?.let { ArtistItem(it, person.name, person.thumbnail ?: track.thumbnail) }
                }
            }).filter { it.id.isNotBlank() && !it.thumbnail.isNullOrBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }.take(12)
    }

    val initialTvFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialTvFocusRequester, enabled = rootActive && !showTopRefreshIndicator)

    fun shuffleHomeContent() {
        if (playerConnection == null) {
            Toast.makeText(context, playerNotReadyText, Toast.LENGTH_SHORT).show()
            return
        }
        val songs = uiState.loadedHomeSongs().filter(isHomeItemEnabled)
        if (songs.isEmpty()) {
            Toast.makeText(context, noPlayableItemsText, Toast.LENGTH_SHORT).show()
            return
        }
        playerConnection.shuffleQueue(
            songs,
            queueTitle = shuffleText,
        )
    }

    val currentPlayerConnection by rememberUpdatedState(playerConnection)
    val currentOnNavigateToAlbum by rememberUpdatedState(onNavigateToAlbum)
    val currentOnNavigateToArtist by rememberUpdatedState(onNavigateToArtist)
    val currentOnNavigateToPlaylist by rememberUpdatedState(onNavigateToPlaylist)
    val currentOnNavigateToPodcast by rememberUpdatedState(onNavigateToPodcast)
    val currentOnNavigateToBrowse by rememberUpdatedState(onNavigateToBrowse)
    val currentOnNavigateToVideoBrowse by rememberUpdatedState(onNavigateToVideoBrowse)
    val sharedText = homeContentText()
    val currentSharedText by rememberUpdatedState(sharedText)
    val onHomeItemClick: (YTItem) -> Unit =
        remember(scope) {
            { item ->
                handleItemClick(
                    item,
                    currentOnNavigateToAlbum,
                    currentOnNavigateToArtist,
                    currentOnNavigateToPlaylist,
                    currentOnNavigateToPodcast,
                    currentPlayerConnection,
                    scope,
                    currentOnNavigateToBrowse,
                    startVideo = false,
                )
            }
        }
    val onVideoItemClick: (YTItem) -> Unit =
        remember(scope) {
            { item ->
                when (item) {
                    is SongItem -> playSong(item, currentPlayerConnection, scope)
                    is BrowseItem -> currentOnNavigateToVideoBrowse(item.id, item.params, item.title)
                    else -> Unit
                }
            }
        }
    val onSpeedDialItemClick: (YTItem) -> Unit =
        remember(onHomeItemClick) {
            { item ->
                if (item is SongItem) {
                    currentPlayerConnection?.startRadio(item)
                } else {
                    onHomeItemClick(item)
                }
            }
        }
    val onItemLongClick: (YTItem) -> Unit = remember { { selectedMenuItem = it } }
    val onShuffleSongs: (List<SongItem>) -> Unit =
        remember {
            { songs -> currentPlayerConnection?.shuffleQueue(songs, queueTitle = currentSharedText.shuffle) }
        }
    val onPlaySongs: (List<SongItem>) -> Unit =
        remember {
            { songs -> currentPlayerConnection?.playQueue(songs, queueTitle = currentSharedText.quickPicks) }
        }
    val onPlayAlbum: (AlbumItem) -> Unit =
        remember {
            { album -> currentPlayerConnection?.playAlbum(album.id, album.title) }
        }
    val onShowSurpriseMenu: () -> Unit = remember { { showSpeedDialSurpriseMenu = true } }
    val currentSongId = remember(currentSong) { derivedStateOf { currentSong.value?.id } }

    val homeContent: @Composable () -> Unit = {
        val layoutTrackModifier =
            if (startupPresentation != null && !startupPresentation.homeLaidOut) {
                Modifier.onPlaced { startupPresentation.homeLaidOut = true }
            } else {
                Modifier
            }
        HomeContent(
            uiState = uiState,
            shelfCache = viewModel.shared.shelfCache,
            onLoadMore = viewModel.shared::loadMoreSections,
            text = sharedText,
            onVideoItemClick = onVideoItemClick,
            onItemClick = onHomeItemClick,
            onSpeedDialItemClick = onSpeedDialItemClick,
            onItemLongClick = onItemLongClick,
            onShuffleSongs = onShuffleSongs,
            onPlaySongs = onPlaySongs,
            onLibraryClick = onNavigateToLibrary,
            onLocalShelfClick = onNavigateToHomeSection,
            onArtistClick = onNavigateToArtist,
            onPlayAlbum = onPlayAlbum,
            isItemEnabled = isHomeItemEnabled,
            onShowSurpriseMenu = onShowSurpriseMenu,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            speedDialSurpriseAtEndOfFirstPage = true,
            listState = listState,
            contentPadding =
                PaddingValues(
                    top = topPadding,
                    bottom = miniPlayerInset + 16.dp,
                ),
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(layoutTrackModifier)
                    .focusGroup()
                    .focusRestorer(),
            header = { horizontalShelves ->
                if (isTv) {
                    item(key = "tv_refresh") {
                        Button(
                            onClick = {
                                isRefreshing = true
                                viewModel.shared.refresh { isRefreshing = false }
                            },
                            enabled = rootActive && !showTopRefreshIndicator,
                            modifier =
                                Modifier
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .focusRequester(initialTvFocusRequester)
                                    .tvFocusHighlight(),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(if (showTopRefreshIndicator) Res.string.refreshing else Res.string.refresh))
                        }
                    }
                }
                if (!uiState.showLoadingPlaceholder || !isTv) {
                        item(key = "home_filters") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = if (profile != null) 8.dp else 0.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                profile?.invoke(Modifier)
                                ChipShelf(
                                    options = uiState.chips,
                                    selectedOption = selectedChip,
                                    onSelectionChange = viewModel.shared::toggleChip,
                                    label = { it.title },
                                    modifier = Modifier.weight(1f),
                                    allLabel = if (profile != null) stringResource(Res.string.all) else null,
                                    contentPadding = PaddingValues(start = if (profile != null) 4.dp else 16.dp, end = 8.dp),
                                    trailingContent = {
                                        if (profile != null && Settings.shared.listenTogetherEnabled) {
                                            IconButton(onClick = onListenTogether) {
                                                Icon(MetrolistIcons.Outlined.Group, stringResource(Res.string.listen_together))
                                            }
                                        }
                                        if (profile != null && Settings.shared.devtoolsUnlocked) {
                                            IconButton(onClick = onDevtools) {
                                                Icon(MetrolistIcons.Outlined.Settings, stringResource(Res.string.devtools_title))
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        if (tiles.isNotEmpty()) {
                            item(key = "recent_rotation") {
                                RecentRotation(tiles, recent.isEmpty(), currentSongId.value, onHomeItemClick, onItemLongClick)
                            }
                        }
                        if (mix.isNotEmpty() && playerConnection != null) {
                            item(key = "similar_mix") {
                                SimilarMix(mix, currentSongId.value, { index, title ->
                                    playerConnection.playQueue(mix, startIndex = index, queueTitle = title, finite = true)
                                }, onItemLongClick)
                            }
                        }
                        if (performers.isNotEmpty()) {
                            item(key = "rotation_artists") {
                                RotationArtists(performers, onNavigateToArtist, onItemLongClick)
                            }
                        }
                        if (!isTv) {
                            item(key = "rotation_controls") {
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = when {
                                            selectedChip != null -> selectedChip.title
                                            recent.isNotEmpty() && picks.isNotEmpty() -> androidx.compose.ui.res.stringResource(com.metrolist.android.R.string.start_listening)
                                            else -> stringResource(Res.string.quick_picks)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = onNavigateToRecognition) {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.AudioCapture,
                                            contentDescription = stringResource(Res.string.recognize_music),
                                        )
                                    }
                                    IconButton(onClick = ::shuffleHomeContent, enabled = playerConnection != null && !uiState.showLoadingPlaceholder) {
                                        Icon(
                                            imageVector = MetrolistIcons.Rounded.Shuffle,
                                            contentDescription = stringResource(Res.string.shuffle),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                        picks.forEach { song ->
                            item(key = "spotifly_rotation_${song.id}") {
                                SongListItem(
                                    song = song,
                                    onClick = { onHomeItemClick(song) },
                                    onShowMenu = { onItemLongClick(song) },
                                    onLongClick = { onItemLongClick(song) },
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    isCurrent = currentSongId.value == song.id,
                                    isPlaying = isPlaying.value && currentSongId.value == song.id,
                                    onArtistClick = onNavigateToArtist,
                                    onAlbumClick = onNavigateToAlbum,
                                )
                            }
                        }
                }
                when {
                    uiState.showLoadingPlaceholder -> {
                        item(key = "home_loading") {
                            HomeLoadingPlaceholder(horizontalShelves = horizontalShelves)
                        }
                    }

                    isOffline && uiState.hasNoHomeContent() -> {
                        item(key = "home_offline") {
                            Text(stringResource(Res.string.home_offline_empty), modifier = Modifier.padding(24.dp))
                        }
                    }

                    !isOffline && uiState.error != null -> {
                        item {
                            Column(
                                modifier = Modifier.padding(16.dp),
                            ) {
                                Text(stringResource(Res.string.error_occurred))
                                ErrorBox(
                                    uiState.error?.localizedYouTubeRequestError(Res.string.home_load_failed)
                                        ?: stringResource(Res.string.home_load_failed),
                                )
                                TextButton(onClick = { viewModel.shared.refresh {} }, shapes = ButtonDefaults.shapes()) {
                                    Text(stringResource(Res.string.try_again))
                                }
                            }
                        }
                    }

                    else -> {
                        item(key = "wrapped_card") {
                            WrappedHomeCard(
                                onClick = onNavigateToWrapped,
                                onDismissed = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() },
                            )
                        }
                    }
                }
            },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        if (enablePullToRefresh) {
            val pullToRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    isRefreshing = true
                    viewModel.shared.refresh { isRefreshing = false }
                },
                state = pullToRefreshState,
                indicator = {
                    RefreshIndicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing,
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topPadding),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                homeContent()
            }
        } else {
            homeContent()
        }
    }

    HomeItemMenu(
        selectedItem = selectedMenuItem,
        onDismiss = { selectedMenuItem = null },
        onNavigateToAlbum = onNavigateToAlbum,
        onNavigateToArtist = onNavigateToArtist,
        onNavigateToPodcast = onNavigateToPodcast,
        onSongMetadataUpdated = viewModel.shared::updateSongMetadata,
        active = rootActive,
    )

    PopupVisibility(visible = rootActive && showSpeedDialSurpriseMenu) {
        HomeSpeedDialSurpriseMenu(
            isPinned = uiState.speedDialSurprisePinned,
            onDismiss = { showSpeedDialSurpriseMenu = false },
            onSetPinned = viewModel.shared::setSpeedDialSurprisePinned,
        )
    }
}

@Composable
private fun HomeSpeedDialSurpriseMenu(
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onSetPinned: (Boolean) -> Unit,
) {
    val model =
        MediaMenuModel(
            title = stringResource(Res.string.shuffle),
            subtitle = null,
            thumbnail = null,
            fallbackIcon = MetrolistIcons.Rounded.Shuffle,
            actionGroups =
                listOf(
                    listOf(
                        PlayerMenuAction(
                            icon = if (isPinned) MetrolistIcons.Outlined.KeepOff else MetrolistIcons.Filled.PushPin,
                            title = stringResource(if (isPinned) Res.string.unpin_from_speed_dial else Res.string.pin_to_speed_dial),
                        ) {
                            onSetPinned(!isPinned)
                            onDismiss()
                        },
                    ),
                ),
        )
    MediaMenuBottomSheet(model = model, onDismissRequest = onDismiss) {
        MediaMenuSheetContent(model)
    }
}
