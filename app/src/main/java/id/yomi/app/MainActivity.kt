package id.yomi.app

import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import id.yomi.app.ui.theme.YomiTheme
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.yomi.app.library.SeriesIds
import id.yomi.app.ui.AnimeRoute
import id.yomi.app.ui.AppShell
import id.yomi.app.ui.DetailScreen
import id.yomi.app.ui.LocalYomiServices
import id.yomi.app.ui.DownloadTestScreen
import id.yomi.app.local.LocalIds
import id.yomi.app.ui.HomeScreen
import id.yomi.app.ui.LocalDetailScreen
import id.yomi.app.ui.PendingPlay
import id.yomi.app.adapter.PlayDecision
import id.yomi.app.ui.PlayRequest
import id.yomi.app.ui.PlayerTestScreen
import id.yomi.app.ui.HistoryScreen
import id.yomi.app.ui.SettingsScreen
import id.yomi.app.ui.SourceListScreen
import id.yomi.app.ui.StatsScreen
import id.yomi.app.ui.SourceSettingsScreen

class MainActivity : ComponentActivity() {

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Log.i("YomiDownload", "Izin notifikasi: ${if (granted) "diberikan" else "ditolak"}")
    }

    /**
     * Android 13 ke atas: notifikasi unduhan butuh izin runtime. Ditanyakan saat app dibuka bila
     * belum diberikan. Bila ditolak, unduhan di latar belakang tetap jalan tetapi notifikasinya tidak tampil.
     */
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        askNotificationPermission()
        setContent {
            val app = application as App
            val settings = app.settings.settings.collectAsState().value
            YomiTheme(display = settings.display) {
                CompositionLocalProvider(LocalYomiServices provides app.services) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        AppNav()
                    }
                }
            }
        }
    }
}

private const val ROUTE_HOME = "home"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_STATS = "stats"
private const val ROUTE_DOWNLOAD_TEST = "downloadtest"
private const val ROUTE_SOURCES = "sources"

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = ROUTE_HOME,
    ) {
        composable(ROUTE_HOME) {
            AppShell(
                onOpenSeries = { source, id -> nav.openSeries(source, id) },
                onOpenLegacy = { source, id -> nav.openLegacyDetail(source, id) },
                onOpenSettings = { nav.navigate(ROUTE_SETTINGS) },
                onPlayFile = { path, episodeId ->
                    PendingPlay.request.value = PlayRequest.File(path, episodeId?.let(PlayDecision::progressKey))
                    nav.openPlayer()
                },
            )
        }
        composable(ROUTE_PLAYER) {
            PlayerTestScreen()
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onOpenStats = { nav.navigate(ROUTE_STATS) },
                onOpenSources = { nav.navigate(ROUTE_SOURCES) },
                onOpenDownloadTest = { nav.navigate(ROUTE_DOWNLOAD_TEST) },
                onOpenPlayerTest = { nav.openPlayer() },
            )
        }
        composable(ROUTE_SOURCES) {
            SourceListScreen(
                onOpen = { key -> nav.navigate("sourcedetail/${Uri.encode(key)}") },
                onOpenSettings = { nav.popBackStack() },
            )
        }
        composable(
            route = "anime?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            AnimeRoute(
                seriesId = entry.arguments?.getString("id").orEmpty(),
                onBack = { nav.popBackStack() },
                onPlay = { request ->
                    PendingPlay.request.value = request
                    nav.openPlayer()
                },
                onOpenLegacy = { source, id -> nav.openLegacyDetail(source, id) },
                onOpenSource = { key -> nav.navigate("sourcedetail/${Uri.encode(key)}") },
                onOpenSettings = { nav.navigate(ROUTE_SETTINGS) },
            )
        }
        composable(ROUTE_DOWNLOAD_TEST) {
            DownloadTestScreen(
                onPlay = { path ->
                    PendingPlay.request.value = PlayRequest.File(path)
                    nav.openPlayer()
                },
            )
        }
        composable(ROUTE_STATS) {
            StatsScreen(onBack = { nav.popBackStack() })
        }
        composable(
            route = "sourcedetail/{key}",
            arguments = listOf(navArgument("key") { type = NavType.StringType }),
        ) {
            SourceSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(
            route = "localdetail?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) {
            LocalDetailScreen(
                onBack = { nav.popBackStack() },
                onPlay = { stream ->
                    PendingPlay.request.value = stream
                    nav.openPlayer()
                },
            )
        }
        composable(
            route = "detail?source={source}&id={id}",
            arguments = listOf(
                navArgument("source") { type = NavType.StringType; defaultValue = "" },
                navArgument("id") { type = NavType.StringType },
            ),
        ) {
            DetailScreen(
                onBack = { nav.popBackStack() },
                onPlay = { stream ->
                    PendingPlay.request.value = stream
                    nav.openPlayer()
                },
            )
        }
    }
}

/** Membuka halaman anime versi UI baru (anime yang sudah ada di pustaka, termasuk anime lokal). */
private fun NavController.openSeries(source: String, ref: String) {
    navigate("anime?id=${Uri.encode(SeriesIds.of(source, ref))}")
}

/** Halaman anime lama (punya dialog unduh lengkap); dipakai dari Jelajahi dan tombol Unduh. Anime lokal ke halamannya sendiri. */
private fun NavController.openLegacyDetail(source: String, id: String) {
    if (source == LocalIds.SOURCE_KEY) {
        navigate("localdetail?id=${Uri.encode(id)}")
    } else {
        navigate("detail?source=${Uri.encode(source)}&id=${Uri.encode(id)}")
    }
}

/** Pemutar dibuka sebagai layar penuh di atas tab; tombol kembali menutupnya. */
private fun NavController.openPlayer() {
    navigate(ROUTE_PLAYER) { launchSingleTop = true }
}
