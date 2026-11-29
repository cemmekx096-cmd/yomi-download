package id.yomi.app.contract

data class BackupInfo(
    val fileName: String,
    val uri: String,
    val createdAtMillis: Long,
    val sizeBytes: Long,
    val encrypted: Boolean,
    val schemaVersion: Int,
)

enum class RestoreMode { MERGE, REPLACE }

/**
 * Pencadangan. Isi: data pustaka dan pengaturan (bukan video), tanpa cookies atau token sumber.
 * Format: zip berisi manifest.json dan JSON per tabel. Enkripsi opsional memakai kata sandi dari pengguna.
 */
interface BackupService {
    /** destinationUri null = folder Yomi/autobackup. */
    suspend fun create(destinationUri: String? = null, password: CharArray? = null): Result<BackupInfo>

    /** Membaca manifest tanpa memulihkan (untuk konfirmasi di UI). */
    suspend fun inspect(uri: String, password: CharArray? = null): Result<BackupInfo>

    suspend fun restore(uri: String, mode: RestoreMode, password: CharArray? = null): Result<Unit>

    suspend fun lastAutoBackup(): BackupInfo?

    suspend fun exportFavorites(destinationUri: String): Result<Unit>
}
