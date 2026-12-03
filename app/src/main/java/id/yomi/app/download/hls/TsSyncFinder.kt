// app/src/main/java/id/yomi/app/download/hls/TsSyncFinder.kt
package id.yomi.app.download.hls

/**
 * Mencari awal data MPEG-TS di dalam byte yang diterima. Aliran TS terdiri dari paket 188 byte yang
 * masing-masing diawali byte 0x47. Bila di depan data ada byte lain (misalnya kepala berkas palsu
 * yang menyamarkan segmen sebagai gambar), posisi awal TS yang sebenarnya adalah posisi pertama
 * tempat 0x47 muncul berulang tiap 188 byte beberapa kali berturut-turut.
 *
 * Pendekatan ini tidak bergantung pada bentuk kepala palsunya. Belum dicoba terhadap segmen dari
 * penyedia yang memakai trik itu (belum ada sampel); yang teruji hanya data buatan di tes.
 * Murni, tanpa Android.
 */
object TsSyncFinder {
    const val PACKET_SIZE = 188
    private const val SYNC: Byte = 0x47

    /**
     * Offset byte pertama data TS di [data] (yang berisi [length] byte valid), atau -1 bila tidak
     * ditemukan. Data TS bersih mengembalikan 0. [confirmPackets] adalah berapa paket berurutan yang
     * harus berawalan 0x47 (berkurang bila data tersisa lebih pendek, minimal 2, kecuali satu paket
     * penuh di offset 0). Pencarian berhenti di [maxOffset] supaya tidak memindai berkas besar.
     */
    fun findStart(
        data: ByteArray,
        length: Int = data.size,
        confirmPackets: Int = 5,
        maxOffset: Int = 64 * 1024,
    ): Int {
        require(confirmPackets >= 2) { "confirmPackets minimal 2, dapat $confirmPackets" }
        val size = minOf(length, data.size)
        val lastStart = minOf(maxOffset, size - 1)
        for (p in 0..lastStart) {
            if (data[p] != SYNC) continue
            val fits = (size - p) / PACKET_SIZE
            val needed = minOf(confirmPackets, fits)
            if (needed < 2) {
                if (p == 0 && fits == 1) return 0
                continue
            }
            var ok = true
            for (k in 1 until needed) {
                if (data[p + k * PACKET_SIZE] != SYNC) {
                    ok = false
                    break
                }
            }
            if (ok) return p
        }
        return -1
    }
}
