package id.yomi.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import eu.kanade.tachiyomi.compat.AppContext
import id.yomi.app.download.DownloadEngine
import id.yomi.app.library.LibraryRefresher
import id.yomi.app.library.LibraryStore
import id.yomi.app.work.UpdateScheduler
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

    override fun onCreate() {
        super.onCreate()
        AppContext.app = this
        engine.start()
        try {
            UpdateScheduler.schedule(this)
        } catch (e: Exception) {
            android.util.Log.w("YomiUpdates", "Gagal menjadwalkan cek episode baru: $e")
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
