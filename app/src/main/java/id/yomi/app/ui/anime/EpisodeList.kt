// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeList.kt
package id.yomi.app.ui.anime

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import id.yomi.app.R
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.ui.component.EmptyState

/**
 * Baris-baris episode, atau keadaan kosong. Dipanggil di dalam LazyColumn milik lembar episode
 * ([EpisodeSheetList]). Judul "Episode (n)" ada di kepala lembar, bukan di sini. Tanpa state sendiri:
 * semua dari [state] dan [actions].
 */
fun LazyListScope.episodeItems(state: AnimeUiState, actions: AnimeActions) {
    when {
        state.totalEpisodeCount == 0 && state.episodes.isEmpty() -> item(key = "episodes-empty") {
            EmptyState(message = stringResource(R.string.anime_episodes_empty))
        }
        state.episodes.isEmpty() -> item(key = "episodes-filtered-empty") {
            EmptyState(message = stringResource(R.string.anime_episodes_filtered_empty))
        }
        else -> {
            val selectionActive = state.selected.isNotEmpty()
            val currentId = state.resume?.episodeId
            items(
                items = state.episodes,
                key = { episode -> episode.id.value },
                contentType = { "episode" },
            ) { episode ->
                EpisodeListItem(
                    episode = episode,
                    options = state.options,
                    isSelected = episode.id in state.selected,
                    isCurrent = episode.id == currentId,
                    titlesVary = state.episodeTitlesVary,
                    selectionActive = selectionActive,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun EpisodeListItem(
    episode: Episode,
    options: EpisodeListOptions,
    isSelected: Boolean,
    isCurrent: Boolean,
    titlesVary: Boolean,
    selectionActive: Boolean,
    actions: AnimeActions,
) {
    EpisodeSwipeRow(
        episode = episode,
        enabled = !selectionActive,
        onBookmark = { actions.onSwipeBookmark(episode.id) },
        onWatched = { actions.onSwipeWatched(episode.id) },
    ) {
        EpisodeRow(
            episode = episode,
            options = options,
            isSelected = isSelected,
            isCurrent = isCurrent,
            titlesVary = titlesVary,
            // Saat mode pilih aktif, ketuk berarti memilih; selain itu membuka episode.
            onClick = {
                if (selectionActive) actions.onToggleSelect(episode.id) else actions.onEpisode(episode.id)
            },
            onLongClick = { actions.onToggleSelect(episode.id) },
            onDownloadAction = { action -> actions.onEpisodeDownload(episode.id, action) },
        )
    }
}
