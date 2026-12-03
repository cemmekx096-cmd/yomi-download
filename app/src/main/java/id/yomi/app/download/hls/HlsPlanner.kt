// app/src/main/java/id/yomi/app/download/hls/HlsPlanner.kt
package id.yomi.app.download.hls

import id.yomi.app.download.http.HttpProber
import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.retry.DownloadError
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hasil perencanaan unduhan HLS. */
sealed interface HlsPlan {
    /** Seluruhnya satu file besar yang bisa diunduh langsung dengan Range paralel. */
    data class SingleFile(
        val link: LinkInfo,
        val totalBytes: Long,
        val segmentCount: Int,
        val durationSec: Double,
    ) : HlsPlan

    /** Banyak segmen terpisah; perlu pengunduh per segmen. */
    data class PerSegment(val playlist: MediaPlaylist, val playlistLink: LinkInfo) : HlsPlan

    /** Ditolak karena kebijakan atau isi tidak bisa dipakai. [message] siap ditampilkan ke pengguna. */
    data class Rejected(val message: String) : HlsPlan

    /** Gagal mengambil playlist atau memeriksa file (jaringan, HTTP). */
    data class Failed(val error: DownloadError) : HlsPlan
}

/**
 * Mengambil playlist HLS dan memutuskan cara mengunduhnya: master dipilihkan kualitasnya, media
 * playlist diperiksa kebijakannya ([HlsSupport]), lalu dicek apakah sebenarnya satu file besar
 * ([SingleFileAnalysis]) dengan membandingkan ukurannya terhadap file di server lewat probe.
 *
 * Satu kali jalan tanpa retry sendiri: kegagalan jaringan dikembalikan sebagai [HlsPlan.Failed] dan
 * pemanggil yang memutuskan (mis. minta link baru bila LINK_EXPIRED).
 */
class HlsPlanner(
    private val transport: HttpTransport,
    private val prober: HttpProber = HttpProber(transport),
    private val chooser: (MasterPlaylist) -> HlsVariant? = ::bestVariant,
    private val log: (String) -> Unit = {},
) {
    /** Hentian di tengah perencanaan dengan hasil jadi. */
    private class Stop(val plan: HlsPlan) : Exception(null, null, false, false)

    suspend fun plan(link: LinkInfo): HlsPlan = try {
        doPlan(link)
    } catch (s: Stop) {
        s.plan
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        HlsPlan.Failed(DownloadFailure.errorOf(e))
    }

    private suspend fun doPlan(link: LinkInfo): HlsPlan {
        var playlist = fetchAndParse(link)
        var mediaLink = link
        if (playlist is MasterPlaylist) {
            val variant = chooser(playlist) ?: throw Stop(HlsPlan.Rejected("Master playlist tidak punya kualitas yang bisa dipilih."))
            if (hasSeparateAudio(playlist, variant)) {
                throw Stop(HlsPlan.Rejected("Playlist ini memakai audio terpisah. Itu belum didukung di tahap ini (D5)."))
            }
            log("master: memilih ${variant.height ?: "?"}p bandwidth ${variant.bandwidth ?: "?"} dari ${playlist.variants.size} kualitas")
            mediaLink = LinkInfo(variant.uri, link.headers)
            playlist = fetchAndParse(mediaLink)
            if (playlist !is MediaPlaylist) {
                throw Stop(HlsPlan.Rejected("Playlist kualitas ternyata master lagi; itu tidak didukung."))
            }
        }
        val media = playlist as MediaPlaylist
        HlsSupport.check(media)?.let { return HlsPlan.Rejected(it) }

        val single = SingleFileAnalysis.find(media)
        if (single != null) {
            val probe = prober.probe(single.uri, link.headers)
            if (probe.contentLength == single.totalBytes) {
                log("satu file besar: ${single.uri} (${single.totalBytes} byte, ${single.segmentCount} segmen)")
                return HlsPlan.SingleFile(LinkInfo(single.uri, link.headers), single.totalBytes, single.segmentCount, single.durationSec)
            }
            log("ukuran file di server ${probe.contentLength} tidak sama dengan rentang playlist ${single.totalBytes}, memakai per segmen")
        }
        return HlsPlan.PerSegment(media, mediaLink)
    }

    private suspend fun fetchAndParse(link: LinkInfo): HlsPlaylist {
        val text = fetchText(link)
        return when (val outcome = M3u8Parser.parse(text, link.url)) {
            is ParseOutcome.Failure -> throw Stop(HlsPlan.Rejected(outcome.message))
            is ParseOutcome.Success -> {
                outcome.warnings.forEach { log("playlist ${link.url}: $it") }
                outcome.playlist
            }
        }
    }

    private suspend fun fetchText(link: LinkInfo): String = withContext(Dispatchers.IO) {
        val response = transport.execute(HttpRequestSpec(link.url, link.headers))
        try {
            val code = response.statusCode
            if (code !in 200..299) {
                val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], System.currentTimeMillis())
                throw DownloadFailure(DownloadError.fromHttpStatus(code, retryAfter))
            }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val n = response.read(buffer, 0, buffer.size)
                if (n < 0) break
                total += n
                if (total > MAX_PLAYLIST_BYTES) throw Stop(HlsPlan.Rejected("Playlist terlalu besar untuk diproses."))
                out.write(buffer, 0, n)
            }
            String(out.toByteArray(), Charsets.UTF_8)
        } finally {
            response.close()
        }
    }

    private fun hasSeparateAudio(master: MasterPlaylist, variant: HlsVariant): Boolean {
        val group = variant.audioGroup ?: return false
        return master.renditions.any { it.type == RenditionType.AUDIO && it.groupId == group && it.uri != null }
    }

    companion object {
        const val MAX_PLAYLIST_BYTES = 4 * 1024 * 1024

        /** Tertinggi menurut tinggi gambar, lalu bandwidth. */
        fun bestVariant(master: MasterPlaylist): HlsVariant? =
            master.variants.maxWithOrNull(compareBy<HlsVariant>({ it.height ?: 0 }, { it.bandwidth ?: 0L }))
    }
}
