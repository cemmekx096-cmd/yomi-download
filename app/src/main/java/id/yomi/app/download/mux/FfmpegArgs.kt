// app/src/main/java/id/yomi/app/download/mux/FfmpegArgs.kt
package id.yomi.app.download.mux

import java.util.Locale

/**
 * Menyusun argumen ffmpeg untuk [MuxRequest]. Murni (tanpa Android) supaya bisa dites.
 * Argumen dikirim sebagai daftar (bukan satu string), jadi spasi dan tanda kutip di nama file aman.
 *
 * Aturan:
 *  - Semua stream disalin tanpa encode ulang (-c copy); cepat dan tanpa penurunan kualitas.
 *  - Kontainer hasil selalu Matroska (mkv): menerima hampir semua codec dan subtitle teks.
 *  - Ada audio pendamping: pakai audionya saja, audio bawaan video diabaikan.
 *    Tanpa audio pendamping: audio bawaan video (bila ada) ikut.
 *  - Subtitle ass/ssa disalin sebagai ass; format lain (srt, vtt, ...) dikonversi ke srt.
 *  - Bila [MuxRequest.maxDurationSeconds] ada, hasil dipotong di durasi itu.
 */
object FfmpegArgs {

    fun build(request: MuxRequest): List<String> {
        val args = ArrayList<String>()
        args += listOf("-y", "-hide_banner", "-nostdin")
        args += listOf("-i", request.video.path)
        var next = 1
        var audioIndex = -1
        var subIndex = -1
        if (request.audio != null) {
            args += listOf("-i", request.audio.path)
            audioIndex = next++
        }
        if (request.subtitle != null) {
            args += listOf("-i", request.subtitle.path)
            subIndex = next++
        }

        args += listOf("-map", "0:v:0")
        if (audioIndex >= 0) args += listOf("-map", "$audioIndex:a:0") else args += listOf("-map", "0:a?")
        if (subIndex >= 0) args += listOf("-map", "$subIndex:s:0")

        args += listOf("-c:v", "copy", "-c:a", "copy")
        if (subIndex >= 0) args += listOf("-c:s", subtitleCodec(request.subtitleExtension))

        val limit = request.maxDurationSeconds
        if (limit != null && limit > 0.0) args += listOf("-t", formatSeconds(limit))

        args += listOf("-f", "matroska", request.output.path)
        return args
    }

    /** ass dan ssa dipertahankan; selain itu dikonversi ke srt. */
    fun subtitleCodec(extension: String): String = when (extension.lowercase()) {
        "ass", "ssa" -> "ass"
        else -> "srt"
    }

    fun formatSeconds(seconds: Double): String = String.format(Locale.ROOT, "%.3f", seconds)
}
