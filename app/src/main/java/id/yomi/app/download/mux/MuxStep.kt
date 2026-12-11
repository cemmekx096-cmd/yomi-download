// app/src/main/java/id/yomi/app/download/mux/MuxStep.kt
package id.yomi.app.download.mux

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.tracks.ExtraTrackFiles
import id.yomi.app.download.tracks.SubtitleSniffer
import java.io.File

sealed interface MuxStepResult {
    /** Tidak ada audio atau subtitle yang siap; tidak ada yang perlu digabung. */
    data object NothingToMux : MuxStepResult

    /**
     * Berhasil. [file] adalah hasil gabungan, [fileName] nama akhir (ekstensi mkv), [consumed] file
     * track yang sudah masuk ke dalam hasil (pemanggil menghapusnya agar tidak dipindah sebagai pendamping).
     */
    data class Muxed(val file: File, val fileName: String, val consumed: List<File>) : MuxStepResult

    /** Gagal; pemanggil kembali ke file pendamping terpisah dan mencatat peringatan. */
    data class Failed(val message: String) : MuxStepResult
}

/** Penamaan hasil gabungan. Murni. */
object MuxNaming {
    const val OUTPUT_NAME = "muxed.mkv"
    const val EXTENSION = "mkv"

    /** "Judul - E1.ts" menjadi "Judul - E1.mkv"; tanpa ekstensi, ".mkv" ditambahkan. */
    fun mkvName(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        return "$stem.$EXTENSION"
    }
}

/**
 * Langkah penggabungan setelah video selesai diunduh: video + audio + subtitle menjadi satu mkv.
 * Hasil ditulis di folder sementara task ([dir]), jadi pemindahan ke folder judul tetap satu disk.
 * Tidak mengubah file sumber. Tanpa Android (muxer-nya yang memakai ffmpeg).
 */
class MuxStep(
    private val muxer: Muxer,
    private val log: (String) -> Unit = {},
) {
    suspend fun run(task: DownloadTaskEntity, video: File, dir: File): MuxStepResult {
        var audioFile: File? = null
        var subFile: File? = null
        var subExt = "srt"
        for (spec in task.extraTrackList()) {
            val done = ExtraTrackFiles.doneFile(dir, spec.kind)
            if (!done.isFile || done.length() == 0L) continue
            when (spec.kind) {
                TrackKind.AUDIO -> audioFile = done
                TrackKind.SUBTITLE -> {
                    subFile = done
                    subExt = SubtitleSniffer.extensionFor(head(done), spec.extension)
                }
                TrackKind.VIDEO -> Unit
            }
        }
        if (audioFile == null && subFile == null) return MuxStepResult.NothingToMux

        val output = File(dir, MuxNaming.OUTPUT_NAME)
        output.delete()
        val request = MuxRequest(video, audioFile, subFile, subExt, output, maxDurationSeconds = null)
        log("task #${task.id}: gabung audio=${audioFile != null} subtitle=${subFile != null}")
        return when (val result = muxer.mux(request)) {
            is MuxResult.Done -> MuxStepResult.Muxed(output, MuxNaming.mkvName(task.fileName), listOfNotNull(audioFile, subFile))
            is MuxResult.Failed -> {
                output.delete()
                MuxStepResult.Failed(result.message)
            }
        }
    }

    private fun head(file: File): ByteArray = file.inputStream().use { input ->
        val buffer = ByteArray(SubtitleSniffer.HEAD_BYTES)
        val n = input.read(buffer)
        if (n <= 0) ByteArray(0) else buffer.copyOf(n)
    }
}
