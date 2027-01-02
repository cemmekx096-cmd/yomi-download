package id.yomi.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import eu.kanade.tachiyomi.compat.AppContext
import id.yomi.app.download.DownloadEngine
import id.yomi.app.download.NetworkMonitor
import id.yomi.app.download.manager.NetworkPolicy
import id.yomi.app.library.HistoryCleaner
import id.yomi.app.library.LibraryHistoryPort
import id.yomi.app.library.LibraryRefresher
import id.yomi.app.player.PrefsWatchStore
import id.yomi.app.adapter.AppServices
import id.yomi.app.adapter.DownloadAdapter
import id.yomi.app.adapter.EpisodeEnqueuer
import java.io.File
import id.yomi.app.adapter.LibraryAdapter
import id.yomi.app.contract.YomiServices
import id.yomi.app.library.LibraryStore
import id.yomi.app.local.LocalFolderPrefs
import id.yomi.app.local.LocalLibrary
import id.yomi.app.local.LocalTreeScanner
import id.yomi.app.contract.StatsRepository
import id.yomi.app.settings.EngineSettingsMapper
import id.yomi.app.stats.StatsStore
import id.yomi.app.settings.PrefsSettingsRepository
import id.yomi.app.settings.UpdateSchedulePlan
import id.yomi.app.work.UpdateScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import id.yomi.app.sources.SourceSelection
import id.yomi.app.library.db.LibraryDatabase
import okhttp3.Interceptor

class App : Application(), ImageLoaderFactory {

    /** Mesin unduhan, dibuat sekali. Dipakai layar lewat ViewModel. */
    val engine: DownloadEngine by lazy { DownloadEngine(this) }

    /** Pustaka pengguna (disukai, riwayat), dibuat sekali. */
    val library: LibraryStore by lazy { LibraryStore(LibraryDatabase.get(this).libraryDao()) }

    /** Cek episode baru; dipakai layar Diperbarui dan pekerja latar belakang. */
    val refresher: LibraryRefresher by lazy { LibraryRefresher(library) }

    /** Menghapus anime dari Riwayat (database pustaka dan catatan tonton lama). */
    val historyCleaner: HistoryCleaner by lazy {
        HistoryCleaner(LibraryHistoryPort(LibraryDatabase.get(this).libraryDao()), PrefsWatchStore(this))
    }

    /** Statistik pustaka dan unduhan, dihitung langsung dari database. */
    val stats: StatsRepository by lazy {
        StatsStore(LibraryDatabase.get(this).libraryDao(), engine.database.downloadTaskDao())
    }

    /** Layanan untuk UI baru (kontrak YomiServices) di atas mesin yang ada. */
    val services: YomiServices by lazy {
        AppServices(
            library = LibraryAdapter(
                library,
                { engine.repository.observeDownloadedSeries() },
                refresher,
                historyCleaner,
                { downloadSeriesId -> engine.repository.observeBySeries(downloadSeriesId) },
                { settings.settings.value.incognito },
            ),
            settings = settings,
            stats = stats,
            downloads = downloadAdapter,
        )
    }

    /** Penyambung Unduhan kontrak; juga dipakai AppShell untuk memutar file hasil unduhan. */
    val downloadAdapter: DownloadAdapter by lazy {
        DownloadAdapter(
            engine,
            setup = EpisodeEnqueuer(
                engine,
                library,
                File(filesDir, "sub_staging"),
                { settings.settings.value.incognito },
                { settings.settings.value.downloads },
            ),
        )
    }

    /** Anime lokal dari folder di perangkat (pilih folder, pindai, simpan ke pustaka). */
    val localLibrary: LocalLibrary by lazy {
        LocalLibrary(this, library, LocalFolderPrefs(this), LocalTreeScanner(this))
    }

    /** Pengaturan pengguna (tersimpan). */
    val settings: PrefsSettingsRepository by lazy { PrefsSettingsRepository(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        AppContext.app = this
        // "Hanya Wi-Fi": izin jaringan ditetapkan sebelum mesin mulai agar tak ada unduhan lolos di data seluler.
        val network = NetworkMonitor(this)
        engine.manager.presetNetworkAllowed(
            NetworkPolicy.allowed(settings.settings.value.downloads.wifiOnly, network.current()),
        )
        engine.start()
        appScope.launch {
            combine(
                settings.settings.map { it.downloads.wifiOnly }.distinctUntilChanged(),
                network.observe(),
            ) { wifiOnly, kind -> NetworkPolicy.allowed(wifiOnly, kind) }
                .distinctUntilChanged()
                .collect { allowed ->
                    try {
                        engine.manager.setNetworkAllowed(allowed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("YomiNetwork", "Gagal menerapkan izin jaringan: $e")
                    }
                }
        }
        // Pengaturan yang langsung berlaku: jadwal cek episode baru dan batas mesin unduhan.
        appScope.launch {
            settings.settings.map { it.home.autoUpdateEveryHours to it.downloads.wifiOnly }.distinctUntilChanged().collect { (hours, wifiOnly) ->
                try {
                    UpdateScheduler.apply(this@App, UpdateSchedulePlan.of(hours, wifiOnly))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("YomiSettings", "Gagal menjadwalkan cek episode baru: $e")
                }
            }
        }
        appScope.launch {
            settings.settings.map { it.downloads }.distinctUntilChanged().collect { d ->
                try {
                    engine.manager.applySettings(EngineSettingsMapper.from(d, engine.config.settings))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("YomiSettings", "Gagal menerapkan pengaturan unduhan: $e")
                }
            }
        }
    }

    /** Poster dimuat lewat OkHttp yang sama dengan extension, dengan Referer dan User-Agent milik sumber. */
    override fun newImageLoader(): ImageLoader {
        val client = Sources.default.client.newBuilder()
            .addInterceptor(
                Interceptor { chain ->
                    val request = chain.request()
                    // Pilih sumber dari host gambar; bila tidak cocok, pakai sumber pertama.
                    val key = SourceSelection.matchByHost(request.url.host, Sources.refs)
                    val source = (key?.let(Sources::byKey)) ?: Sources.default
                    val builder = request.newBuilder()
                    source.headers["Referer"]?.let { builder.header("Referer", it) }
                    source.headers["User-Agent"]?.let { builder.header("User-Agent", it) }
                    chain.proceed(builder.build())
                },
            )
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(client)
            .crossfade(true)
            .build()
    }
}
