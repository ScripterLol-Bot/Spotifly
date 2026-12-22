package com.metrolist.android.car

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.support.v4.media.session.MediaSessionCompat
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.media.MediaPlaybackManager
import androidx.car.app.media.model.MediaPlaybackTemplate
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridSection
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.RowSection
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Section
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.metrolist.android.App
import com.metrolist.android.R
import com.metrolist.android.playback.AutomotiveMediaIds
import com.metrolist.android.playback.MediaArtworkProvider
import com.metrolist.android.playback.MusicService
import com.metrolist.android.playback.squareMediaArtworkUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

private const val MAX_SCREEN_DEPTH = 4
private const val CONNECT_TIMEOUT_MS = 15_000L

private val INLINE_ROOT_FOLDERS = listOf(AutomotiveMediaIds.PINNED_PLAYLISTS, AutomotiveMediaIds.HOME)

internal fun ScreenManager.pushWithinLimit(screen: Screen) {
    if (stackSize >= MAX_SCREEN_DEPTH) pop()
    push(screen)
}

internal class CarMediaConnection(
    private val carContext: CarContext,
    private val lifecycle: Lifecycle,
) {
    private var browser: ListenableFuture<MediaBrowser>? = null
    private val hostPackage = carContext.hostInfo?.packageName

    val tokenRegistered = MutableStateFlow(false)

    init {
        hostPackage?.let { MediaArtworkProvider.carHostPackages += it }
        lifecycle.coroutineScope.launch {
            MusicService.compatSessionToken.filterNotNull().collect(::registerToken)
        }
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    MusicService.compatSessionToken.value?.let(::registerToken)
                }

                override fun onDestroy(owner: LifecycleOwner) {
                    browser?.let(MediaBrowser::releaseFuture)
                    hostPackage?.let { MediaArtworkProvider.carHostPackages -= it }
                }
            },
        )
    }

    private fun registerToken(token: MediaSessionCompat.Token) {
        carContext.getCarService(MediaPlaybackManager::class.java).registerMediaPlaybackToken(token)
        tokenRegistered.value = true
    }

    fun start() {
        lifecycle.coroutineScope.launch {
            try {
                (carContext.applicationContext as App).startup.await()
                connect()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Car templates could not connect to playback")
            }
        }
    }

    private suspend fun browser(): MediaBrowser {
        val future =
            browser ?: MediaBrowser
                .Builder(carContext, SessionToken(carContext, ComponentName(carContext, MusicService::class.java)))
                .buildAsync()
                .also { browser = it }
        val failure =
            try {
                withTimeoutOrNull(CONNECT_TIMEOUT_MS) { Futures.nonCancellationPropagating(future).await() }?.let { return it }
                IllegalStateException("Car media browser did not connect")
            } catch (error: CancellationException) {
                currentCoroutineContext().ensureActive()
                IllegalStateException("Car media browser connection was cancelled", error)
            } catch (error: Exception) {
                error
            }
        MediaBrowser.releaseFuture(future)
        if (browser === future) browser = null
        throw failure
    }

    suspend fun connect() {
        browser()
    }

    suspend fun children(
        parentId: String,
        page: Int,
        pageSize: Int,
    ): List<MediaItem> {
        val browser = browser()
        val params =
            if (parentId == AutomotiveMediaIds.ROOT) {
                LibraryParams
                    .Builder()
                    .setExtras(Bundle().apply { putInt(MediaConstants.EXTRAS_KEY_ROOT_CHILDREN_LIMIT, Int.MAX_VALUE) })
                    .build()
                    .also { browser.getLibraryRoot(it).await() }
            } else {
                null
            }
        val result = browser.getChildren(parentId, page, pageSize, params).await()
        check(result.resultCode == LibraryResult.RESULT_SUCCESS) { "Children of $parentId failed: ${result.resultCode}" }
        return result.value.orEmpty()
    }

    suspend fun player(): Player = browser()

    suspend fun search(
        query: String,
        pageSize: Int,
    ): List<MediaItem> {
        val browser = browser()
        val search = browser.search(query, null).await()
        check(search.resultCode == LibraryResult.RESULT_SUCCESS) { "Search failed: ${search.resultCode}" }
        val result = browser.getSearchResult(query, 0, pageSize, null).await()
        check(result.resultCode == LibraryResult.RESULT_SUCCESS) { "Search results failed: ${result.resultCode}" }
        return result.value.orEmpty()
    }

    suspend fun play(item: MediaItem) {
        val browser = browser()
        browser.setMediaItem(item)
        browser.prepare()
        browser.play()
    }
}

