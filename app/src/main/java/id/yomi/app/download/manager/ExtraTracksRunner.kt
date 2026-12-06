// app/src/main/java/id/yomi/app/download/manager/ExtraTracksRunner.kt
package id.yomi.app.download.manager

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.storage.FileMover
import id.yomi.app.download.tracks.ExtraFetcher
import id.yomi.app.download.tracks.ExtraProgress
import id.yomi.app.download.tracks.ExtraResult
import id.yomi.app.download.tracks.ExtraTrackFiles
import id.yomi.app.download.tracks.MultiTrackProgress
import id.yomi.app.download.tracks.SubtitleSniffer
import id.yomi.app.download.tracks.TrackFailurePolicy
import id.yomi.app.download.tracks.TrackOutcome
import id.yomi.app.download.tracks.TrackSpec
import java.io.File
import java.io.IOException

/**
 * Bagian audio dan subtitle dari satu task multi-track.
 *
 *  - [run] mengunduh track tambahan satu per satu (urutan dari task: audio, lalu subtitle) ke folder
 *    sementara task. Track yang sudah selesai pada putaran sebelumnya (file .done) dilewati; yang
 *    terputus diulang dari awal. Bila satu track gagal, aturan [TrackFailurePolicy] menentukan: tanya
 *    pengguna (task dijeda dengan pertanyaan), gagalkan task, atau jeda karena ruang habis.
 *  - [finish] dipanggil setelah video dipindah ke folder judul, lalu memindahkan track yang selesai
 *    ke sebelah video sebagai file pendamping.
 *
 * Tidak mengubah status task selain lewat [TaskStore]; pembatalan koroutine dibiarkan merambat.
 * Tanpa Android.
 */
class ExtraTracksRunner(
    private val store: TaskStore,
    private val fetcher: ExtraFetcher,
    private val live: LiveProgress,
    private val log: (String) -> Unit = {},
) {
    /**
     * True bila semua track tambahan siap dan video boleh mulai. False bila task sudah dijeda atau
     * digagalkan di sini (pemanggil berhenti tanpa menulis status lagi).
     */
    suspend fun run(task: DownloadTaskEntity, dir: File, progress: MultiTrackProgress): Boolean {
        if (task.pendingDecision != null) store.setPendingDecision(task.id, null)
        val headers = task.headerMap()
        for ((index, spec) in task.extraTrackList().withIndex()) {
            val done = ExtraTrackFiles.doneFile(dir, spec.kind)
            if (done.isFile && done.length() > 0) {
                progress.finish(index, done.length())
                continue
            }
            live.setPhase(task.id, phaseLabel(spec.kind))
            val part = ExtraTrackFiles.partFile(dir, spec.kind)
            val reporter = ExtraProgress { d, t ->
                progress.update(index, d, t)
                live.update(task.id, progress.bytesDone(), progress.bytesTotal())
            }
            val result = checked(spec, part, fetcher.download(spec, headers, part, reporter))
            when (result) {
                is ExtraResult.Completed -> {
                    if (!promote(part, done)) {
                        return fail(task, "Tidak bisa menyimpan ${label(spec.kind)} sementara.")
                    }
                    progress.finish(index, done.length())
                }
                is ExtraResult.Paused -> {
                    store.transition(task.id, DownloadStatus.PAUSED, result.reason)
                    return false
                }
                is ExtraResult.Failed -> {
                    part.delete()
                    log("task #${task.id}: ${spec.kind} gagal: ${result.error.kind} ${result.error.message}")
                    return when (TrackFailurePolicy.decide(spec.kind, result.error.kind)) {
                        TrackOutcome.ASK_USER -> {
                            store.setPendingDecision(task.id, spec.kind)
                            store.transition(task.id, DownloadStatus.PAUSED, TrackFailurePolicy.askText(spec.kind, result.error))
                            false
                        }
                        TrackOutcome.FAIL_TASK -> fail(task, TrackFailurePolicy.failureText(spec.kind, result.error))
                        TrackOutcome.PAUSE_TASK -> {
                            store.transition(task.id, DownloadStatus.PAUSED, result.error.message)
                            false
                        }
                    }
                }
            }
        }
        live.setPhase(task.id, PHASE_VIDEO)
        return true
    }

    /**
     * Memindahkan track yang selesai ke folder [finalFile] sebagai file pendamping. Mengembalikan
     * daftar masalah (kosong bila semua lancar); masalah tidak menggagalkan task.
     */
    fun finish(task: DownloadTaskEntity, dir: File, finalFile: File): List<String> {
        val problems = ArrayList<String>()
        val target = finalFile.parentFile ?: return problems
        for (spec in task.extraTrackList()) {
            val done = ExtraTrackFiles.doneFile(dir, spec.kind)
            if (!done.isFile) continue
            try {
                val ext = if (spec.kind == TrackKind.SUBTITLE) SubtitleSniffer.extensionFor(head(done), spec.extension) else spec.extension
                val name = ExtraTrackFiles.sidecarName(finalFile.name, spec.kind, ext)
                FileMover.move(done, FileMover.uniqueTarget(target, name))
            } catch (e: IOException) {
                log("task #${task.id}: gagal memindahkan ${spec.kind}: $e")
                problems += "${label(spec.kind).replaceFirstChar { it.uppercase() }} tidak bisa dipindahkan ke folder judul."
            }
        }
        return problems
    }

    /** Pemeriksaan isi: sub berupa halaman web atau file kosong dianggap gagal, bukan berhasil. */
    private fun checked(spec: TrackSpec, part: File, result: ExtraResult): ExtraResult {
        if (result !is ExtraResult.Completed) return result
        if (part.length() == 0L) return ExtraResult.Failed(DownloadError(ErrorKind.UNKNOWN, "File ${label(spec.kind)} dari server kosong"))
        if (spec.kind == TrackKind.SUBTITLE && SubtitleSniffer.looksLikeHtml(head(part))) {
            return ExtraResult.Failed(DownloadError(ErrorKind.UNKNOWN, "Isi link bukan subtitle (halaman web)"))
        }
        return result
    }

    private suspend fun fail(task: DownloadTaskEntity, message: String): Boolean {
        store.transition(task.id, DownloadStatus.FAILED, message)
        return false
    }

    private fun promote(part: File, done: File): Boolean {
        done.delete()
        return try {
            FileMover.move(part, done)
            true
        } catch (e: IOException) {
            log("gagal memindahkan ${part.name}: $e")
            false
        }
    }

    private fun head(file: File): ByteArray = file.inputStream().use { input ->
        val buffer = ByteArray(SubtitleSniffer.HEAD_BYTES)
        val n = input.read(buffer)
        if (n <= 0) ByteArray(0) else buffer.copyOf(n)
    }

    private fun label(kind: TrackKind): String = if (kind == TrackKind.AUDIO) "audio" else "subtitle"

    companion object {
        const val PHASE_VIDEO = "Video"

        fun phaseLabel(kind: TrackKind): String = when (kind) {
            TrackKind.AUDIO -> "Audio"
            TrackKind.SUBTITLE -> "Subtitle"
            TrackKind.VIDEO -> PHASE_VIDEO
        }
    }
}
