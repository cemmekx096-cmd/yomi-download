// app/src/main/java/id/yomi/app/download/model/DownloadEnums.kt
package id.yomi.app.download.model

/*
 * Enumerasi untuk model unduhan. Murni Kotlin (tanpa Android, tanpa Room) supaya bisa dites di JVM.
 *
 * PENTING: nilai-nilai ini disimpan ke database. Jangan mengganti nama konstanta tanpa migrasi
 * database, dan jangan mengandalkan urutan (ordinal).
 */

/**
 * Status satu task unduhan (blueprint 1.4).
 *
 * Jalur utama: QUEUED -> RUNNING -> COMPLETED. Khusus HLS: RUNNING -> MERGING -> COMPLETED.
 * Aturan perpindahan lengkap ada di [canTransitionTo].
 */
enum class DownloadStatus {
    QUEUED,
    RUNNING,
    MERGING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED,
    ;

    /** Sedang memakai jaringan atau disk. QUEUED tidak termasuk karena hanya menunggu giliran. */
    val isActive: Boolean
        get() = this == RUNNING || this == MERGING

    /**
     * Sudah selesai total dan tidak bisa dilanjutkan.
     * FAILED sengaja TIDAK termasuk: task gagal masih bisa dicoba ulang manual (FAILED -> QUEUED).
     */
    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELED

    /**
     * Apakah perpindahan dari status ini ke [next] diizinkan.
     * Perpindahan ke status yang sama dianggap tidak sah.
     *
     * Selain diagram di blueprint, ada tiga tambahan yang disengaja:
     * - QUEUED -> PAUSED: pengguna menjeda task yang belum mulai.
     * - RUNNING/MERGING -> QUEUED: pemulihan saat app dibuka ulang (blueprint 1.4) atau
     *   task digeser karena batas unduhan bersamaan.
     * - CANCELED bisa dari semua status yang belum terminal.
     */
    fun canTransitionTo(next: DownloadStatus): Boolean = next in allowedNext()

    private fun allowedNext(): Set<DownloadStatus> = when (this) {
        QUEUED -> setOf(RUNNING, PAUSED, CANCELED)
        RUNNING -> setOf(MERGING, COMPLETED, PAUSED, FAILED, CANCELED, QUEUED)
        MERGING -> setOf(COMPLETED, FAILED, CANCELED, QUEUED)
        PAUSED -> setOf(QUEUED, CANCELED)
        FAILED -> setOf(QUEUED, CANCELED)
        COMPLETED -> emptySet()
        CANCELED -> emptySet()
    }
}

/** Status satu bagian unduhan: satu chunk (file biasa) atau satu segmen (HLS). */
enum class PartStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED,
    ;

    /** DONE = tidak diunduh ulang saat resume. */
    val isDone: Boolean
        get() = this == DONE
}

/** Jenis track dalam satu task. Video dan audio HLS adalah playlist yang berbeda. */
enum class TrackKind {
    VIDEO,
    AUDIO,
    SUBTITLE,
}

/** Tipe sumber unduhan hasil deteksi URL (blueprint 1.5). */
enum class DownloadType {
    /** Playlist HLS induk: berisi daftar kualitas dan audio. */
    HLS_MASTER,

    /** Playlist HLS berisi daftar segmen. */
    HLS_MEDIA,

    /** File biasa, server mendukung Range: bisa diunduh dengan beberapa koneksi. */
    HTTP_RANGE,

    /** File biasa tanpa dukungan Range atau tanpa ukuran: satu koneksi. */
    HTTP_SINGLE,
    ;

    val isHls: Boolean
        get() = this == HLS_MASTER || this == HLS_MEDIA
}
