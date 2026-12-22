package com.metrolist.shared.playback

import kotlinx.io.IOException

private const val CACHED_AUDIO_END_TOLERANCE_MS = 5_000L

const val CACHED_AUDIO_PROFILE_ID = "cached-audio"

class IncompleteCachedAudioException(
    positionMs: Long,
    durationMs: Long,
) : IOException("Cached audio ended at ${positionMs}ms of ${durationMs}ms")

fun cachedAudioEndedEarly(
    positionMs: Long,
    containerDurationMs: Long,
    songDurationMs: Long?,
): Boolean {
    fun before(durationMs: Long) = positionMs < durationMs - maxOf(CACHED_AUDIO_END_TOLERANCE_MS, durationMs / 50)
    return positionMs >= 0L && containerDurationMs > 0L && before(containerDurationMs) &&
        (songDurationMs == null || songDurationMs <= 0L || before(songDurationMs))
}
