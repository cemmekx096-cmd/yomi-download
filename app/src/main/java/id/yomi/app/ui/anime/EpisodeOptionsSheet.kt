// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeOptionsSheet.kt
package id.yomi.app.ui.anime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.EpisodeListOptions

private val TAB_LABELS: List<Int> = listOf(
    R.string.anime_options_tab_filter,
    R.string.anime_options_tab_sort,
    R.string.anime_options_tab_display,
)

/**
 * Lembar pilihan daftar episode: tiga tab (Filter, Urutkan, Tampilan) dan titik tiga berisi "Jadikan
 * default". Setiap perubahan langsung dikirim lewat [onOptionsChange], jadi daftar di belakang lembar
 * ikut berubah saat itu juga. Lembar ini tidak punya data sendiri selain tab yang sedang dibuka.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeOptionsSheet(
    options: EpisodeListOptions,
    onOptionsChange: (EpisodeListOptions) -> Unit,
    onSaveAsDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by rememberSaveable { mutableIntStateOf(0) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabRow(
                selectedTabIndex = tab,
                modifier = Modifier.weight(1f),
                containerColor = Color.Transparent,
            ) {
                TAB_LABELS.forEachIndexed { index, label ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(stringResource(label)) },
                    )
                }
            }
            OptionsMenu(onSaveAsDefault = onSaveAsDefault)
        }
        when (tab) {
            0 -> EpisodeFilterTab(options = options, onOptionsChange = onOptionsChange)
            1 -> EpisodeSortTab(options = options, onOptionsChange = onOptionsChange)
            else -> EpisodeDisplayTab(options = options, onOptionsChange = onOptionsChange)
        }
        Spacer(modifier = Modifier.height(24.dp).navigationBarsPadding())
    }
}

/** Titik tiga di ujung baris tab. Isinya "Jadikan default". */
@Composable
private fun OptionsMenu(onSaveAsDefault: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.anime_options_menu))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.anime_options_make_default)) },
                onClick = {
                    menuOpen = false
                    onSaveAsDefault()
                },
            )
        }
    }
}
