package eu.kanade.tachiyomi.lib.playlistutils

import android.util.Log
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.GET
import id.yomi.app.sources.hls.HlsMasterParser
import id.yomi.app.sources.hls.HlsQuality
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

/**
 * Pembantu HLS untuk extractor: mengunduh master playlist, memecahnya jadi daftar [Video] per kualitas,
 * dan membawa trek subtitle/audio tambahan. Ditulis sendiri; nama dan parameter mengikuti kebiasaan
 * extension Aniyomi supaya extractor yang sudah ada bisa dipakai.
 */
class PlaylistUtils(
    private val client: OkHttpClient,
    private val headers: Headers = Headers.Builder().build(),
) {

    /**
     * Mengembalikan satu [Video] per varian, kualitas terbaik di depan. Bila [playlistUrl] ternyata playlist
     * media biasa, hasilnya satu Video. Daftar kosong bila playlist gagal diunduh.
     */
    fun extractFromHls(
        playlistUrl: String,
        referer: String = "",
        masterHeaders: Headers = headers,
        videoHeaders: Headers = headers,
        videoNameGen: (String) -> String = { it },
        subtitleList: List<Track> = emptyList(),
        audioList: List<Track> = emptyList(),
    ): List<Video> {
        val requestHeaders = withReferer(masterHeaders, referer)
        val playHeaders = withReferer(videoHeaders, referer)
        val text = try {
            client.newCall(GET(playlistUrl, requestHeaders)).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Playlist HTTP ${response.code}: $playlistUrl")
                    return emptyList()
                }
                response.body.string()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Playlist gagal diunduh: $playlistUrl: $e")
            return emptyList()
        }

        val master = HlsMasterParser.parse(text, playlistUrl)
        if (!master.isMaster) {
            return listOf(Video(playlistUrl, videoNameGen("Video"), playlistUrl, playHeaders, fixSubtitles(subtitleList), audioList))
        }

        val subtitles = fixSubtitles(
            subtitleList + master.media("SUBTITLES").mapNotNull { m -> m.url?.let { Track(it, m.name) } },
        )
        val audios = audioList + master.media("AUDIO").mapNotNull { m -> m.url?.let { Track(it, m.name) } }
        return HlsQuality.sortedBestFirst(master.variants).map { v ->
            Video(v.url, videoNameGen(HlsQuality.label(v)), v.url, playHeaders, subtitles, audios)
        }
    }

    /** Membuang subtitle tanpa alamat dan yang alamatnya kembar; urutan asli dipertahankan. */
    fun fixSubtitles(subtitleList: List<Track>): List<Track> =
        subtitleList.filter { it.url.isNotBlank() }.distinctBy { it.url }

    private fun withReferer(base: Headers, referer: String): Headers {
        if (referer.isBlank()) return base
        val builder = base.newBuilder().set("Referer", referer)
        referer.toHttpUrlOrNull()?.let { u ->
            val defaultPort = if (u.scheme == "https") 443 else 80
            val origin = "${u.scheme}://${u.host}" + if (u.port != defaultPort) ":${u.port}" else ""
            builder.set("Origin", origin)
        }
        return builder.build()
    }

    private companion object {
        const val TAG = "YomiHls"
    }
}