internal class CarBrowseScreen(
    carContext: CarContext,
    private val media: CarMediaConnection,
    private val parentId: String,
    private val title: CharSequence,
    private val page: Int = 0,
) : Screen(carContext) {
    private var sections: List<Section<*>>? = null
    private var loadJob: Job? = null

    private val pageSize =
        minOf(limit(ConstraintManager.CONTENT_LIMIT_TYPE_GRID), limit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST))
            .minus(1)
            .coerceAtLeast(1)

    init {
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = load()
            },
        )
    }

    private fun load() {
        loadJob?.cancel()
        loadJob =
            lifecycleScope.launch {
                sections =
                    try {
                        val items = media.children(parentId, page, pageSize)
                        val more = items.size >= pageSize
                        val inline = if (parentId == AutomotiveMediaIds.ROOT && page == 0) inlineSections(items) else emptyList()
                        inline + folderSections(items.titled(), more)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.w(error, "Car templates could not load %s", parentId)
                        sections ?: listOf(errorSection())
                    }
                invalidate()
            }
    }

    private fun errorSection(): RowSection =
        RowSection
            .Builder()
            .setTitle(carContext.getString(R.string.error_unknown))
            .addItem(
                Row
                    .Builder()
                    .setTitle(carContext.getString(R.string.retry))
                    .setOnClickListener {
                        sections = null
                        invalidate()
                        load()
                    }.build(),
            ).build()

    override fun onGetTemplate(): Template {
        val header =
            Header
                .Builder()
                .setStartHeaderAction(if (parentId == AutomotiveMediaIds.ROOT && page == 0) Action.APP_ICON else Action.BACK)
                .setTitle(title)
                .addEndHeaderAction(
                    Action
                        .Builder()
                        .setIcon(carIcon(carContext, R.drawable.shortcut_search))
                        .setOnClickListener { screenManager.pushWithinLimit(CarSearchScreen(carContext, media)) }
                        .build(),
                ).build()
        val template =
            SectionedItemTemplate
                .Builder()
                .setHeader(header)
                .addAction(
                    Action
                        .Builder(Action.MEDIA_PLAYBACK)
                        .setOnClickListener { screenManager.pushWithinLimit(CarNowPlayingScreen(carContext, media)) }
                        .build(),
                )
        val loaded = sections ?: return template.setLoading(true).build()
        return template.setSections(loaded).build()
    }

    private suspend fun inlineSections(folders: List<MediaItem>): List<Section<*>> =
        INLINE_ROOT_FOLDERS.mapNotNull { id ->
            val folder = folders.firstOrNull { it.mediaId == id } ?: return@mapNotNull null
            val items =
                try {
                    media.children(id, 0, pageSize).titled()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.w(error, "Car templates could not load %s", id)
                    emptyList()
                }
            if (items.isEmpty()) return@mapNotNull null
            GridSection
                .Builder()
                .setTitle(title(folder))
                .setItems(items.map(::gridItem))
                .build()
        }

    private fun folderSections(
        items: List<MediaItem>,
        more: Boolean,
    ): List<Section<*>> {
        val (browsable, playable) = items.partition { it.mediaMetadata.isBrowsable == true }
        val rows = playable.map { item -> mediaRow(item) { openMediaItem(media, item) } } + listOfNotNull(if (more) moreRow() else null)
        return buildList {
            if (browsable.isNotEmpty()) add(GridSection.Builder().setItems(browsable.map(::gridItem)).build())
            if (rows.isNotEmpty() || browsable.isEmpty()) {
                add(
                    RowSection
                        .Builder()
                        .setItems(rows)
                        .setNoItemsMessage(carContext.getString(R.string.search_no_results))
                        .build(),
                )
            }
        }
    }

    private fun moreRow(): Row =
        Row
            .Builder()
            .setTitle(carContext.getString(R.string.more))
            .setBrowsable(true)
            .setOnClickListener {
                screenManager.pushWithinLimit(CarBrowseScreen(carContext, media, parentId, title, page + 1))
            }.build()

    private fun limit(type: Int): Int = carContext.getCarService(ConstraintManager::class.java).getContentLimit(type)

    private fun gridItem(item: MediaItem): GridItem {
        val metadata = item.mediaMetadata
        val builder =
            GridItem
                .Builder()
                .setTitle(title(item))
                .setOnClickListener { openMediaItem(media, item) }
        metadata.subtitle?.takeIf { it.isNotBlank() }?.let(builder::setText)
        val image = item.mediaMetadata.artworkUri?.let { squareMediaArtworkUri(carContext.packageName, it) }
        builder.setImage(artwork(image) ?: CarIcon.APP_ICON)
        return builder.build()
    }
}

