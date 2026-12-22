package com.metrolist.desktop.state.playback

import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ListeningHistoryClock
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class DesktopPlaybackHistory(
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val record: suspend (SongItem, Long) -> Unit = { song, playTimeMs ->
        HistoryRepository.recordPlay(song, playTimeMs = playTimeMs)
    },
) {
    var currentSongId: String? = null
        private set
    var currentSong: SongItem? = null
        private set
    private var pendingReplayGeneration: Long? = null
    private var clock = ListeningHistoryClock(nowMs)

    private var tailSong: SongItem? = null
    private var tailClock: ListeningHistoryClock? = null
    private var playing = false
    private var closed = false
    private val finalization = Mutex()

    @Synchronized
    fun elapsedMs(): Long? = currentSongId?.let { clock.elapsedMs() }

    @Synchronized
    fun onPlayingChanged(isPlaying: Boolean) {
        if (closed) return
        playing = isPlaying
        clock.update(playing, Settings.shared.pauseListenHistory)
    }

    @Synchronized
    fun onHistoryPausedChanged(paused: Boolean) {
        if (closed) return
        clock.update(playing, paused)
        tailClock?.setHistoryPaused(paused)
    }

    @Synchronized
    fun reset(
        songId: String?,
        song: SongItem?,
    ) {
        if (closed) return
        pendingReplayGeneration = null
        currentSongId = songId
        currentSong = song
        clock.reset()
        playing = false
    }

    @Synchronized
    fun selectPlayback(
        songId: String,
        generation: Long,
        resumeCurrent: Boolean,
    ): Boolean {
        val replay = songId == currentSongId && (!resumeCurrent || pendingReplayGeneration == generation - 1)
        pendingReplayGeneration = generation.takeIf { replay }
        return replay
    }

    @Synchronized
    fun cancelReplay(generation: Long) {
        if (pendingReplayGeneration == generation) pendingReplayGeneration = null
    }

    @Synchronized
    fun updateMetadata(song: SongItem) {
        if (song.id == currentSongId) currentSong = song.copy(queuePlaylistId = currentSong?.queuePlaylistId)
    }

    @Synchronized
    fun restart(
        song: SongItem,
        isPlaying: Boolean,
    ): Pair<SongItem, Long>? {
        val previous = currentSong?.let { it to (elapsedMs() ?: 0L) }
        reset(song.id, song)
        onPlayingChanged(isPlaying)
        return previous
    }

    suspend fun finalizeSession(
        nextSong: SongItem? = null,
        isPlaying: () -> Boolean,
        reportingEnabled: Boolean,
        minDurationMs: Long,
        pauseHistory: Boolean,
        close: Boolean = false,
        replayGeneration: Long? = null,
        tailPlayedMs: (() -> Long)? = null,
    ) = finalization.withLock {
        val (song, elapsed, tail) =
            synchronized(this) {
                if (closed || (replayGeneration != null && pendingReplayGeneration != replayGeneration)) return@withLock
                val song = currentSong
                val elapsed = elapsedMs() ?: 0L
                val tail = if (close) takeTail() else null
                val playing = nextSong != null && isPlaying()
                if (tailPlayedMs != null && !close && song != null && tailSong == null) {
                    tailSong = song
                    tailClock = clock.also { it.followPlayed(tailPlayedMs) }
                    clock = ListeningHistoryClock(nowMs)
                    reset(nextSong?.id, nextSong)
                    onPlayingChanged(playing)
                    return@withLock
                }
                reset(nextSong?.id, nextSong)
                onPlayingChanged(playing)
                closed = close
                Triple(song, elapsed, tail)
            }
        withContext(NonCancellable) {
            try {
                tail?.let { (tailSong, tailElapsed) ->
                    recordPreviousSong(tailSong, tailElapsed, reportingEnabled, minDurationMs, pauseHistory)
                }
            } finally {
                recordPreviousSong(song, elapsed, reportingEnabled, minDurationMs, pauseHistory)
            }
        }
    }

    @Synchronized
    fun takeTail(): Pair<SongItem, Long>? {
        val song = tailSong ?: return null
        val elapsed = tailClock?.elapsedMs() ?: 0L
        tailSong = null
        tailClock = null
        return song to elapsed
    }

    suspend fun recordPreviousSong(
        song: SongItem?,
        elapsedMs: Long,
        reportingEnabled: Boolean,
        minDurationMs: Long,
        pauseHistory: Boolean,
    ) {
        val playedSong = song ?: return
        if (!reportingEnabled || elapsedMs < minDurationMs || pauseHistory) return
        Logger.i("DeviceConnectReporting", "local-history attempt")
        try {
            withContext(Dispatchers.IO) { record(playedSong, elapsedMs) }
            Logger.i("DeviceConnectReporting", "local-history outcome=success")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w("DeviceConnectReporting", "local-history outcome=failure type=${error::class.simpleName}")
        }
    }
}
