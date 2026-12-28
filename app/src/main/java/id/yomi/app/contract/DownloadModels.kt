package id.yomi.app.contract

/** Status task unduhan. Task yang dibatalkan dihapus dari daftar, jadi tidak ada status CANCELED. */
enum class DownloadStatus { QUEUED, RUNNING, PAUSED, MERGING, COMPLETED, FAILED }

enum class DownloadKind { HTTP_RANGE, HTTP_SINGLE, HLS }

enum class FileFormat { AUTO, MP4, MKV }

enum class PartStateKind { PENDING, RUNNING, DONE, FAILED }

/** Permintaan unduh dari dialog Unduh atau dari ikon unduh per episode. */
data class DownloadRequest(
    val episodeId: EpisodeId,
    /** Null = otomatis atau tertinggi. */
    val videoVariantId: String? = null,
    val audioIds: List<String> = emptyList(),
    val subtitleIds: List<String> = emptyList(),
    val format: FileFormat = FileFormat.AUTO,
    /** Null = pakai Lokasi penyimpanan di Pengaturan. */
    val destinationUri: String? = null,
    val startImmediately: Boolean = true,
)

/** Pilihan yang ditampilkan di dialog Unduh. */
data class DownloadOptions(
    val qualities: List<VideoVariant>,
    val audios: List<AudioVariant>,
    val subtitles: List<SubtitleVariant>,
    val formats: List<FileFormat>,
    val isAdaptive: Boolean,
)

/** Satu baris di tab Antrean. */
data class TaskState(
    val id: TaskId,
    val episodeId: EpisodeId,
    val seriesId: SeriesId,
    val seriesTitle: String,
    val episodeLabel: String,
    val status: DownloadStatus,
    /** 0..100 */
    val percent: Int,
    val bytesDone: Long,
    val bytesTotal: Long?,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
    /** Nomor urut antrean, mulai dari 1. */
    val queuePosition: Int,
    /** Pesan singkat bila FAILED. */
    val error: String? = null,
    /**
     * Ditambah 30 Nov 2026 (engine): perkiraan waktu link kedaluwarsa (epoch millis), null bila
     * tidak diketahui. Dipakai teks "link aman sampai ..." saat unduhan dijeda.
     */
    val linkExpiresAtMillis: Long? = null,
    /** Ditambah 30 Nov 2026 (engine): nama penyedia yang sedang dipakai, null bila hanya satu. */
    val providerName: String? = null,
    /**
     * Ditambah 28 Des 2026: teks tombol "Lanjut tanpa audio" atau "Lanjut tanpa subtitle" bila tugas
     * dijeda menunggu keputusan pengguna soal audio/subtitle bermasalah; null bila tidak ada keputusan.
     * [error] berisi pertanyaannya.
     */
    val skipLabel: String? = null,
)

/** Satu baris di tab Selesai. */
data class CompletedDownload(
    val taskId: TaskId,
    val episodeId: EpisodeId,
    val seriesId: SeriesId,
    val seriesTitle: String,
    val episodeLabel: String,
    val sizeBytes: Long,
    /** Contoh "mp4", "mkv", "ts". */
    val format: String,
    val sourceName: String?,
    val completedAtMillis: Long,
    /** False bila file hilang di luar app. */
    val fileExists: Boolean,
    val fileUri: String?,
)

/** Progres satu koneksi (khusus unduhan non-HLS). */
data class ConnectionInfo(
    val index: Int,
    val state: PartStateKind,
    val bytesDone: Long,
    val bytesTotal: Long,
)

/** Progres satu segmen HLS yang sedang diunduh. [index] mulai dari 0, [percent] 0..100. */
data class SegmentProgress(
    val index: Int,
    val percent: Int,
)

/**
 * Ringkasan segmen (khusus HLS). map berisi status tiap segmen untuk peta kotak-kotak kecil.
 * Perubahan kontrak (dari yomi-ui, Batch 5): [active] menambahkan persen tiap segmen yang sedang diunduh, untuk lembar Info.
 */
data class SegmentSummary(
    val total: Int,
    val done: Int,
    val running: Int,
    val failed: Int,
    val map: List<PartStateKind>,
    /** Segmen yang sedang diunduh beserta persennya. Kosong bila engine tidak melaporkannya. */
    val active: List<SegmentProgress> = emptyList(),
)

/** Isi lembar Info satu unduhan. */
data class TaskDetail(
    val task: TaskState,
    val fileName: String,
    val kind: DownloadKind,
    /** Apakah server mendukung resume (dan koneksi ganda). */
    val supportsResume: Boolean,
    /** Terisi untuk non-HLS. */
    val connections: List<ConnectionInfo>,
    /** Terisi untuk HLS. */
    val segments: SegmentSummary?,
)