private fun List<MediaItem>.titled() = filterNot { it.mediaMetadata.title.isNullOrBlank() }

private fun title(item: MediaItem): CharSequence = requireNotNull(item.mediaMetadata.title)

private fun artwork(uri: Uri?): CarIcon? =
    uri
        ?.takeIf { it.scheme == "content" }
        ?.let { CarIcon.Builder(IconCompat.createWithContentUri(it)).build() }

private fun carIcon(
    carContext: CarContext,
    @DrawableRes icon: Int,
): CarIcon =
    CarIcon
        .Builder(IconCompat.createWithResource(carContext, icon))
        .setTint(CarColor.DEFAULT)
        .build()

private fun mediaRow(
    item: MediaItem,
    secondaryText: CharSequence? = null,
    onClick: (() -> Unit)?,
): Row {
    val metadata = item.mediaMetadata
    val builder =
        Row
            .Builder()
            .setTitle(title(item))
            .setBrowsable(metadata.isBrowsable == true)
    (metadata.subtitle ?: metadata.artist)?.takeIf { it.isNotBlank() }?.let(builder::addText)
    secondaryText?.let(builder::addText)
    onClick?.let { click -> builder.setOnClickListener { click() } }
    artwork(metadata.artworkUri)?.let { builder.setImage(it, Row.IMAGE_TYPE_LARGE) }
    return builder.build()
}

private fun Screen.openMediaItem(
    media: CarMediaConnection,
    item: MediaItem,
) {
    if (item.mediaMetadata.isBrowsable == true) {
        screenManager.pushWithinLimit(CarBrowseScreen(carContext, media, item.mediaId, title(item)))
        return
    }
    lifecycleScope.launch {
        try {
            media.play(item)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Car templates could not play %s", item.mediaId)
        }
    }
    screenManager.pushWithinLimit(CarNowPlayingScreen(carContext, media))
}

