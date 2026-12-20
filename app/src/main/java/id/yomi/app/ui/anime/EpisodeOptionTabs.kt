// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeOptionTabs.kt
package id.yomi.app.ui.anime

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.EpisodeDisplay
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.EpisodeSort

/** Tab Filter: Terunduh, Belum ditonton, Ditandai. Beberapa boleh menyala sekaligus. */
@Composable
fun EpisodeFilterTab(
    options: EpisodeListOptions,
    onOptionsChange: (EpisodeListOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        CheckRow(
            checked = options.filterDownloaded,
            label = R.string.anime_filter_downloaded,
            onCheckedChange = { onOptionsChange(options.copy(filterDownloaded = it)) },
        )
        CheckRow(
            checked = options.filterUnwatched,
            label = R.string.anime_filter_unwatched,
            onCheckedChange = { onOptionsChange(options.copy(filterUnwatched = it)) },
        )
        CheckRow(
            checked = options.filterBookmarked,
            label = R.string.anime_filter_bookmarked,
            onCheckedChange = { onOptionsChange(options.copy(filterBookmarked = it)) },
        )
    }
}

/**
 * Tab Urutkan: satu pilihan. Mengetuk yang sedang dipakai membalik arahnya; panah di kanan menunjukkan
 * arah sekarang (naik = Episode 1 di atas).
 */
@Composable
fun EpisodeSortTab(
    options: EpisodeListOptions,
    onOptionsChange: (EpisodeListOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SORT_CHOICES.forEach { (sort, label) ->
            val selected = options.sortBy == sort
            ChoiceRow(
                selected = selected,
                label = label,
                onClick = { onOptionsChange(withSort(options, sort)) },
                trailing = if (selected) {
                    {
                        Icon(
                            imageVector = if (options.descending) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                            contentDescription = stringResource(
                                if (options.descending) R.string.anime_sort_descending else R.string.anime_sort_ascending,
                            ),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * Tab Tampilan: Judul atau Nomor episode, dan gambar kecil. Ringkasan tidak ada di sini karena daftar episode
 * memang tidak menampilkannya.
 */
@Composable
fun EpisodeDisplayTab(
    options: EpisodeListOptions,
    onOptionsChange: (EpisodeListOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ChoiceRow(
            selected = options.displayMode == EpisodeDisplay.TITLE,
            label = R.string.anime_display_title,
            supporting = R.string.anime_display_title_hint,
            onClick = { onOptionsChange(options.copy(displayMode = EpisodeDisplay.TITLE)) },
        )
        ChoiceRow(
            selected = options.displayMode == EpisodeDisplay.NUMBER,
            label = R.string.anime_display_number,
            onClick = { onOptionsChange(options.copy(displayMode = EpisodeDisplay.NUMBER)) },
        )
        SwitchRow(
            checked = options.showThumbnail,
            label = R.string.anime_display_thumbnail,
            supporting = R.string.anime_display_thumbnail_hint,
            onCheckedChange = { onOptionsChange(options.copy(showThumbnail = it)) },
        )
    }
}

private val SORT_CHOICES: List<Pair<EpisodeSort, Int>> = listOf(
    EpisodeSort.SOURCE to R.string.anime_sort_source,
    EpisodeSort.NUMBER to R.string.anime_sort_number,
    EpisodeSort.UPLOAD_DATE to R.string.anime_sort_date,
    EpisodeSort.ALPHABETICAL to R.string.anime_sort_alpha,
)

@Composable
private fun CheckRow(
    checked: Boolean,
    @StringRes label: Int,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Baris yang menangani ketukan, jadi kotaknya sendiri tidak ikut menerima ketukan.
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ChoiceRow(
    selected: Boolean,
    @StringRes label: Int,
    onClick: () -> Unit,
    @StringRes supporting: Int? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(
                    text = stringResource(supporting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SwitchRow(
    checked: Boolean,
    @StringRes label: Int,
    @StringRes supporting: Int,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(supporting),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
