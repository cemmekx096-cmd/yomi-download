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
import id.yomi.app.ui.DetailScreen
import id.yomi.app.ui.DownloadTestScreen
import id.yomi.app.local.LocalIds
import id.yomi.app.ui.HomeScreen
import id.yomi.app.ui.LocalDetailScreen
import id.yomi.app.ui.PendingPlay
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
            val settings = (application as App).settings.settings.collectAsState().value
            YomiTheme(display = settings.display) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppNav()
                }
            }
        }
    }
}

private const val ROUTE_HOME = "home"
private const val ROUTE_DOWNLOADS = "downloads"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_SOURCES = "sources"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_STATS = "stats"

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    // Bar bawah hanya di tab utama; halaman detail memakai layar penuh seperti sebelumnya.
    val showBar = route == ROUTE_HOME || route == ROUTE_HISTORY || route == ROUTE_DOWNLOADS || route == ROUTE_PLAYER || route == ROUTE_SOURCES

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == ROUTE_HOME,
                        onClick = { nav.goToTab(ROUTE_HOME) },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Beranda") },
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_HISTORY,
                        onClick = { nav.goToTab(ROUTE_HISTORY) },
                        icon = { Text("↺") },
                        label = { Text("Riwayat") },
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_DOWNLOADS,
                        onClick = { nav.goToTab(ROUTE_DOWNLOADS) },
                        icon = { Text("↓") },
                        label = { Text("Unduh") },
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_PLAYER,
                        onClick = { nav.goToTab(ROUTE_PLAYER) },
                        icon = { Text("▶") },
                        label = { Text("Putar") },
                    )
                    NavigationBarItem(
                        selected = route == ROUTE_SOURCES,
                        onClick = { nav.goToTab(ROUTE_SOURCES) },
                        icon = { Text("⚙") },
                        label = { Text("Sumber") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = ROUTE_HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(ROUTE_HOME) {
                HomeScreen(onOpen = { source, id -> nav.openSeries(source, id) })
            }
            composable(ROUTE_HISTORY) {
                HistoryScreen(onOpen = { source, id -> nav.openSeries(source, id) })
            }
            composable(ROUTE_DOWNLOADS) {
                DownloadTestScreen(
                    onPlay = { path ->
                        PendingPlay.request.value = PlayRequest.File(path)
                        nav.goToTab(ROUTE_PLAYER)
                    },
                )
            }
            composable(ROUTE_PLAYER) {
                PlayerTestScreen()
            }
            composable(ROUTE_SOURCES) {
                SourceListScreen(
                    onOpen = { key -> nav.navigate("sourcedetail/${Uri.encode(key)}") },
                    onOpenSettings = { nav.navigate(ROUTE_SETTINGS) },
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onOpenStats = { nav.navigate(ROUTE_STATS) },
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
                        nav.goToTab(ROUTE_PLAYER)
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
                        nav.goToTab(ROUTE_PLAYER)
                    },
                )
            }
        }
    }
}

/** Membuka halaman anime: anime lokal ke halamannya sendiri, sisanya ke halaman sumber. */
private fun NavController.openSeries(source: String, id: String) {
    if (source == LocalIds.SOURCE_KEY) {
        navigate("localdetail?id=${Uri.encode(id)}")
    } else {
        navigate("detail?source=${Uri.encode(source)}&id=${Uri.encode(id)}")
    }
}

private fun NavController.goToTab(route: String) {
    navigate(route) {
        popUpTo(ROUTE_HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
