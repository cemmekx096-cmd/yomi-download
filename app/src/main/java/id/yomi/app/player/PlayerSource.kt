// app/src/main/java/id/yomi/app/player/PlayerSource.kt
package id.yomi.app.player

import id.yomi.app.contract.StreamKind

/**
 * Sumber yang akan diputar, sudah dibersihkan dari urusan Media3. Murni dan teruji.
 *
 * @property uri link http(s) untuk streaming, atau URI file untuk pemutaran lokal.
 * @property headers header yang wajib dikirim (Referer, User-Agent, token); kosong untuk file lokal.
 */
data class PlayerSource(
    val uri: String,
    val headers: Map<String, String>,
    val kind: StreamKind,
    val isLocal: Boolean,
    /** Subtitle yang ikut diputar (dari file di samping video, atau dari sumber). */
    val subtitles: List<SubtitleSource> = emptyList(),
) {
    /** Petunjuk tipe media untuk Media3; null berarti biarkan Media3 menebak dari isi dan ekstensi. */
    val mimeTypeHint: String?
        get() = if (kind == StreamKind.HLS) MIME_HLS else null

    companion object {
        /** Nilai yang sama dengan MimeTypes.APPLICATION_M3U8 di Media3. */
        const val MIME_HLS = "application/x-mpegURL"
    }
}

object PlayerSources {

    /**
     * Streaming dari link. [kindHint] (dari sumber, bila diketahui) menang atas tebakan dari link.
     * Tebakan: HLS bila bagian path (tanpa query dan fragmen) mengandung ".m3u8"; selain itu progresif.
     */
    fun streaming(url: String, headers: Map<String, String>, kindHint: StreamKind? = null): PlayerSource =
        PlayerSource(
            uri = url.trim(),
            headers = headers,
            kind = kindHint ?: guessKind(url),
            isLocal = false,
        )

    /** File di perangkat. Hasil unduhan HLS sudah digabung menjadi satu file, jadi selalu progresif. */
    fun local(uri: String): PlayerSource =
        PlayerSource(uri = uri.trim(), headers = emptyMap(), kind = StreamKind.PROGRESSIVE, isLocal = true)

    fun guessKind(url: String): StreamKind {
        val path = url.trim().substringBefore('#').substringBefore('?').lowercase()
        return if (path.contains(".m3u8")) StreamKind.HLS else StreamKind.PROGRESSIVE
    }
}
