package com.metrolist.shared.utils

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SongShareLink

object ShareUrls {
    private const val MUSIC_DOMAIN = "https://music.youtube.com"

    fun song(
        videoId: String,
        startSeconds: Long? = null,
    ): String =
        if (startSeconds == null && Settings.shared.songShareLink == SongShareLink.SONG_LINK.name) {
            "https://song.link/y/$videoId"
        } else {
            youtubeMusicSong(videoId, startSeconds)
        }

    fun youtubeMusicSong(
        videoId: String,
        startSeconds: Long? = null,
    ): String = "$MUSIC_DOMAIN/watch?v=$videoId" + (startSeconds?.let { "&t=${it.coerceAtLeast(0)}s" } ?: "")

    fun party(
        roomCode: String,
        usePartyParam: Boolean = true,
    ): String =
        if (usePartyParam) {
            "https://spotifly-web.vercel.app/party?r=$roomCode"
        } else {
            "https://spotifly-web.vercel.app/listen?code=$roomCode"
        }

    fun playlist(playlistId: String): String = "$MUSIC_DOMAIN/playlist?list=${playlistId.removePrefix("VL")}"

    fun album(albumId: String): String = "$MUSIC_DOMAIN/browse/$albumId"

    fun artist(artistId: String): String = "$MUSIC_DOMAIN/channel/$artistId"

    fun podcast(podcastId: String): String = "$MUSIC_DOMAIN/browse/$podcastId"
}
