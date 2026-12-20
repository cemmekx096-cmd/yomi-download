// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeSheet.kt
package id.yomi.app.ui.anime

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.ResumeLabel
import id.yomi.app.contract.ResumeTarget

/** Tinggi gagang tarik bawaan Material (22dp atas + 4dp + 22dp bawah). */
internal val SheetHandleHeight = 48.dp

/** Tinggi baris kepala lembar: ikon mode di kiri, tombol Mulai/Lanjut di kanan. */
internal val SheetHeaderHeight = 64.dp

/** Tinggi lembar saat tertutup (hanya gagang dan kepala yang terlihat), belum termasuk batas navigasi sistem. */
internal val SheetPeekBase: Dp = SheetHandleHeight + SheetHeaderHeight

private val ModeButtonShape = RoundedCornerShape(14.dp)
private val ResumeLeftShape = RoundedCornerShape(topStartPercent = 50, topEndPercent = 12, bottomEndPercent = 12, bottomStartPercent = 50)
private val ResumeRightShape = RoundedCornerShape(topStartPercent = 12, topEndPercent = 50, bottomEndPercent = 50, bottomStartPercent = 12)
private val ResumeFullShape = RoundedCornerShape(percent = 50)

/**
 * Kepala lembar episode, selalu terlihat di dasar halaman. Kiri: ikon mode, yaitu semua episode dan hanya
 * yang ditandai. Kanan: tombol Mulai/Lanjut/Tonton ulang; bila bukan "Mulai", ada panah kecil dengan menu
 * "Mulai dari awal". Ketuk ruang kosong di antaranya membuka atau menutup lembar, jadi lembar tidak hanya
 * bisa dibuka dengan menarik.
 */
@Composable
fun EpisodeSheetHeader(
    bookmarkedOnly: Boolean,
    expanded: Boolean,
    resume: ResumeTarget?,
    firstEpisodeId: EpisodeId?,
    onToggle: () -> Unit,
    onModeChange: (bookmarkedOnly: Boolean) -> Unit,
    onResume: () -> Unit,
    onStartOver: (EpisodeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SheetHeaderHeight)
            .clickable(
                onClickLabel = stringResource(
                    if (expanded) R.string.anime_episodes_collapse else R.string.anime_episodes_expand,
                ),
                onClick = onToggle,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModeButton(
            selected = !bookmarkedOnly,
            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
            label = R.string.anime_mode_list,
            onClick = { onModeChange(false) },
        )
        ModeButton(
            selected = bookmarkedOnly,
            icon = if (bookmarkedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            label = R.string.anime_mode_bookmarks,
            onClick = { onModeChange(!bookmarkedOnly) },
        )
        Spacer(modifier = Modifier.weight(1f))
        if (resume?.episodeId != null) {
            ResumeSplitButton(
                label = resume.label,
                firstEpisodeId = firstEpisodeId,
                onResume = onResume,
                onStartOver = onStartOver,
            )
        }
    }
}

/** Ikon mode: yang terpilih diberi latar bulat-persegi seperti di foto contoh. */
@Composable
private fun ModeButton(
    selected: Boolean,
    icon: ImageVector,
    @StringRes label: Int,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    IconToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = Modifier
            .size(48.dp)
            .clip(ModeButtonShape)
            .background(if (selected) scheme.secondaryContainer else Color.Transparent),
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = scheme.onSurfaceVariant,
            checkedContentColor = scheme.onSecondaryContainer,
        ),
    ) {
        Icon(imageVector = icon, contentDescription = stringResource(label))
    }
}

/**
 * Tombol "Lanjut" berpanah (dua bagian, seperti foto contoh). Panah dan menunya hanya ada bila tujuannya
 * bukan "Mulai", karena "Mulai dari awal" baru berarti bila sudah pernah menonton.
 */
@Composable
private fun ResumeSplitButton(
    label: ResumeLabel,
    firstEpisodeId: EpisodeId?,
    onResume: () -> Unit,
    onStartOver: (EpisodeId) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val startOverId = if (label == ResumeLabel.START) null else firstEpisodeId

    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onResume,
            modifier = Modifier.height(40.dp),
            shape = if (startOverId != null) ResumeLeftShape else ResumeFullShape,
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp),
        ) {
            // Dekoratif: teks tombol sudah menjelaskan aksinya.
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(resumeLabelRes(label)))
        }
        if (startOverId != null) {
            Box {
                Button(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .height(40.dp)
                        .width(44.dp),
                    shape = ResumeRightShape,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.anime_resume_more),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.anime_resume_from_start)) },
                        onClick = {
                            menuOpen = false
                            onStartOver(startOverId)
                        },
                    )
                }
            }
        }
    }
}

/**
 * Daftar episode di dalam lembar. [bottomPadding] menjaga baris terakhir tidak tertutup batas navigasi
 * sistem atau bilah aksi mode pilih.
 */
@Composable
fun EpisodeSheetList(
    state: AnimeUiState,
    actions: AnimeActions,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        episodeItems(state = state, actions = actions)
    }
}

@StringRes
private fun resumeLabelRes(label: ResumeLabel): Int = when (label) {
    ResumeLabel.START -> R.string.anime_resume_start
    ResumeLabel.CONTINUE -> R.string.anime_resume_continue
    ResumeLabel.REWATCH -> R.string.anime_resume_rewatch
}
