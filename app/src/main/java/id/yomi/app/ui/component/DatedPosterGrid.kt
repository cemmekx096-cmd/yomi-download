// path: app/src/main/java/id/yomi/app/ui/component/DatedPosterGrid.kt
package id.yomi.app.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.ui.theme.YomiTheme
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DAY_MS = 86_400_000L

/**
 * Selisih hari antara awal hari [dayStartMillis] dan hari ini (0 = hari ini, 1 = kemarin).
 * [dayStartMillis] adalah awal hari lokal dalam epoch millis, sesuai kontrak [DatedGroup].
 */
fun dayDifference(dayStartMillis: Long, nowMillis: Long, zoneOffsetMillis: Long): Long {
    val todayStart = nowMillis - Math.floorMod(nowMillis + zoneOffsetMillis, DAY_MS)
    return Math.floorDiv(todayStart - dayStartMillis + DAY_MS / 2, DAY_MS)
}

/**
 * Judul kelompok per tanggal. Bila [relative] aktif, hari ini dan kemarin ditulis "Hari ini" dan
 * "Kemarin"; hari lain (dan semua hari bila [relative] mati) diformat oleh [format].
 */
fun dateLabel(
    dayStartMillis: Long,
    nowMillis: Long,
    zoneOffsetMillis: Long,
    relative: Boolean,
    todayText: String,
    yesterdayText: String,
    format: (Long) -> String,
): String {
    if (relative) {
        when (dayDifference(dayStartMillis, nowMillis, zoneOffsetMillis)) {
            0L -> return todayText
            1L -> return yesterdayText
        }
    }
    return format(dayStartMillis)
}

internal fun formatDay(dayStartMillis: Long, pattern: String?): String {
    val format: DateFormat = try {
        if (pattern.isNullOrBlank()) DateFormat.getDateInstance(DateFormat.MEDIUM) else SimpleDateFormat(pattern, Locale.getDefault())
    } catch (e: IllegalArgumentException) {
        DateFormat.getDateInstance(DateFormat.MEDIUM)
    }
    return format.format(Date(dayStartMillis))
}

/**
 * Grid poster yang dikelompokkan per tanggal (Diperbarui, Riwayat). Tiap kelompok diawali judul
 * tanggal selebar layar. Kunci baris diberi awalan tanggal karena satu judul bisa muncul di dua hari.
 */
@Composable
fun DatedPosterGrid(
    groups: List<DatedGroup<SeriesSummary>>,
    onSeries: (SeriesId) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 4,
    relativeDates: Boolean = true,
    datePattern: String? = null,
    showHeart: Boolean = false,
    showNewEpisodeBadge: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(12.dp),
) {
    val todayText = stringResource(R.string.date_today)
    val yesterdayText = stringResource(R.string.date_yesterday)
    val now = remember(groups) { System.currentTimeMillis() }
    val zoneOffset = remember(now) { TimeZone.getDefault().getOffset(now).toLong() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        groups.forEach { group ->
            item(key = "header:${group.dayStartMillis}", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = dateLabel(
                        dayStartMillis = group.dayStartMillis,
                        nowMillis = now,
                        zoneOffsetMillis = zoneOffset,
                        relative = relativeDates,
                        todayText = todayText,
                        yesterdayText = yesterdayText,
                        format = { formatDay(it, datePattern) },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
            }
            items(group.items, key = { "${group.dayStartMillis}:${it.id.value}" }) { series ->
                PosterCard(
                    series = series,
                    onClick = { onSeries(series.id) },
                    showHeart = showHeart,
                    showNewEpisodeBadge = showNewEpisodeBadge,
                )
            }
        }
    }
}

private fun sample(index: Int, badges: PosterBadges) = SeriesSummary(
    id = SeriesId("demo:$index"),
    sourceId = SourceId("demo"),
    title = "Judul uji nomor $index",
    coverUrl = null,
    badges = badges,
)

@Preview(showBackground = true, name = "Per tanggal")
@Composable
private fun DatedPosterGridPreview() {
    val now = System.currentTimeMillis()
    YomiTheme(display = DisplaySettings()) {
        DatedPosterGrid(
            groups = listOf(
                DatedGroup(now - now % DAY_MS, listOf(sample(1, PosterBadges(isFavorite = true, newEpisodeCount = 2)), sample(2, PosterBadges(newEpisodeCount = 1)))),
                DatedGroup(now - now % DAY_MS - 5 * DAY_MS, listOf(sample(3, PosterBadges(isFavorite = true, newEpisodeCount = 4)))),
            ),
            onSeries = {},
        )
    }
}
