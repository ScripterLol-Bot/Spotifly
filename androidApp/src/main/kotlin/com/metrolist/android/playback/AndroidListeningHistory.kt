package com.metrolist.android.playback

import android.os.SystemClock
import com.metrolist.android.data.LocalPlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ListeningHistoryClock
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AndroidListeningHistory(
    private val player: AndroidPlaybackPlayer,
    private val castState: StateFlow<CastState>,
    private val scope: CoroutineScope,
    private val recordPlay: suspend (SongItem, Long, LocalPlay) -> Unit,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var pendingWrite: Job? = null
    private var session = LocalPlay()
    private var tailSession = LocalPlay()
    private var queuedMs = 0L
    private var listeningSongId: String? = null
    private var lastListeningSong: SongItem? = null
    private var listeningClock = ListeningHistoryClock(nowMs)

    private var tailSong: SongItem? = null
    private var tailClock: ListeningHistoryClock? = null
    private var listeningIsPlaying: Boolean = false
    private var continuedRequestId: Long? = null

    private val reportingEnabledState = MutableStateFlow(true)
    val reportingEnabled = reportingEnabledState.asStateFlow()

    @Volatile
    var enabled = true
        private set

    @Synchronized
    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        reportingEnabledState.value = value
        if (!value) {
            session = LocalPlay()
            queuedMs = 0L
            tailSong = null
            tailClock = null
            listeningSongId = null
            lastListeningSong = null
            listeningClock.reset()
            listeningIsPlaying = false
        } else {
            val song = player.currentSong.value
            listeningSongId = song?.id
            lastListeningSong = song
            listeningClock.reset()
            listeningIsPlaying = isPlaybackActive(player, castState)
            listeningClock.update(listeningIsPlaying, Settings.shared.pauseListenHistory)
        }
    }

    fun start() {
        scope.launch {
            while (isActive) {
                delay(1000)
                checkpoint()
            }
        }
        scope.launch {
            snapshotFlow { Settings.shared.pauseListenHistory }.collect(::onHistoryPausedChanged)
        }
        scope.launch {
            observeAndroidScrobbles(
                player,
                castState,
                continuesPlayback = { it != null && it == continuedRequestId },
                onState = ::onPlaybackState,
            )
        }
        scope.launch {
            player.fadingOutSongId.collect(::onFadingOutSongChanged)
        }
    }

    fun continueSessionOnRequest(requestId: Long) {
        continuedRequestId = requestId
    }

    @Synchronized
    private fun checkpoint() {
        if (!enabled || !listeningIsPlaying || Settings.shared.pauseListenHistory) return
        val elapsed = listeningClock.elapsedMs()
        if (queuedMs == 0L || elapsed - queuedMs >= 30000L) {
            recordIfQualified(lastListeningSong, elapsed, session)
        }
    }

    @Synchronized
    internal fun onPlaybackState(
        song: SongItem?,
        playing: Boolean,
        newPlayback: Boolean,
    ) {
        if (!enabled) return
        if (newPlayback || song?.id != listeningSongId) {
            val outgoing = lastListeningSong
            val tailPlayedMs = outgoing?.takeIf { tailSong == null }?.let { player.fadingOutPlayedSampler(it.id) }
            if (outgoing != null && tailPlayedMs != null) {
                tailSong = outgoing
                tailSession = session
                tailClock = listeningClock.also { it.followPlayed(tailPlayedMs) }
                listeningClock = ListeningHistoryClock(nowMs)
                listeningIsPlaying = false
            } else {
                finishSession()
            }
            session = LocalPlay()
            queuedMs = 0L
            lastListeningSong = song
            listeningSongId = song?.id
        }
        listeningIsPlaying = playing
        listeningClock.update(playing, Settings.shared.pauseListenHistory)
        if (!playing) recordIfQualified(lastListeningSong, listeningClock.elapsedMs(), session)
    }

    @Synchronized
    internal fun onHistoryPausedChanged(paused: Boolean) {
        listeningClock.update(enabled && listeningIsPlaying, paused)
        tailClock?.setHistoryPaused(paused)
    }

    @Synchronized
    private fun onFadingOutSongChanged(songId: String?) {
        if (songId != tailSong?.id) finishTailSession()
    }

    private fun finishTailSession() {
        val song = tailSong ?: return
        val playTime = tailClock?.elapsedMs() ?: 0L
        tailSong = null
        tailClock = null
        recordIfQualified(song, playTime, tailSession)
    }

    private fun finishSession() {
        val song = lastListeningSong
        val playTime = listeningClock.elapsedMs()
        lastListeningSong = null
        listeningSongId = null
        listeningClock.reset()
        listeningIsPlaying = false
        recordIfQualified(song, playTime, session)
    }

    private fun recordIfQualified(
        song: SongItem?,
        playTime: Long,
        play: LocalPlay,
    ) {
        if (song != null && enabled && !Settings.shared.pauseListenHistory &&
            (playTime >= Settings.shared.historyDuration * 1000L || (play === session && queuedMs > 0L))) {
            if (play === session) {
                if (playTime <= queuedMs) return
                queuedMs = playTime
            }
            val previousWrite = pendingWrite
            pendingWrite =
                writerScope.launch {
                    previousWrite?.join()
                    recordLocalPlayIfQualified(song, playTime, play)
                }
        }
    }

    @Synchronized
    fun flush(): Job? {
        finishTailSession()
        finishSession()
        val write = pendingWrite
        if (write == null) writerScope.cancel() else write.invokeOnCompletion { writerScope.cancel() }
        return write
    }

    private suspend fun recordLocalPlayIfQualified(
        song: SongItem,
        playTimeMs: Long,
        play: LocalPlay,
    ) {
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                recordPlay(song, playTimeMs, play)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
        }
    }
}
