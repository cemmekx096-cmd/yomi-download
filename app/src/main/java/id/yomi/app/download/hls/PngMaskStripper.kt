// app/src/main/java/id/yomi/app/download/hls/PngMaskStripper.kt
package id.yomi.app.download.hls

/** Hasil memeriksa satu segmen yang mungkin disamarkan sebagai gambar PNG. */
sealed interface MaskResult {
    /** Tadinya PNG palsu; [data] adalah aliran TS yang sudah dibersihkan. */
    class Stripped(val data: ByteArray) : MaskResult

    /** Sudah TS asli (byte pertama 0x47); tidak diubah. */
    object AlreadyTs : MaskResult

    /** Bukan PNG dan bukan TS; dibiarkan apa adanya. */
    object Unknown : MaskResult

    /** Terdeteksi PNG palsu tetapi data TS di dalamnya tidak ditemukan. */
    class Failed(val reason: String) : MaskResult
}

/** Dilempar saat pengolahan segmen gagal secara pasti, sehingga mengulang unduhan tidak ada gunanya. */
class SegmentPostProcessException(message: String) : Exception(message)

/**
 * Membuang "topeng" PNG dari segmen TS. Sebagian penyedia membungkus segmen dalam berkas PNG palsu
 * (supaya bisa diunggah sebagai gambar); data TS yang asli ada setelah penanda akhir PNG.
 *
 * Aturan deteksi mengikuti skrip pengguna sendiri (cleaner.py, fungsi _extract_hidden_ts):
 *  1. Data harus diawali tanda tangan PNG (8 byte).
 *  2. Cari "IEND" pertama; data TS dimulai setelah "IEND" + 4 byte CRC.
 *  3. Lewati byte 0xFF berurutan.
 *  4. Dalam 4096 byte berikutnya, cari posisi pertama yang bisa dianggap awal TS: sampai 10 paket
 *     188 byte dicek, semuanya harus berawalan 0x47, dan minimal 3 paket harus ada.
 *
 * Teruji hanya dengan data buatan yang mengikuti aturan di atas; belum dicoba pada segmen nyata.
 * Murni, tanpa Android.
 */
object PngMaskStripper {
    private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val IEND = byteArrayOf(0x49, 0x45, 0x4E, 0x44)
    private const val SYNC: Byte = 0x47
    private const val PACKET_SIZE = 188
    private const val CHECK_PACKETS = 10
    private const val MIN_PACKETS = 3
    private const val SCAN_LIMIT = 4096

    fun inspect(data: ByteArray): MaskResult {
        if (startsWith(data, PNG_MAGIC)) {
            val start = findTsStart(data) ?: return MaskResult.Failed(
                "Segmen tampak sebagai gambar PNG tetapi data TS di dalamnya tidak ditemukan.",
            )
            return MaskResult.Stripped(data.copyOfRange(start, data.size))
        }
        return if (data.isNotEmpty() && data[0] == SYNC) MaskResult.AlreadyTs else MaskResult.Unknown
    }

    /** Untuk dipakai sebagai langkah pengolahan segmen: hanya mengubah data yang berupa PNG palsu. */
    fun process(data: ByteArray): ByteArray = when (val r = inspect(data)) {
        is MaskResult.Stripped -> r.data
        is MaskResult.Failed -> throw SegmentPostProcessException(r.reason)
        MaskResult.AlreadyTs, MaskResult.Unknown -> data
    }

    private fun findTsStart(data: ByteArray): Int? {
        val iend = indexOf(data, IEND)
        if (iend < 0) return null
        var offset = iend + 4 + 4
        while (offset < data.size && data[offset] == 0xFF.toByte()) offset++
        val limit = minOf(SCAN_LIMIT, data.size - offset)
        for (extra in 0 until limit) {
            if (looksLikeTs(data, offset + extra)) return offset + extra
        }
        return null
    }

    private fun looksLikeTs(data: ByteArray, offset: Int): Boolean {
        if (offset >= data.size) return false
        var ok = 0
        for (i in 0 until CHECK_PACKETS) {
            val pos = offset + i * PACKET_SIZE
            if (pos >= data.size) break
            if (data[pos] == SYNC) ok++ else return false
        }
        return ok >= MIN_PACKETS
    }

    private fun startsWith(data: ByteArray, prefix: ByteArray): Boolean {
        if (data.size < prefix.size) return false
        for (i in prefix.indices) if (data[i] != prefix[i]) return false
        return true
    }

    private fun indexOf(data: ByteArray, pattern: ByteArray): Int {
        val last = data.size - pattern.size
        var i = 0
        while (i <= last) {
            var j = 0
            while (j < pattern.size && data[i + j] == pattern[j]) j++
            if (j == pattern.size) return i
            i++
        }
        return -1
    }
}
