// path: app/src/main/java/id/yomi/app/download/storage/SpaceGuard.kt
package id.yomi.app.download.storage

/**
 * Cek ruang kosong sebelum mengunduh. Murni (tanpa Android): menerima sisa byte yang masih harus
 * diunduh dan ruang kosong, lalu memberi pesan jeda bila tidak cukup. Margin menyisakan ruang untuk
 * sistem dan untuk berkas lain yang ikut ditulis (subtitle, hasil gabung).
 */
object SpaceGuard {

    const val MARGIN_BYTES: Long = 64L * 1024 * 1024

    private const val MB = 1024L * 1024
    private const val GB = 1024L * MB

    /** Byte yang kurang; 0 bila cukup. */
    fun missingBytes(remainingBytes: Long, freeBytes: Long, marginBytes: Long = MARGIN_BYTES): Long =
        (remainingBytes + marginBytes - freeBytes).coerceAtLeast(0L)

    /** Pesan jeda bila ruang tidak cukup untuk [remainingBytes]; null bila cukup atau tidak ada yang tersisa. */
    fun pauseMessage(remainingBytes: Long, freeBytes: Long, marginBytes: Long = MARGIN_BYTES): String? {
        if (remainingBytes <= 0L) return null
        val missing = missingBytes(remainingBytes, freeBytes, marginBytes)
        if (missing <= 0L) return null
        return "Ruang penyimpanan kurang ${sizeText(missing)}. Kosongkan ruang lalu lanjutkan."
    }

    /** Ukuran dibulatkan ke atas: di bawah 1 GB dalam MB utuh, selebihnya GB dengan satu desimal (koma). */
    fun sizeText(bytes: Long): String {
        val megabytes = (bytes + MB - 1) / MB
        if (megabytes < 1024L) return "$megabytes MB"
        val tenths = (bytes * 10 + GB - 1) / GB
        return "${tenths / 10},${tenths % 10} GB"
    }
}
