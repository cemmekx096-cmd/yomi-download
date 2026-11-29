package id.yomi.app.contract

import kotlinx.coroutines.flow.Flow

data class StorageUsage(
    val rootLabel: String,
    val freeBytes: Long,
    val totalBytes: Long,
    /** Ukuran data Yomi (unduhan dan cadangan) di folder utama. */
    val appBytes: Long,
)

data class ReindexResult(
    val seriesFound: Int,
    val episodesFound: Int,
)

/**
 * Folder utama Yomi: <root>/Yomi/{download, localanime, autobackup, config}.
 * rootUri berupa String agar tidak bergantung pada cara akses (SAF atau izin semua file).
 */
interface StorageService {
    val rootUri: Flow<String?>

    /** Menyimpan root dan membuat subfolder yang dibutuhkan. */
    suspend fun setRoot(uri: String): Result<Unit>

    suspend fun usage(): StorageUsage

    /** Mengembalikan jumlah byte yang dibebaskan. */
    suspend fun clearCache(): Long

    /** Bangun ulang daftar unduhan dari file metadata di folder download. */
    suspend fun reindexDownloads(): ReindexResult

    /** Pindai Yomi/localanime. Mengembalikan jumlah anime yang ditemukan. */
    suspend fun scanLocal(): Int
}
