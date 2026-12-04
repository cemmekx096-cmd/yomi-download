package id.yomi.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import eu.kanade.tachiyomi.compat.AppContext
import id.yomi.app.download.DownloadEngine
import okhttp3.Interceptor

class App : Application(), ImageLoaderFactory {

    /** Mesin unduhan, dibuat sekali. Dipakai layar lewat ViewModel. */
    val engine: DownloadEngine by lazy { DownloadEngine(this) }

    override fun onCreate() {
        super.onCreate()
        AppContext.app = this
        engine.start()
    }

    /** Poster dimuat lewat OkHttp yang sama dengan extension, dengan Referer dan User-Agent milik sumber. */
    override fun newImageLoader(): ImageLoader {
        val source = Sources.default
        val client = source.client.newBuilder()
            .addInterceptor(
                Interceptor { chain ->
                    val builder = chain.request().newBuilder()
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
