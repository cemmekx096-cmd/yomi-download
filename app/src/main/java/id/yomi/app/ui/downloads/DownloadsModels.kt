// path: app/src/main/java/id/yomi/app/ui/downloads/DownloadsModels.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import java.util.Locale

/** Dua tab dalam layar Unduhan. */
enum class DownloadsTab { QUEUE, COMPLETED }

/** Keadaan layar Unduhan. Immutable, dipakai langsung oleh [DownloadsScreen]. */
data class DownloadsUiState(
    val tab: DownloadsTab = DownloadsTab.QUEUE,
    val queue: List<TaskState> = emptyList(),
    val completed: List<DatedGroup<CompletedDownload>> = emptyList(),
    /** Mode pilih di tab Selesai. Tidak kosong = mode pilih aktif. */
    val selected: Set<TaskId> = emptySet(),
    /** Tidak null = lembar Info terbuka. */
    val info: TaskDetail? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Dari DisplaySettings.relativeTimestamps: "Hari ini" dan "Kemarin" alih-alih tanggal. */
    val relativeDates: Boolean = true,
    /** Dari DisplaySettings.dateFormat. Null = format bawaan sistem. */
    val datePattern: String? = null,
) {
    val queueCount: Int
        get() = queue.size

    val completedCount: Int
        get() = completed.sumOf { it.items.size }

    /** Mode tombol melayang di tab Antrean. Null = tombol disembunyikan. */
    val fabMode: QueueFabMode?
        get() = queueFabMode(queue)

    /** True bila tombol melayang berlabel "Lanjutkan semua". */
    val allPaused: Boolean
        get() = fabMode == QueueFabMode.RESUME_ALL
}

interface DownloadsActions {
    fun onTab(tab: DownloadsTab)
    fun onPause(id: TaskId)
    fun onResume(id: TaskId)
    fun onRetry(id: TaskId)

    /** Tugas dijeda menunggu keputusan: buang audio/subtitle yang bermasalah dan lanjutkan. */
    fun onContinueWithout(id: TaskId) {}

    /** Dipanggil setelah UI mengonfirmasi: unduhan dihentikan dan semua file yang sudah terunduh dihapus. */
    fun onCancel(id: TaskId)
    fun onCancelSeries(id: SeriesId)
    fun onMoveUp(id: TaskId)
    fun onMoveDown(id: TaskId)
    fun onPauseAll()
    fun onResumeAll()
    fun onCancelAll()

    /** null = tutup lembar Info. */
    fun onInfo(id: TaskId?)
    fun onOpenSeries(id: SeriesId)
    fun onPlay(id: EpisodeId)
    fun onToggleSelect(id: TaskId)
    fun onClearSelection()
    fun onRemoveFromList(ids: Set<TaskId>)
    fun onDeleteFiles(ids: Set<TaskId>)
    fun onClearCompleted()
}

/** Isi tombol melayang di tab Antrean. */
enum class QueueFabMode { PAUSE_ALL, RESUME_ALL }

/**
 * "Jeda semua" bila masih ada yang berjalan, antre, atau digabung; "Lanjutkan semua" bila yang tersisa
 * hanya yang dijeda; tidak ada tombol bila antrean kosong atau hanya berisi yang gagal.
 */
fun queueFabMode(queue: List<TaskState>): QueueFabMode? = when {
    queue.any { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.MERGING } ->
        QueueFabMode.PAUSE_ALL
    queue.any { it.status == DownloadStatus.PAUSED } -> QueueFabMode.RESUME_ALL
    else -> null
}

/** Gaya bar progres menurut status: gradasi, hijau, kuning, abu-abu beranimasi, merah. */
enum class ProgressStyle { DOWNLOADING, MERGING, COMPLETED, PAUSED, QUEUED, FAILED }

fun progressStyleOf(status: DownloadStatus): ProgressStyle = when (status) {
    DownloadStatus.RUNNING -> ProgressStyle.DOWNLOADING
    DownloadStatus.MERGING -> ProgressStyle.MERGING
    DownloadStatus.COMPLETED -> ProgressStyle.COMPLETED
    DownloadStatus.PAUSED -> ProgressStyle.PAUSED
    DownloadStatus.QUEUED -> ProgressStyle.QUEUED
    DownloadStatus.FAILED -> ProgressStyle.FAILED
}

/** Menu titik tiga yang tersedia untuk satu baris antrean. */
data class RowCapabilities(
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
    val canPause: Boolean,
    val canResume: Boolean,
    val canRetry: Boolean,
)

fun rowCapabilities(task: TaskState, queueSize: Int): RowCapabilities = RowCapabilities(
    canMoveUp = task.queuePosition > 1,
    canMoveDown = task.queuePosition < queueSize,
    canPause = task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.QUEUED,
    canResume = task.status == DownloadStatus.PAUSED,
    canRetry = task.status == DownloadStatus.FAILED,
)

private val SIZE_UNITS = listOf("KiB", "MiB", "GiB", "TiB")

/** Ukuran berkas dengan satuan biner, contoh "24,13 MiB". Di bawah 1 KiB ditulis dalam byte. */
fun formatFileSize(bytes: Long, locale: Locale = Locale.getDefault()): String {
    val safe = bytes.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe B"
    var value = safe.toDouble()
    var unit = -1
    while (value >= 1024.0 && unit < SIZE_UNITS.lastIndex) {
        value /= 1024.0
        unit++
    }
    return String.format(locale, "%.2f %s", value, SIZE_UNITS[unit])
}

/** Kecepatan unduh, contoh "2,29 MiB/dtk". */
fun formatSpeed(bytesPerSecond: Long, locale: Locale = Locale.getDefault()): String =
    formatFileSize(bytesPerSecond, locale) + "/dtk"

/** Sisa waktu sebagai "m:dd" atau "j:mm:dd". Null atau negatif ditampilkan sebagai "0:00". */
fun formatEta(seconds: Long?): String {
    val total = (seconds ?: 0L).coerceAtLeast(0L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, secs)
    }
}

/** Semua id unduhan yang tampil di tab Selesai (untuk "pilih semua"). */
fun completedIds(groups: List<DatedGroup<CompletedDownload>>): Set<TaskId> =
    groups.flatMap { group -> group.items.map { it.taskId } }.toSet()

/** Total ukuran semua unduhan di tab Selesai. */
fun totalCompletedSize(groups: List<DatedGroup<CompletedDownload>>): Long =
    groups.sumOf { group -> group.items.sumOf { it.sizeBytes } }

/** Baris keterangan satu unduhan selesai: "mp4 · 24,13 MiB · Sumber Demo" (sumber dilewati bila kosong). */
fun completedMeta(item: CompletedDownload, locale: Locale = Locale.getDefault()): String =
    listOfNotNull(
        item.format.ifBlank { null },
        formatFileSize(item.sizeBytes, locale),
        item.sourceName?.ifBlank { null },
    ).joinToString(" · ")
