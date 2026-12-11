// app/src/main/java/id/yomi/app/download/DownloadEngine.kt
package id.yomi.app.download

import android.content.Context
import android.util.Log
import id.yomi.app.Sources
import id.yomi.app.download.db.YomiDatabase
import id.yomi.app.download.link.EpisodeLinkSource
import id.yomi.app.download.mux.FfmpegMuxer
import id.yomi.app.download.manager.DownloadTaskManager
import id.yomi.app.download.manager.EngineConfig
import id.yomi.app.download.manager.HttpTaskExecutor
import id.yomi.app.download.manager.LiveProgress
import id.yomi.app.download.net.OkHttpTransport
import id.yomi.app.download.repository.DownloadRepository
import id.yomi.app.download.repository.NewTask
import id.yomi.app.download.repository.RoomTaskStore
import id.yomi.app.download.service.AttentionNotifier
import id.yomi.app.download.service.ServiceWatcher
import id.yomi.app.download.storage.StorageManager
import id.yomi.app.download.tracks.LocalTrackFiles
import id.yomi.app.download.storage.StorageTaskFiles
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * Satu-satunya tempat yang merakit mesin unduhan dari bagian-bagiannya (database, penyimpanan,
 * jaringan, pelaksana, manager). Hanya perakitan; tidak ada logika unduhan di sini. Dibuat sekali
 * oleh App dan dibagi ke seluruh app.
 *
 * Mesin berjalan di scope milik app. Agar unduhan lanjut saat app ditutup, [ServiceWatcher]
 * menyalakan layanan foreground (DownloadService) tiap ada unduhan yang butuh jalan, dan
 * [AttentionNotifier] menampilkan notifikasi untuk unduhan yang butuh keputusan pengguna. Bila proses
 * dimatikan sistem, unduhan dilanjutkan saat app dibuka lagi.
 *
 * Belum terbukti sebelum build dan dicoba di HP: semua tipe di sini sudah teruji terpisah, tetapi
 * perakitan dengan Room dan OkHttp asli belum pernah dijalankan.
 */
class DownloadEngine(context: Context) {
    private val appContext = context.applicationContext

    val database: YomiDatabase = YomiDatabase.get(appContext)
    val repository = DownloadRepository(database)
    val storage = StorageManager(appContext)
    val live = LiveProgress()
    val config = EngineConfig()

    private val store = RoomTaskStore(database, repository)
    private val files = StorageTaskFiles(storage)

    // Tanpa callTimeout: unduhan besar memang berlangsung lama. Batas baca 30 detik menangkap koneksi macet.
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val executor = HttpTaskExecutor(
        store = store,
        files = files,
        transport = OkHttpTransport(client),
        config = config,
        live = live,
        linkSource = EpisodeLinkSource(sources = { Sources.all }),
        log = { Log.d(TAG, it) },
        muxer = FfmpegMuxer(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val manager = DownloadTaskManager(
        store = store,
        executor = executor,
        config = config,
        files = files,
        scope = scope,
        log = { Log.i(TAG, it) },
    )

    private val serviceWatcher = ServiceWatcher(
        context = appContext,
        tasks = repository.observeQueue(),
        scope = scope,
        log = { Log.d(TAG, it) },
    )

    private val attentionNotifier = AttentionNotifier(
        context = appContext,
        tasks = repository.observeQueue(),
        scope = scope,
        log = { Log.d(TAG, it) },
    )

    private val started = AtomicBoolean(false)

    /** Menyiapkan folder, memulihkan task yang terputus, lalu mulai mengisi slot. Aman dipanggil berulang. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        serviceWatcher.start()
        attentionNotifier.start()
        scope.launch {
            try {
                withContext(Dispatchers.IO) { storage.ensureLayout(null) }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyiapkan folder: $e")
            }
            try {
                withContext(Dispatchers.IO) {
                    val removed = LocalTrackFiles.sweep(
                        File(appContext.filesDir, "sub_staging"),
                        System.currentTimeMillis(),
                        STAGING_MAX_AGE_MS,
                    )
                    if (removed > 0) Log.i(TAG, "Membersihkan $removed file subtitle sementara lama")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal membersihkan file subtitle sementara: $e")
            }
            try {
                manager.start()
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memulai manager", e)
            }
        }
    }

    /** Membuat task lalu langsung mengisi slot. Mengembalikan id task (yang lama bila episode sudah berjalan). */
    suspend fun add(task: NewTask): Long {
        val id = repository.enqueue(listOf(task)).first()
        manager.kick()
        return id
    }

    private companion object {
        const val TAG = "YomiDownload"

        /** File subtitle sementara dibuang bila tak tersentuh selama 30 hari. */
        const val STAGING_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    }
}
