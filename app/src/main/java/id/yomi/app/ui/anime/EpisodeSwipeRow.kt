// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeSwipeRow.kt
package id.yomi.app.ui.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.Episode

private data class SwipeVisual(val color: Color, val contentColor: Color, val alignment: Alignment, val icon: ImageVector?)

/**
 * Geser kanan = tandai (bookmark), geser kiri = tandai ditonton. Keadaan di-hoist: setelah aksi
 * dipanggil, baris selalu kembali ke tempatnya dan tampilan baru datang dari data. Dimatikan saat
 * mode pilih. Tiap aksi juga tersedia sebagai aksi aksesibilitas bagi pengguna pembaca layar.
 * Setiap geser yang berhasil memberi getaran singkat sebagai tanda.
 */
@Composable
fun EpisodeSwipeRow(
    episode: Episode,
    enabled: Boolean,
    onBookmark: () -> Unit,
    onWatched: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val currentOnBookmark by rememberUpdatedState(onBookmark)
    val currentOnWatched by rememberUpdatedState(onWatched)
    val haptic = LocalHapticFeedback.current
    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnBookmark()
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnWatched()
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // false = baris kembali ke posisi awal; perubahan tampil lewat data baru.
            false
        },
    )

    val bookmarkLabel = stringResource(
        if (episode.isBookmarked) R.string.anime_swipe_unbookmark else R.string.anime_swipe_bookmark,
    )
    val watchedLabel = stringResource(
        if (episode.isWatched) R.string.anime_swipe_unwatched else R.string.anime_swipe_watched,
    )
    val accessibility = if (enabled) {
        Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(bookmarkLabel) {
                    currentOnBookmark()
                    true
                },
                CustomAccessibilityAction(watchedLabel) {
                    currentOnWatched()
                    true
                },
            )
        }
    } else {
        Modifier
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier.then(accessibility),
        enableDismissFromStartToEnd = enabled,
        enableDismissFromEndToStart = enabled,
        backgroundContent = {
            SwipeBackground(direction = swipeState.dismissDirection, episode = episode)
        },
    ) {
        content()
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, episode: Episode) {
    val scheme = MaterialTheme.colorScheme
    val visual = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> SwipeVisual(
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            alignment = Alignment.CenterStart,
            icon = if (episode.isBookmarked) Icons.Filled.BookmarkRemove else Icons.Filled.BookmarkAdd,
        )
        SwipeToDismissBoxValue.EndToStart -> SwipeVisual(
            color = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
            alignment = Alignment.CenterEnd,
            icon = if (episode.isWatched) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
        )
        SwipeToDismissBoxValue.Settled -> SwipeVisual(
            color = scheme.surfaceContainer,
            contentColor = scheme.onSurface,
            alignment = Alignment.Center,
            icon = null,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(visual.color)
            .padding(horizontal = 24.dp),
        contentAlignment = visual.alignment,
    ) {
        val icon = visual.icon
        if (icon != null) {
            // Dekoratif: arti aksi sudah tersedia lewat aksi aksesibilitas baris.
            Icon(imageVector = icon, contentDescription = null, tint = visual.contentColor)
        }
    }
}