internal class CarNowPlayingScreen(
    carContext: CarContext,
    private val media: CarMediaConnection,
) : Screen(carContext) {
    private var failed = false

    init {
        if (!media.tokenRegistered.value) {
            lifecycleScope.launch {
                try {
                    media.connect()
                    media.tokenRegistered.first { it }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.w(error, "Car templates could not connect to playback")
                    failed = true
                }
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val header =
            Header
                .Builder()
                .setStartHeaderAction(Action.BACK)
                .setTitle(carContext.getString(R.string.now_playing))
                .addEndHeaderAction(
                    Action
                        .Builder()
                        .setIcon(carIcon(carContext, R.drawable.ic_car_queue))
                        .setOnClickListener { screenManager.pushWithinLimit(CarQueueScreen(carContext, media)) }
                        .build(),
                ).build()
        if (failed) {
            return SectionedItemTemplate
                .Builder()
                .setHeader(header)
                .addSection(RowSection.Builder().setNoItemsMessage(carContext.getString(R.string.error_unknown)).build())
                .build()
        }
        if (!media.tokenRegistered.value) {
            return SectionedItemTemplate
                .Builder()
                .setHeader(header)
                .setLoading(true)
                .build()
        }
        return MediaPlaybackTemplate.Builder().setHeader(header).build()
    }
}

internal class CarSearchScreen(
    carContext: CarContext,
    private val media: CarMediaConnection,
) : Screen(carContext) {
    private var query = ""
    private var results: List<MediaItem>? = null
    private var loading = false
    private var failed = false
    private var searchJob: Job? = null
    private val pageSize =
        carContext.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)

    private val callback =
        object : SearchTemplate.SearchCallback {
            override fun onSearchSubmitted(searchText: String) = search(searchText.trim())
        }

    private fun search(text: String) {
        if (text.isEmpty()) return
        query = text
        loading = true
        failed = false
        invalidate()
        searchJob?.cancel()
        searchJob =
            lifecycleScope.launch {
                results =
                    try {
                        media.search(text, pageSize).titled()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.w(error, "Car templates could not search")
                        failed = true
                        emptyList()
                    }
                loading = false
                invalidate()
            }
    }

    override fun onGetTemplate(): Template {
        val template =
            SearchTemplate
                .Builder(callback)
                .setHeaderAction(Action.BACK)
                .setSearchHint(carContext.getString(R.string.search_music))
                .setInitialSearchText(query)
                .setShowKeyboardByDefault(query.isEmpty())
        if (loading) return template.setLoading(true).build()
        val list = ItemList.Builder()
        results?.let { items ->
            items.forEach { item -> list.addItem(mediaRow(item) { openMediaItem(media, item) }) }
            list.setNoItemsMessage(carContext.getString(if (failed) R.string.error_unknown else R.string.search_no_results))
        }
        return template.setItemList(list.build()).build()
    }
}

internal class CarQueueScreen(
    carContext: CarContext,
    private val media: CarMediaConnection,
    private val firstIndex: Int? = null,
) : Screen(carContext) {
    private var player: Player? = null
    private var failed = false
    private val listener =
        object : Player.Listener {
            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) {
                if (events.containsAny(
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                    )
                ) {
                    invalidate()
                }
            }
        }

    init {
        lifecycleScope.launch {
            try {
                player = media.player().also { it.addListener(listener) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Car templates could not load the queue")
                failed = true
            }
            invalidate()
        }
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    player?.removeListener(listener)
                }
            },
        )
    }

    override fun onGetTemplate(): Template {
        val header =
            Header
                .Builder()
                .setStartHeaderAction(Action.BACK)
                .setTitle(carContext.getString(R.string.queue))
                .build()
        val template = SectionedItemTemplate.Builder().setHeader(header)
        val player = player
        if (player == null && !failed) return template.setLoading(true).build()
        val section =
            RowSection
                .Builder()
                .setNoItemsMessage(carContext.getString(if (failed) R.string.error_unknown else R.string.nothing_to_show))
        if (player != null) {
            val current = player.currentMediaItemIndex
            val limit =
                carContext.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
            val count = player.mediaItemCount
            val start =
                when {
                    firstIndex != null && firstIndex < count -> firstIndex

                    firstIndex != null -> (count - limit).coerceAtLeast(0)

                    else -> current.coerceAtMost(count - limit).coerceAtLeast(0)
                }
            val end = if (count - start <= limit) count else start + limit - 1
            val selectable = player.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
            for (index in start until end) {
                val item = player.getMediaItemAt(index)
                if (item.mediaMetadata.title.isNullOrBlank()) continue
                val playing = if (index == current) carContext.getString(R.string.now_playing) else null
                section.addItem(mediaRow(item, playing, if (selectable) ({ select(player, item) }) else null))
            }
            if (end < count) {
                section.addItem(
                    Row
                        .Builder()
                        .setTitle(carContext.getString(R.string.more))
                        .setBrowsable(true)
                        .setOnClickListener { screenManager.pushWithinLimit(CarQueueScreen(carContext, media, end)) }
                        .build(),
                )
            }
        }
        return template.addSection(section.build()).build()
    }

    private fun select(
        player: Player,
        item: MediaItem,
    ) {
        val stillQueued = (0 until player.mediaItemCount).any { player.getMediaItemAt(it).mediaId == item.mediaId }
        if (!stillQueued ||
            !player.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM) ||
            !player.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM)
        ) {
            invalidate()
            return
        }
        player.setMediaItem(item)
        player.play()
        while (screenManager.top is CarQueueScreen) screenManager.pop()
        if (screenManager.top !is CarNowPlayingScreen) screenManager.pushWithinLimit(CarNowPlayingScreen(carContext, media))
    }
}
