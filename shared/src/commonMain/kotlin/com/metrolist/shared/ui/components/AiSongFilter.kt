package com.metrolist.shared.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.metrolist.shared.backup.isYouTubeVideoId
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.AiSongLabels
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.navigation.LocalContentObscured
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SearchSuggestions.visibleRecommendations(): List<YTItem> = recommendedItems.withoutAiLabeled()

@Composable
fun <T : YTItem> List<T>.withoutAiLabeled(): List<T> {
    val labeled = aiLabeledIds()
    return remember(this, labeled) {
        if (labeled.isEmpty()) this else filterNot { it is SongItem && it.canCheckAiLabel && it.id in labeled }
    }
}

@Composable
internal fun aiLabeledIds(): Set<String> =
    if (Settings.shared.blockAiSlopArtists) AiSongLabels.labels.collectAsState().value else emptySet()

private val SongItem.canCheckAiLabel get() = !isLocal && !isUploaded && !isUnavailable && !isPodcast

@Composable
fun YTItem.isAiLabeled(): Boolean {
    if (this !is SongItem || !canCheckAiLabel) return false
    return isAiLabeled(id)
}

@Composable
internal fun isAiLabeled(id: String): Boolean {
    if (!Settings.shared.blockAiSlopArtists || !isYouTubeVideoId(id)) return false
    val labels = AiSongLabels.labels.collectAsState()
    if (remember(id, labels) { derivedStateOf { id in labels.value } }.value) return true
    if (AiSongLabels.isFreshlyChecked(id)) return false
    if (!LocalRootContentActive.current || LocalContentObscured.current) return false
    val visualWork = LocalVisualWorkActive.current
    LaunchedEffect(id, visualWork) {
        visualWork.collectLatest { visible ->
            if (!visible) return@collectLatest
            delay(300)
            AiSongLabels.checkVisibleSong(id)
        }
    }
    return false
}
