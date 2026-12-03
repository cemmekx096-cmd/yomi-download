// app/src/main/java/id/yomi/app/download/hls/M3u8Models.kt
package id.yomi.app.download.hls

/** Rentang byte di dalam satu sumber. [offset] sudah dihitung (tidak pernah kosong). */
data class ByteRange(val length: Long, val offset: Long) {
    /** Byte pertama setelah rentang ini. */
    val endExclusive: Long get() = offset + length
}

/**
 * Enkripsi dari #EXT-X-KEY. [method] apa adanya dari playlist (AES-128, SAMPLE-AES, ...); METHOD=NONE
 * tidak pernah disimpan, artinya segmen tanpa kunci memiliki key null. [ivHex] huruf kecil tanpa 0x.
 */
data class HlsKey(
    val method: String,
    val uri: String?,
    val ivHex: String?,
    val keyFormat: String?,
) {
    val isAes128: Boolean get() = method.equals("AES-128", ignoreCase = true)

    /**
     * IV 16 byte untuk segmen bernomor [sequenceNumber]. Bila playlist menyebut IV, dipakai itu
     * (dirapatkan ke kiri dengan nol bila lebih pendek). Bila tidak, IV adalah nomor urut segmen
     * sebagai bilangan 128 bit big-endian (RFC 8216 bagian 5.2).
     */
    fun ivFor(sequenceNumber: Long): ByteArray {
        val iv = ByteArray(IV_BYTES)
        val hex = ivHex
        if (hex.isNullOrEmpty()) {
            for (i in 0 until 8) iv[IV_BYTES - 1 - i] = (sequenceNumber ushr (8 * i)).toByte()
            return iv
        }
        val padded = if (hex.length % 2 == 1) "0$hex" else hex
        val bytes = ByteArray(padded.length / 2) { ((padded[it * 2].digitToInt(16) shl 4) or padded[it * 2 + 1].digitToInt(16)).toByte() }
        // Lebih panjang dari 16 byte: ambil 16 byte terakhir. Lebih pendek: isi nol di depan.
        val take = minOf(bytes.size, IV_BYTES)
        System.arraycopy(bytes, bytes.size - take, iv, IV_BYTES - take, take)
        return iv
    }

    companion object {
        const val IV_BYTES = 16
    }
}

/** Init segment fMP4 dari #EXT-X-MAP. */
data class HlsMap(val uri: String, val byteRange: ByteRange?)

data class HlsSegment(
    /** Urutan di playlist, mulai dari 0. */
    val index: Int,
    /** Nomor urut menurut playlist (EXT-X-MEDIA-SEQUENCE + index), dipakai untuk IV bawaan. */
    val sequenceNumber: Long,
    /** URL absolut. */
    val uri: String,
    val durationSec: Double,
    val byteRange: ByteRange?,
    val key: HlsKey?,
    val map: HlsMap?,
    /** True bila ada #EXT-X-DISCONTINUITY tepat sebelum segmen ini. */
    val discontinuity: Boolean,
)

data class HlsVariant(
    val uri: String,
    val bandwidth: Long?,
    val averageBandwidth: Long?,
    val width: Int?,
    val height: Int?,
    val codecs: String?,
    val frameRate: Double?,
    val audioGroup: String?,
    val subtitleGroup: String?,
)

enum class RenditionType { AUDIO, VIDEO, SUBTITLES, CLOSED_CAPTIONS, OTHER }

/** Satu baris #EXT-X-MEDIA: audio, subtitle, atau video alternatif. [uri] null bila ikut di variant. */
data class HlsRendition(
    val type: RenditionType,
    val groupId: String?,
    val name: String?,
    val language: String?,
    val uri: String?,
    val isDefault: Boolean,
    val autoSelect: Boolean,
)

sealed interface HlsPlaylist

data class MasterPlaylist(
    val variants: List<HlsVariant>,
    val renditions: List<HlsRendition>,
) : HlsPlaylist

data class MediaPlaylist(
    val version: Int?,
    val targetDurationSec: Int?,
    val mediaSequence: Long,
    /** True bila ada #EXT-X-ENDLIST. False berarti live atau playlist terpotong. */
    val endList: Boolean,
    val playlistType: String?,
    val segments: List<HlsSegment>,
) : HlsPlaylist {
    val isLive: Boolean get() = !endList
    val totalDurationSec: Double get() = segments.sumOf { it.durationSec }
    val isEncrypted: Boolean get() = segments.any { it.key != null }
}

/** Hasil parsing. [warnings] berisi penyimpangan kecil yang ditoleransi, untuk dicatat di log. */
sealed interface ParseOutcome {
    data class Success(val playlist: HlsPlaylist, val warnings: List<String>) : ParseOutcome

    data class Failure(val message: String) : ParseOutcome
}
