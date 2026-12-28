// app/src/main/java/id/yomi/app/adapter/DownloadMapping.kt
package id.yomi.app.adapter

import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.ConnectionInfo
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DownloadKind
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.PartStateKind
import id.yomi.app.contract.SegmentSummary
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.db.entity.PartStateEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.PartStatus
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.repository.TaskMappers
import id.yomi.app.library.DayGrouping
import id.yomi.app.library.DownloadedSeries
import id.yomi.app.library.SeriesIds
import java.util.TimeZone
import id.yomi.app.download.model.DownloadStatus as EngineStatus

/**
 * Menerjemahkan task unduhan mesin ke model kontrak untuk tab Unduhan baru. Murni (tanpa Android).
 *
 * Dua id anime berbeda bentuk: mesin menyimpan "<sumber>/<alamat>", pustaka dan kontrak memakai
 * "<sumber>:<alamat>". Di sini id seri selalu diubah ke bentuk pustaka agar kartu bisa dibuka.
 * Id episode sama di kedua sisi ("<sumber>/<alamat episode>").
 */
object DownloadMapping {

    /** Alasan tugas antre yang tidak dimulai karena "Hanya Wi-Fi" aktif di jaringan berkuota. */
    const val WAITING_FOR_WIFI = "Menunggu Wi-Fi"

    /** "kisskh//drama/1" menjadi "kisskh:/drama/1"; bentuk tak dikenal dikembalikan apa adanya. */
    fun libraryIdOf(downloadSeriesId: String): String =
        DownloadedSeries.parseId(downloadSeriesId)?.let { (s, r) -> SeriesIds.of(s, r) } ?: downloadSeriesId

    /** Kebalikan [libraryIdOf]. */
    fun downloadSeriesIdOf(libraryId: String): String =
        SeriesIds.parse(libraryId)?.let { (s, r) -> "$s/$r" } ?: libraryId

    /** Null untuk CANCELED: tugas dibatalkan tidak tampil di mana pun. */
    fun statusOf(status: EngineStatus): DownloadStatus? = when (status) {
        EngineStatus.QUEUED -> DownloadStatus.QUEUED
        EngineStatus.RUNNING -> DownloadStatus.RUNNING
        EngineStatus.PAUSED -> DownloadStatus.PAUSED
        EngineStatus.MERGING -> DownloadStatus.MERGING
        EngineStatus.COMPLETED -> DownloadStatus.COMPLETED
        EngineStatus.FAILED -> DownloadStatus.FAILED
        EngineStatus.CANCELED -> null
    }

    private fun trackLabel(kind: TrackKind): String = if (kind == TrackKind.AUDIO) "audio" else "subtitle"

    /**
     * Teks yang ditampilkan sebagai alasan: pesan gagal, pertanyaan bila dijeda menunggu pilihan
     * (audio/subtitle bermasalah), atau alasan jeda lain (contoh ruang habis). Null bila tidak ada.
     */
    fun reasonOf(task: DownloadTaskEntity, waitingForWifi: Boolean = false): String? = when (task.status) {
        EngineStatus.QUEUED -> if (waitingForWifi) WAITING_FOR_WIFI else null
        EngineStatus.FAILED -> task.errorMessage ?: "Gagal tanpa pesan"
        EngineStatus.PAUSED -> task.pendingDecisionKind()?.let { kind ->
            task.errorMessage ?: "${trackLabel(kind).replaceFirstChar { it.uppercase() }} bermasalah. Lanjutkan tanpa ${trackLabel(kind)}?"
        } ?: task.errorMessage
        else -> null
    }

    /** Teks tombol bila tugas dijeda menunggu keputusan soal audio/subtitle; null bila tidak. */
    fun skipLabelOf(task: DownloadTaskEntity): String? {
        if (task.status != EngineStatus.PAUSED) return null
        return task.pendingDecisionKind()?.let { "Lanjut tanpa ${trackLabel(it)}" }
    }

