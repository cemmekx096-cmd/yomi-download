// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeRow.kt
package id.yomi.app.ui.anime

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.SeriesId
import id.yomi.app.ui.component.VideoFrameImage
import id.yomi.app.ui.theme.YomiTheme

private val ThumbnailWidth = 96.dp
private const val WATCHED_ALPHA = 0.6f

/**
 * Satu baris episode di lembar bawah: judul (atau "Episode N"), waktu unggah, dan progres bila sudah
 * ditonton sebagian. Ringkasan tidak ditampilkan. Episode yang sudah ditonton tampil redup; episode yang akan dilanjutkan ([isCurrent]) diberi tanda putar dan judul
 * tebal; yang sedang dipilih diberi warna. Gambar kecil hanya tampil untuk episode offline.
 * Ketuk membuka (atau memilih bila mode pilih aktif), tekan lama memilih. Latar baris sengaja opaque
 * dan sewarna lembar supaya latar geser di belakangnya tidak tembus.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EpisodeRow(
    episode: Episode,
    options: EpisodeListOptions,
    isSelected: Boolean,
    isCurrent: Boolean,
    titlesVary: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownloadAction: (EpisodeDownloadAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val contentAlpha = if (episode.isWatched) WATCHED_ALPHA else 1f
    val rowColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .semantics { selected = isSelected }
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Gambar hanya untuk episode offline (satu frame dari berkas video lokal). Episode online tidak
        // diberi gambar sama sekali, supaya tidak memenuhi cache dengan gambar dari internet.
        val videoUri = episode.localUri
        if (videoUri != null && showsEpisodeThumbnail(episode, options.showThumbnail)) {
            VideoFrameImage(
                videoUri = videoUri,
                modifier = Modifier
                    .width(ThumbnailWidth)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.small)
                    .alpha(contentAlpha),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(contentAlpha),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EpisodeTexts(episode = episode, options = options, isCurrent = isCurrent, titlesVary = titlesVary)
        }
        EpisodeDownloadIndicator(episode = episode, onAction = onDownloadAction)
    }
}

@Composable
private fun EpisodeTexts(episode: Episode, options: EpisodeListOptions, isCurrent: Boolean, titlesVary: Boolean) {
    val showTitle = showsEpisodeTitle(episode, options.displayMode, titlesVary)
    val title = if (showTitle) {
        episode.title.orEmpty()
    } else {
        stringResource(R.string.anime_episode_number, formatEpisodeNumber(episode.number))
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isCurrent) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.anime_episode_current),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (episode.isBookmarked) {
            Icon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = stringResource(R.string.anime_episode_bookmarked),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isCurrent) FontWeight.Bold else null,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val dateLabel = episodeDateLabel(episode)
    if (dateLabel != null) {
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val progress = episodeProgress(episode)
    if (progress != null) {
        val label = if (progress.duration != null) {
            stringResource(R.string.anime_episode_progress, progress.position, progress.duration)
        } else {
            stringResource(R.string.anime_episode_progress_no_total, progress.position)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun previewEpisode(
    number: Int,
    watched: Boolean = false,
    bookmarked: Boolean = false,
    position: Long = 0L,
    state: EpisodeDownloadState = EpisodeDownloadState.NONE,
    percent: Int = 0,
    title: String? = "Pertemuan di balkon istana",
    summary: String? = "Ringkasan singkat episode untuk uji tampilan baris.",
) = Episode(
    id = EpisodeId("demo:sampel#$number"),
    seriesId = SeriesId("demo:sampel"),
    number = number.toFloat(),
    title = title,
    uploadedAtMillis = 1_762_732_800_000L - number * 604_800_000L,
    summary = summary,
    thumbnailUrl = null,
    isWatched = watched,
    isBookmarked = bookmarked,
    watchedPositionMs = position,
    durationMs = 3_614_000L,
    downloadState = state,
    downloadPercent = percent,
    localUri = if (state == EpisodeDownloadState.COMPLETED) "file:///fake/download/demo/E$number.mp4" else null,
)

@Preview(showBackground = true, name = "Baris episode")
@Composable
private fun EpisodeRowPreview() {
    YomiTheme(display = DisplaySettings()) {
        Column {
            EpisodeRow(
                episode = previewEpisode(1, watched = true, state = EpisodeDownloadState.COMPLETED),
                options = EpisodeListOptions(),
                isSelected = false,
                isCurrent = false,
                titlesVary = true,
                onClick = {},
                onLongClick = {},
                onDownloadAction = {},
            )
            EpisodeRow(
                episode = previewEpisode(2, bookmarked = true, position = 1_455_000L, state = EpisodeDownloadState.DOWNLOADING, percent = 45),
                options = EpisodeListOptions(),
                isSelected = false,
                isCurrent = true,
                titlesVary = true,
                onClick = {},
                onLongClick = {},
                onDownloadAction = {},
            )
            EpisodeRow(
                episode = previewEpisode(3, title = null, summary = null, state = EpisodeDownloadState.PAUSED, percent = 60),
                options = EpisodeListOptions(showThumbnail = false, showSummary = false),
                isSelected = true,
                isCurrent = false,
                titlesVary = true,
                onClick = {},
                onLongClick = {},
                onDownloadAction = {},
            )
        }
    }
}
