// path: app/src/main/java/id/yomi/app/ui/anime/AnimeHeader.kt
package id.yomi.app.ui.anime

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesOrigin
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId
import id.yomi.app.contract.ThemeMode
import id.yomi.app.ui.theme.YomiTheme

private val CoverWidth = 120.dp

/** Ruang untuk bilah atas yang melayang di atas header (bilah atas dipasang oleh AnimeScreen). */
private val TopBarSpace = 56.dp
private val BackdropBlur = 24.dp
private const val BACKDROP_IMAGE_ALPHA = 0.35f
private val InfoLabelWidth = 104.dp
private val FavoriteButtonHeight = 36.dp
private val FavoriteButtonPadding = PaddingValues(horizontal = 12.dp)

/**
 * Header halaman anime: latar poster buram, poster (ketuk memperbesar), judul, tombol Disukai kecil,
 * kartu info (Sumber, Terjemahan, Status, Episode), deskripsi, dan tag genre.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeHeader(
    series: Series,
    episodeCount: Int,
    onCover: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSource: () -> Unit,
    onGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HeaderTop(series = series, onCover = onCover, onToggleFavorite = onToggleFavorite)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            InfoCard(series = series, episodeCount = episodeCount, onOpenSource = onOpenSource)
            Description(series = series)
            if (series.genres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    series.genres.forEach { genre ->
                        SuggestionChip(onClick = { onGenre(genre) }, label = { Text(genre) })
                    }
                }
            }
        }
    }
}

/** Bagian atas: latar poster di belakang, lalu poster kecil, judul, dan tombol Disukai. */
@Composable
private fun HeaderTop(series: Series, onCover: () -> Unit, onToggleFavorite: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Backdrop(coverUrl = series.coverUrl, modifier = Modifier.matchParentSize())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 16.dp, end = 16.dp, top = TopBarSpace, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Cover(series = series, onClick = onCover)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                FavoriteButton(favorite = series.isFavorite, onClick = onToggleFavorite)
            }
        }
    }
}

/**
 * Latar dari poster yang sama: diburamkan (Android 12 ke atas), dipudarkan, lalu menyatu ke warna latar
 * aplikasi di bagian bawah. Karena dipudarkan ke warna tema, teks tetap terbaca di mode terang dan gelap.
 */
@Composable
private fun Backdrop(coverUrl: String?, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    Box(modifier = modifier.clipToBounds()) {
        if (coverUrl != null) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = BACKDROP_IMAGE_ALPHA,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(BackdropBlur, BlurredEdgeTreatment.Unbounded),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to background)),
        )
    }
}

@Composable
private fun Cover(series: Series, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(CoverWidth)
            .aspectRatio(2f / 3f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = stringResource(R.string.anime_cover_open), onClick = onClick),
    ) {
        val cover = series.coverUrl
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = series.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = series.title.take(1).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/** Tombol Disukai kecil (tinggi 36dp). Area sentuhnya tetap 48dp berkat bawaan Material. */
@Composable
private fun FavoriteButton(favorite: Boolean, onClick: () -> Unit) {
    val buttonModifier = Modifier.height(FavoriteButtonHeight)
    if (favorite) {
        FilledTonalButton(onClick = onClick, modifier = buttonModifier, contentPadding = FavoriteButtonPadding) {
            FavoriteContent(icon = Icons.Filled.Favorite, label = R.string.anime_favorite_on)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = buttonModifier, contentPadding = FavoriteButtonPadding) {
            FavoriteContent(icon = Icons.Filled.FavoriteBorder, label = R.string.anime_favorite_add)
        }
    }
}

@Composable
private fun FavoriteContent(icon: ImageVector, @StringRes label: Int) {
    // Ikon dekoratif: teks tombol sudah menjelaskan statusnya.
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = 6.dp),
    )
}

