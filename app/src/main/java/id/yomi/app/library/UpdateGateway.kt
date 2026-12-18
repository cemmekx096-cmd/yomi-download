// app/src/main/java/id/yomi/app/library/UpdateGateway.kt
package id.yomi.app.library

/**
 * Pintu ke dunia luar untuk [UpdateChecker]: daftar anime disukai, status sumber, dan ambil+simpan
 * episode. Dipisah sebagai interface supaya logika pengecekan bisa dites tanpa Android atau jaringan.
 */
interface UpdateGateway {
    /** Id semua anime yang disukai ("<kunci sumber>:<alamat>"). */
    suspend fun favoriteSeriesIds(): List<String>

    /** True bila sumber dikenal dan sedang aktif. */
    fun isSourceAvailable(sourceKey: String): Boolean

    /**
     * Mengambil daftar episode dari sumber lalu menyimpannya ke pustaka.
     * Mengembalikan jumlah episode baru. Boleh melempar galat.
     */
    suspend fun fetchAndSync(seriesId: String, sourceKey: String, ref: String): Int
}
