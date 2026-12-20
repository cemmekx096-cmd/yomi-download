// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeSelectionBar.kt
package id.yomi.app.ui.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.EpisodeId
import id.yomi.app.ui.theme.YomiTheme

private val BarHeight = 56.dp
private val ActionBarHeight = 64.dp

/** Bilah atas mode pilih: tutup (X), jumlah dipilih, pilih semua, balik pilihan. */
@Composable
fun EpisodeSelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(BarHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.anime_selection_close))
        }
        Text(
            text = stringResource(R.string.anime_selection_count, count),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.anime_selection_all))
        }
        IconButton(onClick = onInvert) {
            Icon(Icons.Filled.FlipToBack, contentDescription = stringResource(R.string.anime_selection_invert))
        }
    }
}

/**
 * Bilah aksi bawah mode pilih: tandai, tandai ditonton, (hanya bila satu episode dipilih) tandai semua
 * sebelumnya dan sesudahnya, lalu unduh. Ikon berganti arah menurut isi pilihan ([SelectionInfo]).
 */
@Composable
fun EpisodeSelectionActionBar(
    info: SelectionInfo,
    actions: AnimeActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(ActionBarHeight)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { actions.onBookmark(!info.allBookmarked) }) {
                Icon(
                    imageVector = if (info.allBookmarked) Icons.Filled.BookmarkRemove else Icons.Filled.BookmarkAdd,
                    contentDescription = stringResource(
                        if (info.allBookmarked) R.string.anime_action_unbookmark else R.string.anime_action_bookmark,
                    ),
                )
            }
            IconButton(onClick = { actions.onMarkWatched(!info.allWatched) }) {
                Icon(
                    imageVector = if (info.allWatched) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                    contentDescription = stringResource(
                        if (info.allWatched) R.string.anime_action_unwatched else R.string.anime_action_watched,
                    ),
                )
            }
            if (info.singleId != null) {
                IconButton(onClick = actions::onMarkPrevious) {
                    Icon(
                        Icons.Filled.VerticalAlignTop,
                        contentDescription = stringResource(R.string.anime_action_mark_previous),
                    )
                }
                IconButton(onClick = actions::onMarkFollowing) {
                    Icon(
                        Icons.Filled.VerticalAlignBottom,
                        contentDescription = stringResource(R.string.anime_action_mark_following),
                    )
                }
            }
            IconButton(onClick = actions::onDownloadSelected) {
                Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.anime_action_download))
            }
        }
    }
}

private val noActions = object : AnimeActions {
    override fun onBack() = Unit
    override fun onRefresh() = Unit
    override fun onToggleFavorite() = Unit
    override fun onOpenSource() = Unit
    override fun onGenre(genre: String, inLibrary: Boolean) = Unit
    override fun onAlternatives() = Unit
    override fun onSaveCover() = Unit
    override fun onOpenDownloadDialog() = Unit
    override fun onOpenFilter() = Unit
    override fun onOpenSettings() = Unit
}

@Preview(showBackground = true, name = "Bilah mode pilih, satu episode")
@Composable
private fun SelectionBarsSinglePreview() {
    YomiTheme(display = DisplaySettings()) {
        androidx.compose.foundation.layout.Column {
            EpisodeSelectionTopBar(count = 1, onClose = {}, onSelectAll = {}, onInvert = {})
            EpisodeSelectionActionBar(
                info = SelectionInfo(count = 1, allBookmarked = false, allWatched = true, singleId = EpisodeId("demo#1")),
                actions = noActions,
            )
        }
    }
}

@Preview(showBackground = true, name = "Bilah mode pilih, banyak episode")
@Composable
private fun SelectionBarsManyPreview() {
    YomiTheme(display = DisplaySettings()) {
        androidx.compose.foundation.layout.Column {
            EpisodeSelectionTopBar(count = 5, onClose = {}, onSelectAll = {}, onInvert = {})
            EpisodeSelectionActionBar(
                info = SelectionInfo(count = 5, allBookmarked = true, allWatched = false, singleId = null),
                actions = noActions,
            )
        }
    }
}
