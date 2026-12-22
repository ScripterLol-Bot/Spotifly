package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem

data class QueuePlaybackRequest(
    val requestId: Long,
    val song: SongItem,
    val positionMs: Long = 0L,
    val resumePlayback: Boolean = true,
    val backward: Boolean = false,
    val castAutoplay: Boolean? = null,
)
