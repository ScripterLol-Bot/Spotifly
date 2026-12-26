package com.metrolist.android.ui.screens.settings

import android.util.JsonWriter
import com.metrolist.shared.db.MusicDatabase
import java.io.OutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun MusicDatabase.writeListeningHistory(output: OutputStream): Int {
    var count = 0
    JsonWriter(output.bufferedWriter()).use { json ->
        json.setIndent("  ")
        json.beginArray()
        var before = Long.MAX_VALUE
        while (true) {
            currentCoroutineContext().ensureActive()
            val rows = dao().exportHistoryPage(before)
            if (rows.isEmpty()) break
            for (row in rows) {
                val event = row.event
                val song = row.songs.lastOrNull()
                json.beginObject()
                json.name("title").value(row.snapshot?.title ?: song?.song?.title)
                json.name("artists").value(row.snapshot?.artists ?: song?.artists?.joinToString(", ") { it.name })
                json.name("songId").value(event.songId)
                json.name("playedAt").value(event.timestamp.toString())
                json.name("utcOffsetMinutes").value(event.utcOffsetMinutes as Number?)
                json.name("playTimeMs").value(if (event.playTimeKnown) event.playTime as Number else null)
                json.name("source").value(event.source)
                json.endObject()
                count++
            }
            before = rows.last().event.id
        }
        json.endArray()
    }
    return count
}
