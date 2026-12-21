// app/src/main/java/id/yomi/app/ui/AppShell.kt
package id.yomi.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import id.yomi.app.App
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.yomi.app.library.SeriesIds
import id.yomi.app.ui.home.HomeHost
import id.yomi.app.ui.shell.MainShell
import id.yomi.app.ui.shell.MainTab
import id.yomi.app.ui.shell.ShellActions
import id.yomi.app.ui.shell.ShellUiState
import id.yomi.app.ui.shell.rememberShellBadgeCounts
import id.yomi.app.ui.downloads.DownloadsHost
import id.yomi.app.ui.updates.UpdatesHost
import kotlinx.coroutines.launch

/**
 * Cangkang UI baru: bar bawah lima tab. Home dan Diperbarui memakai layar baru (data nyata dari
 * pustaka); Unduhan memakai layar baru (data nyata dari mesin unduhan); Jelajahi dan Riwayat sementara memakai layar lama di dalam cangkang yang sama.
 */
@Composable
fun AppShell(
    onOpenSeries: (sourceKey: String, ref: String) -> Unit,
    onOpenSource: (sourceKey: String) -> Unit,
    onOpenSettings: () -> Unit,
    onPlayFile: (path: String) -> Unit,
) {
    val services = LocalYomiServices.current
    val settings by services.settings.settings.collectAsStateWithLifecycle()
    val badges = rememberShellBadgeCounts(services)
    val app = LocalContext.current.applicationContext as App
    // Pindai folder anime lokal sekali tiap app dibuka (bila folder sudah dipilih); tanpa folder tidak melakukan apa-apa.
    LaunchedEffect(Unit) { app.localLibrary.rescan() }
    var tab by rememberSaveable { mutableStateOf(MainTab.valueOf(settings.display.startTab.name)) }

    // Id anime kontrak = id pustaka "<kunci sumber>:<alamat>".
    val openSeries: (id.yomi.app.contract.SeriesId) -> Unit = { id ->
        SeriesIds.parse(id.value)?.let { (source, ref) -> onOpenSeries(source, ref) }
    }

    // Putar file hasil unduhan: cari path file episode itu; bila file sudah hilang, beri tahu.
    val scope = rememberCoroutineScope()
    val playEpisode: (id.yomi.app.contract.EpisodeId) -> Unit = { id ->
        scope.launch {
            val path = app.downloadAdapter.playableFile(id.value)
            if (path != null) {
                onPlayFile(path)
            } else {
                Toast.makeText(app, "File episode ini tidak ditemukan di penyimpanan.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    MainShell(
        state = ShellUiState(
            tab = tab,
            queueCount = badges.queue,
            newEpisodeCount = badges.newEpisodes,
            incognito = settings.incognito,
        ),
        actions = ShellActions { selected -> tab = selected },
    ) { padding ->
        val body = Modifier.padding(padding)
        when (tab) {
            MainTab.HOME -> HomeHost(
                onOpenSeries = openSeries,
                onOpenSettings = onOpenSettings,
                modifier = body,
            )
            MainTab.BROWSE -> Box(body) {
                SourceListScreen(onOpen = onOpenSource, onOpenSettings = onOpenSettings)
            }
            MainTab.UPDATES -> UpdatesHost(onOpenSeries = openSeries, modifier = body)
            MainTab.DOWNLOADS -> DownloadsHost(
                openSeries = openSeries,
                playEpisode = playEpisode,
                modifier = body,
            )
            MainTab.HISTORY -> Box(body) {
                HistoryScreen(onOpen = onOpenSeries)
            }
        }
    }
}
