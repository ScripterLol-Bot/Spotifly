package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.RadioQueuePage
import com.metrolist.shared.model.RadioRecommendationHistory
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.buildRadioQueueRecommendations
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.playback.QUEUE_SOURCE_AUTO_MIX
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DesktopQueueRadio(
    private val scope: CoroutineScope,
    private val queue: MusicQueue,
    private val onQueueChanged: () -> Unit,
    private val radio: suspend (String) -> RadioQueuePage = { GlobalYouTubeRepository.instance.startRadioQueue(it) },
    private val isBlocked: (SongItem) -> Boolean = BlockedContent::isHiddenFromFeeds,
    private val continueRadio: suspend (String) -> RadioQueuePage = { GlobalYouTubeRepository.instance.continueRadioQueue(it) },
    private val autoLoadMore: () -> Boolean = { Settings.shared.autoLoadMore },
    private val recommendationHistory: RadioRecommendationHistory = RadioRecommendationHistory(),
) {
    private val mutex = Mutex()
    private var prefetchJob: Job? = null
    private val queuedIds = linkedSetOf<String>()
    private var continuation: String? = null
    private var pendingPage: RadioQueuePage? = null

    private var pendingClassicSongs: List<SongItem> = emptyList()
    private var radioClassicMode: Boolean = Settings.shared.classicRecommendations

    fun reset() {
        cancelPrefetch()
        continuation = null
        pendingPage = null
        pendingClassicSongs = emptyList()
    }

    fun acceptBootstrap(bootstrap: DesktopRadioBootstrap) {
        cancelPrefetch()
        continuation = bootstrap.page.continuation
        pendingPage = null
        radioClassicMode = bootstrap.classic
        pendingClassicSongs = emptyList()
    }

    fun cancelPrefetch() {
        prefetchJob?.cancel()
        prefetchJob = null
    }

    fun syncQueue() {
        queuedIds.clear()
        queuedIds.addAll(
            queue.items.value
                .map(SongItem::id)
                .filter(String::isNotBlank),
        )
    }

    fun prefetch(
        seed: SongItem,
        shouldCommit: () -> Boolean,
    ) {
        if (prefetchJob?.isActive == true) return
        var job: Job? = null
        job =
            scope.launch {
                try {
                    load(6, seed, playImmediately = false, shouldCommit)
                } finally {
                    if (prefetchJob === job) prefetchJob = null
                }
            }
        prefetchJob = job
    }

    suspend fun load(
        limit: Int,
        seed: SongItem,
        playImmediately: Boolean,
        shouldCommit: () -> Boolean,
        acceptCandidate: (suspend (MusicQueueSnapshot) -> Boolean)? = null,
    ): SongItem? {
        val classic = Settings.shared.classicRecommendations

        fun canLoad() = autoLoadMore() && shouldCommit() && Settings.shared.classicRecommendations == classic
        if (!canLoad()) return null
        return mutex.withLock {
            if (!canLoad()) return@withLock null
            if (playImmediately && queue.currentIndex.value + 1 < queue.items.value.size) {
                return@withLock queue.getNext()?.also { onQueueChanged() }
            }
            if (seed.id.isBlank()) return@withLock null
            try {
                if (radioClassicMode != classic) {
                    radioClassicMode = classic
                    continuation = null
                    pendingPage = null
                    pendingClassicSongs = emptyList()
                }

                fun currentFilter(songs: List<SongItem>): List<SongItem> =
                    buildRadioQueueRecommendations(
                        songs,
                        queue.items.value.mapTo(mutableSetOf(), SongItem::id) + queuedIds + seed.id,
                        QUEUE_SOURCE_AUTO_MIX,
                        isBlocked,
                        songsOnly = queue.recommendationsSongsOnly,
                    )
                val buffered = if (classic) currentFilter(pendingClassicSongs) else emptyList()
                var page = pendingPage
                if (buffered.size < limit && page == null) {
                    val token = continuation
                    val firstPage =
                        try {
                            if (token == null) radio(seed.id) else continueRadio(token)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            if (buffered.isEmpty()) throw error
                            null
                        }
                    page =
                        firstPage?.let {
                            recommendationHistory.select(
                                firstPage = it,
                                classic = classic,
                                filter = ::currentFilter,
                                isCurrent = ::canLoad,
                                loadMore = continueRadio,
                            ) ?: return@withLock null
                        }
                }
                if (!canLoad()) return@withLock null
                val fetched = page?.songs.orEmpty()
                val available = currentFilter(buffered + fetched)
                val candidates = available.take(limit)
                if (acceptCandidate != null) {
                    pendingPage = page
                    val current = queue.snapshot()
                    val candidate =
                        MusicQueue().apply {
                            restore(current)
                            candidates
                                .filterNot { it.id in queuedIds || current.displayedItems.any { queued -> queued.id == it.id } }
                                .forEach { addToQueue(it.copy(queueSourceTitle = QUEUE_SOURCE_AUTO_MIX)) }
                        }
                    if (!acceptCandidate(candidate.snapshot()) || !canLoad() || queue.snapshots.value != current) return@withLock null
                }
                pendingPage = null
                if (page != null) continuation = page.continuation
                pendingClassicSongs = if (classic) available.drop(limit) else emptyList()
                var changed = false
                for (song in candidates) {
                    if (song.id in queuedIds || queue.items.value.any { it.id == song.id }) continue
                    queue.addToQueue(song.copy(queueSourceTitle = QUEUE_SOURCE_AUTO_MIX))
                    queuedIds.add(song.id)
                    changed = true
                }
                recommendationHistory.remember(candidates)
                val next = if (playImmediately) queue.getNext() else null
                if (changed || next != null) onQueueChanged()
                next
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (acceptCandidate != null) throw error
                Logger.w("PlayerState", "Failed to load recommendations (${error::class.simpleName})")
                null
            }
        }
    }
}
