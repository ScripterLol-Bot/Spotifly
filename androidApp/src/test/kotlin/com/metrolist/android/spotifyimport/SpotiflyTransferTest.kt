package com.metrolist.android.spotifyimport

import android.app.Application
import com.metrolist.android.ui.screens.settings.writeListeningHistory
import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [34])
class SpotiflyTransferTest {
    @Test fun onlyAcceptsPlaylistLinks() {
        val id = "0123456789ABCDEFGHIJKL"
        assertEquals(id, spotifyPlaylistId(" https://open.spotify.com/intl-es/playlist/$id?si=abc "))
        assertEquals(id, spotifyPlaylistId("spotify:playlist:$id"))
        assertNull(spotifyPlaylistId("https://open.spotify.com.example.org/playlist/$id"))
        assertNull(spotifyPlaylistId("https://open.spotify.com/track/$id"))
        assertNull(spotifyPlaylistId("spotify:playlist:short"))
    }

    @Test fun preservesTrackOrderAndSkipsEpisodesAndEmptyLists() {
        val input = """{"playlists":[{"name":"Mix","items":[{"track":{"trackName":"One","artistName":"Sample"}},{"episode":{}},{"track":{"trackName":"Two"}}]},{"name":"Empty","items":[]}]}"""
        val result = readSpotifyExport(input.byteInputStream())
        assertEquals(listOf("One", "Two"), result.playlists.single().tracks.map { it.title })
        assertEquals("Empty", result.failures.single().playlistName)
        assertTrue(runCatching { readSpotifyExport("[]".byteInputStream()) }.isFailure)
    }

    @Test fun historyExcludesPrivateFieldsAcrossPages() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        Settings.replaceSharedForTest(Settings(MapSettings()))
        val database = getDatabaseBuilder(context).build()
        try {
            database.dao().upsert(SongEntity(id = "fixture", title = "Sample"))
            repeat(251) { index ->
                database.dao().insert(Event(
                    songId = "fixture", timestamp = LocalDateTime(2026, 1, 1, 0, 0),
                    playTime = index.toLong(), playTimeKnown = index != 0,
                    remoteAccountKey = "private-account", remoteFeedbackToken = "private-$index",
                ))
            }
            val bytes = ByteArrayOutputStream()
            assertEquals(251, database.writeListeningHistory(bytes))
            val result = bytes.toString("UTF-8")
            assertFalse(result.contains("private-"))
            val rows = JSONArray(result)
            assertEquals(251, rows.length())
            assertEquals(250, rows.getJSONObject(0).getInt("playTimeMs"))
            assertTrue(rows.getJSONObject(250).isNull("playTimeMs"))
        } finally {
            database.close()
            context.deleteDatabase(BACKUP_DATABASE_ENTRY)
            Settings.replaceSharedForTest(null)
        }
    }
}