/** Kartu info: baris "label : isi". Aturan baris yang tampil tetap dari [visibleInfoKinds]. */
@Composable
private fun InfoCard(series: Series, episodeCount: Int, onOpenSource: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            visibleInfoKinds(series).forEach { kind ->
                when (kind) {
                    AnimeInfoKind.SOURCE -> InfoRow(
                        label = stringResource(R.string.anime_info_source),
                        value = series.sourceName ?: stringResource(R.string.anime_source_local),
                        onClick = if (canOpenSource(series)) onOpenSource else null,
                    )
                    AnimeInfoKind.TRANSLATION -> InfoRow(
                        label = stringResource(R.string.anime_info_translation),
                        value = series.languageLabel.orEmpty(),
                    )
                    AnimeInfoKind.STATUS -> InfoRow(
                        label = stringResource(R.string.anime_info_status),
                        value = statusLabel(series.status),
                    )
                    AnimeInfoKind.EPISODES -> InfoRow(
                        label = stringResource(R.string.anime_info_episodes),
                        value = stringResource(R.string.anime_info_episodes_value, episodeCount),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickable)
            .heightIn(min = if (onClick != null) 48.dp else 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(InfoLabelWidth),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Judul "Deskripsi" di kiri, tombol "Selengkapnya" di kanan, lalu isinya (dibuka-tutup di tempat). */
@Composable
private fun Description(series: Series) {
    val description = series.description?.trim().orEmpty()
    var expanded by rememberSaveable(series.id.value) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.anime_description_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (descriptionNeedsToggle(description)) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        stringResource(
                            if (expanded) R.string.anime_description_less else R.string.anime_description_more,
                        ),
                    )
                }
            }
        }
        if (description.isEmpty()) {
            Text(
                text = stringResource(R.string.anime_description_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun statusLabel(status: SeriesStatus): String = when (status) {
    SeriesStatus.ONGOING -> stringResource(R.string.anime_status_ongoing)
    SeriesStatus.COMPLETED -> stringResource(R.string.anime_status_completed)
    SeriesStatus.ON_HIATUS -> stringResource(R.string.anime_status_hiatus)
    SeriesStatus.UNKNOWN -> ""
}

private fun sampleSeries(favorite: Boolean) = Series(
    id = SeriesId("demo:sampel"),
    origin = SeriesOrigin.SOURCE,
    sourceId = SourceId("demo"),
    sourceName = "Sumber Demo",
    title = "The Remarried Empress",
    coverUrl = null,
    description = "Seorang permaisuri yang tersisih dari istana diam-diam menyusun rencana untuk merebut kembali kehormatannya. " +
        "Intrik kerajaan, kontrak rahasia, dan seorang pangeran yang sulit ditebak membuat setiap episode penuh kejutan.",
    genres = listOf("Drama", "Romantis", "Fantasi", "Intrik Istana", "Kerajaan"),
    status = SeriesStatus.ONGOING,
    languageTag = "ko",
    languageLabel = "Korea",
    totalEpisodes = 12,
    isFavorite = favorite,
    folderName = null,
)

@Preview(showBackground = true, name = "Header disukai")
@Composable
private fun AnimeHeaderPreview() {
    YomiTheme(display = DisplaySettings()) {
        AnimeHeader(
            series = sampleSeries(favorite = true),
            episodeCount = 12,
            onCover = {},
            onToggleFavorite = {},
            onOpenSource = {},
            onGenre = {},
        )
    }
}

@Preview(showBackground = true, name = "Header belum disukai")
@Composable
private fun AnimeHeaderNotFavoritePreview() {
    YomiTheme(display = DisplaySettings()) {
        AnimeHeader(
            series = sampleSeries(favorite = false),
            episodeCount = 12,
            onCover = {},
            onToggleFavorite = {},
            onOpenSource = {},
            onGenre = {},
        )
    }
}

@Preview(showBackground = true, name = "Header gelap")
@Composable
private fun AnimeHeaderDarkPreview() {
    YomiTheme(display = DisplaySettings(themeMode = ThemeMode.DARK)) {
        AnimeHeader(
            series = sampleSeries(favorite = true),
            episodeCount = 12,
            onCover = {},
            onToggleFavorite = {},
            onOpenSource = {},
            onGenre = {},
        )
    }
}
