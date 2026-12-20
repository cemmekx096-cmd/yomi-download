// path: app/src/main/java/id/yomi/app/ui/shell/ShellBadges.kt
package id.yomi.app.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.TaskState
import id.yomi.app.contract.YomiServices

/** Angka lencana di navigasi bawah: antrean (tab Unduhan) dan episode baru (tab Diperbarui). */
data class ShellBadgeCounts(val queue: Int, val newEpisodes: Int)

/**
 * Menghitung lencana. Episode baru dijumlahkan dari semua judul di Diperbarui dan disembunyikan (0)
 * bila pengaturan "angka episode baru" dimatikan.
 */
fun shellBadgeCounts(
    updates: List<DatedGroup<SeriesSummary>>,
    queueSize: Int,
    showNewEpisodeBadge: Boolean,
): ShellBadgeCounts {
    val newEpisodes = if (showNewEpisodeBadge) {
        updates.sumOf { group -> group.items.sumOf { it.badges.newEpisodeCount } }
    } else {
        0
    }
    return ShellBadgeCounts(queue = queueSize.coerceAtLeast(0), newEpisodes = newEpisodes)
}

/** Mengamati layanan dan mengembalikan angka lencana terbaru. */
@Composable
fun rememberShellBadgeCounts(services: YomiServices): ShellBadgeCounts {
    val updatesFlow = remember(services) { services.library.updates() }
    val queueFlow = remember(services) { services.downloads.observeQueue() }
    val updates by updatesFlow.collectAsStateWithLifecycle(initialValue = emptyList<DatedGroup<SeriesSummary>>())
    val queue by queueFlow.collectAsStateWithLifecycle(initialValue = emptyList<TaskState>())
    val settings by services.settings.settings.collectAsStateWithLifecycle()
    return shellBadgeCounts(updates, queue.size, settings.home.showNewEpisodeBadge)
}
