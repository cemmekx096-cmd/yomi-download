// app/src/main/java/id/yomi/app/download/repository/PlanCodec.kt
package id.yomi.app.download.repository

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.http.ResumeState
import id.yomi.app.download.model.PartStatus

/** Satu potongan seperti tersimpan di tabel part_states (tanpa kolom yang tidak dipakai file biasa). */
data class StoredPart(
    val id: Long,
    val index: Int,
    val rangeStart: Long,
    val rangeEnd: Long,
    val bytesDone: Long,
    val status: PartStatus,
) {
    val length: Long get() = rangeEnd - rangeStart + 1
}

/** Satu baris yang perlu ditulis ulang ke part_states. */
data class PartUpdate(val id: Long, val bytesDone: Long, val status: PartStatus)

/**
 * Penerjemah antara rencana unduhan (model pengunduh) dan baris part_states (model database).
 * Murni, tanpa Room dan Android, jadi bisa dites di JVM. RoomTaskStore hanya menyambungkannya
 * ke DAO di dalam transaksi.
 *
 * Satu potongan dianggap DONE bila byte tertulis sudah sepanjang potongannya; selain itu PENDING.
 * Status RUNNING tidak pernah disimpan: keadaan "sedang berjalan" milik task, bukan potongan, dan
 * dengan begitu tidak ada yang perlu dipulihkan bila app mati mendadak.
 */
object PlanCodec {

    /** Potongan yang akan disimpan untuk rencana ini, semuanya bytesDone 0. Kosong bila rencana tanpa potongan. */
    fun newParts(plan: DownloadPlan): List<ChunkRange> = plan.chunks.sortedBy { it.index }

    /**
     * Keadaan resume dari yang tersimpan. Null bila tidak bisa melanjutkan: server tidak mendukung
     * Range, ukuran tidak diketahui, tidak ada potongan, atau potongan tidak menyambung dari byte 0
     * sampai akhir tanpa celah (data rusak, lebih aman mulai dari nol).
     */
    fun resumeOf(
        supportsResume: Boolean,
        totalBytes: Long?,
        validator: String?,
        parts: List<StoredPart>,
    ): ResumeState? {
        if (!supportsResume || totalBytes == null || totalBytes <= 0L || parts.isEmpty()) return null
        val sorted = parts.sortedBy { it.index }
        if (!contiguous(sorted, totalBytes)) return null
        return ResumeState(
            totalBytes = totalBytes,
            validator = validator,
            chunks = sorted.map { ChunkRange(it.index, it.rangeStart, it.rangeEnd) },
            doneByChunk = sorted.associate { it.index to it.bytesDone.coerceIn(0L, it.length) },
        )
    }

    /**
     * Baris yang benar-benar berubah akibat [doneByChunk]. Indeks yang tidak dikenal diabaikan,
     * byte dipangkas ke 0..panjang potongan, dan baris yang nilainya sama tidak ikut ditulis.
     */
    fun progressChanges(parts: List<StoredPart>, doneByChunk: Map<Int, Long>): List<PartUpdate> {
        val changes = ArrayList<PartUpdate>()
        for (part in parts) {
            val reported = doneByChunk[part.index] ?: continue
            val bytes = reported.coerceIn(0L, part.length)
            val status = if (bytes >= part.length) PartStatus.DONE else PartStatus.PENDING
            if (bytes != part.bytesDone || status != part.status) changes += PartUpdate(part.id, bytes, status)
        }
        return changes
    }

    private fun contiguous(sorted: List<StoredPart>, total: Long): Boolean {
        if (sorted.first().rangeStart != 0L) return false
        if (sorted.last().rangeEnd != total - 1) return false
        if (sorted.any { it.rangeEnd < it.rangeStart }) return false
        return sorted.zipWithNext().all { (a, b) -> a.rangeEnd + 1 == b.rangeStart }
    }
}