    /**
     * Keadaan satu task untuk daftar Antrean. Saat RUNNING angka dari [live] dipakai bila ada (lebih
     * segar). Kecepatan dan sisa waktu hanya saat RUNNING. [position] mulai dari 1.
     */
    fun taskState(task: DownloadTaskEntity, live: LiveSnapshot?, position: Int, waitingForWifi: Boolean = false): TaskState? {
        val status = statusOf(task.status) ?: return null
        val running = task.status == EngineStatus.RUNNING
        val useLive = running && live != null
        val done = if (useLive) live!!.bytesDone else task.bytesDone
        val total = if (useLive) live!!.bytesTotal else task.bytesTotal
        val completed = task.status == EngineStatus.COMPLETED
        return TaskState(
            id = TaskId(task.id.toString()),
            episodeId = EpisodeId(task.episodeId),
            seriesId = SeriesId(libraryIdOf(task.seriesId)),
            seriesTitle = task.seriesTitle,
            episodeLabel = task.episodeLabel,
            status = status,
            percent = if (completed) 100 else TaskMappers.percentOf(done, total),
            bytesDone = done,
            bytesTotal = total,
            speedBytesPerSec = if (running) live?.speedBytesPerSec ?: 0L else 0L,
            etaSeconds = if (running) live?.etaSeconds else null,
            queuePosition = position,
            error = reasonOf(task, waitingForWifi),
            linkExpiresAtMillis = task.linkExpiresAtMillis,
            providerName = task.providerName,
            skipLabel = skipLabelOf(task),
        )
    }

    /** Baris tab Selesai. [fileExists] hasil pengecekan file di penyimpanan (dihitung pemanggil). */
    fun completed(task: DownloadTaskEntity, fileExists: Boolean): CompletedDownload = CompletedDownload(
        taskId = TaskId(task.id.toString()),
        episodeId = EpisodeId(task.episodeId),
        seriesId = SeriesId(libraryIdOf(task.seriesId)),
        seriesTitle = task.seriesTitle,
        episodeLabel = task.episodeLabel,
        sizeBytes = task.bytesTotal ?: task.bytesDone,
        format = task.outputExtension.uppercase(),
        sourceName = task.sourceName,
        completedAtMillis = task.completedAtMillis ?: task.updatedAtMillis,
        fileExists = fileExists,
        fileUri = task.finalUri,
    )

    /** Tab Selesai dikelompokkan per hari (terbaru di atas). */
    fun completedGroups(
        tasks: List<DownloadTaskEntity>,
        exists: (String?) -> Boolean,
        zone: TimeZone = TimeZone.getDefault(),
    ): List<DatedGroup<CompletedDownload>> =
        DayGrouping.group(
            tasks.filter { it.status == EngineStatus.COMPLETED }.map { completed(it, exists(it.finalUri)) },
            { it.completedAtMillis },
            zone,
        )

    fun kindOf(type: DownloadType): DownloadKind = when (type) {
        DownloadType.HLS_MASTER, DownloadType.HLS_MEDIA -> DownloadKind.HLS
        DownloadType.HTTP_RANGE -> DownloadKind.HTTP_RANGE
        DownloadType.HTTP_SINGLE -> DownloadKind.HTTP_SINGLE
    }

    fun partKind(status: PartStatus): PartStateKind = when (status) {
        PartStatus.PENDING -> PartStateKind.PENDING
        PartStatus.RUNNING -> PartStateKind.RUNNING
        PartStatus.DONE -> PartStateKind.DONE
        PartStatus.FAILED -> PartStateKind.FAILED
    }

    /**
     * Rincian untuk lembar Info. HLS: ringkasan segmen (peta kotak-kotak). File biasa: koneksi yang
     * sedang berjalan atau gagal (potongan yang sudah selesai tidak ditampilkan). Persen per segmen
     * belum dilaporkan mesin, jadi [SegmentSummary.active] kosong.
     */
    fun detail(
        task: DownloadTaskEntity,
        live: LiveSnapshot?,
        position: Int,
        parts: List<PartStateEntity>,
        waitingForWifi: Boolean = false,
    ): TaskDetail? {
        val state = taskState(task, live, position, waitingForWifi) ?: return null
        val kind = kindOf(task.type)
        val segments = if (kind == DownloadKind.HLS && parts.isNotEmpty()) {
            SegmentSummary(
                total = parts.size,
                done = parts.count { it.status == PartStatus.DONE },
                running = parts.count { it.status == PartStatus.RUNNING },
                failed = parts.count { it.status == PartStatus.FAILED },
                map = parts.map { partKind(it.status) },
            )
        } else {
            null
        }
        val connections = if (kind == DownloadKind.HLS) {
            emptyList()
        } else {
            parts.filter { it.status == PartStatus.RUNNING || it.status == PartStatus.FAILED }.map {
                val size = if (it.rangeStart >= 0 && it.rangeEnd >= it.rangeStart) it.rangeEnd - it.rangeStart + 1 else task.bytesTotal ?: 0L
                ConnectionInfo(it.partIndex, partKind(it.status), it.bytesDone, size)
            }
        }
        return TaskDetail(
            task = state,
            fileName = "${task.fileName}.${task.outputExtension}",
            kind = kind,
            supportsResume = task.supportsResume,
            connections = connections,
            segments = segments,
        )
    }
}
