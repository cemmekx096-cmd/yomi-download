package id.yomi.app.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import id.yomi.app.R
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.ui.shell.badgeText
import id.yomi.app.ui.theme.YomiTheme
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.ThemeMode

/**
 * Kartu poster untuk grid. Stateless: lencana sudah dihitung engine dan datang lewat
 * [SeriesSummary.badges]. Hati ([showHeart]) hanya diminta layar sumber, teks "N ep"
 * ([showDownloadedCount]) hanya diminta Home > Unduhan.
 */
@Composable
fun PosterCard(
    series: SeriesSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showHeart: Boolean = false,
    showNewEpisodeBadge: Boolean = true,
    showDownloadedCount: Boolean = false,
) {
    val spec = posterBadgeSpec(series.badges, showHeart, showNewEpisodeBadge)
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            val cover = series.coverUrl
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = series.title.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            BadgeLayer(spec)
        }
        Text(
            text = series.title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        val downloaded = series.badges.downloadedEpisodeCount
        if (showDownloadedCount && downloaded > 0) {
            Text(
                text = stringResource(R.string.poster_downloaded_count, downloaded),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun BoxScope.BadgeLayer(spec: PosterBadgeSpec) {
    val colors = MaterialTheme.colorScheme
    if (spec.heart) {
        PosterBadge(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp),
            container = colors.primary,
            content = colors.onPrimary,
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.poster_badge_favorite),
                modifier = Modifier.size(14.dp),
            )
        }
    }
    val newCount = spec.newCount
    if (newCount != null) {
        PosterBadge(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            container = colors.primary,
            content = colors.onPrimary,
        ) {
            Text(text = badgeText(newCount), style = MaterialTheme.typography.labelSmall)
        }
    }
    val percent = spec.percent
    if (spec.completed) {
        PosterBadge(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp),
            container = colors.tertiary,
            content = colors.onTertiary,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.poster_badge_completed),
                modifier = Modifier.size(14.dp),
            )
        }
    } else if (percent != null) {
        PosterBadge(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp),
            container = colors.secondaryContainer,
            content = colors.onSecondaryContainer,
        ) {
            Text(text = "$percent%", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun PosterBadge(
    modifier: Modifier,
    container: Color,
    content: Color,
    body: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = body,
        )
    }
}

private fun sample(title: String, badges: PosterBadges) = SeriesSummary(
    id = SeriesId("demo:$title"),
    sourceId = SourceId("demo"),
    title = title,
    coverUrl = null,
    badges = badges,
)

@Preview(showBackground = true, name = "Terang")
@Composable
private fun PosterCardPreview() {
    YomiTheme(display = DisplaySettings(themeMode = ThemeMode.LIGHT)) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PosterCard(
                series = sample("The Remarried Empress", PosterBadges(isFavorite = true, newEpisodeCount = 2, watchedPercent = 41)),
                onClick = {},
                showHeart = true,
                modifier = Modifier.weight(1f),
            )
            PosterCard(
                series = sample("Perfect Crown", PosterBadges(isFavorite = true, watchedPercent = 100, isCompleted = true, downloadedEpisodeCount = 4)),
                onClick = {},
                showDownloadedCount = true,
                modifier = Modifier.weight(1f),
            )
            PosterCard(
                series = sample("True Beauty", PosterBadges()),
                onClick = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}
