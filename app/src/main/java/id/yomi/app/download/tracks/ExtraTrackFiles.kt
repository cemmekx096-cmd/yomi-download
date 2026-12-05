// app/src/main/java/id/yomi/app/download/tracks/ExtraTrackFiles.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.storage.StoragePaths
import java.io.File

/**
 * Penamaan file untuk track tambahan (audio dan subtitle) yang diunduh bersama video.
 *
 * Selama unduh, track tambahan hidup di folder sementara task di samping file video:
 *   extra_audio.part  -> sedang diunduh (dibuang dan diulang dari awal bila terputus)
 *   extra_audio.done  -> selesai dan siap dipindah (dilewati saat task dilanjutkan)
 * Saat video selesai, file .done dipindah ke folder judul sebagai file pendamping:
 *   Judul - E01.mp4   (video)
 *   Judul - E01.audio.m4a
 *   Judul - E01.srt   (subtitle tanpa penanda bahasa, supaya pemutar langsung memasangkannya)
 *
 * Murni, tanpa Android.
 */
object ExtraTrackFiles {
    private fun stem(kind: TrackKind): String {
        require(kind != TrackKind.VIDEO) { "Video bukan track tambahan" }
        return "extra_" + kind.name.lowercase()
    }

    fun partFile(dir: File, kind: TrackKind): File = File(dir, stem(kind) + ".part")

    fun doneFile(dir: File, kind: TrackKind): File = File(dir, stem(kind) + ".done")

    /** Nama file pendamping di samping video bernama [videoFileName]. */
    fun sidecarName(videoFileName: String, kind: TrackKind, extension: String): String {
        val tag = when (kind) {
            TrackKind.AUDIO -> "audio"
            TrackKind.SUBTITLE -> ""
            TrackKind.VIDEO -> throw IllegalArgumentException("Video bukan track tambahan")
        }
        return StoragePaths.sidecarFileName(videoFileName, tag, extension)
    }
}
