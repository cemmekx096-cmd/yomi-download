// app/src/main/java/id/yomi/app/download/tracks/LocalTrackFiles.kt
package id.yomi.app.download.tracks

import java.io.File
import java.io.IOException

/** Hasil menyalin file lokal sebagai track. */
sealed interface LocalCopyResult {
    data class Copied(val size: Long) : LocalCopyResult
    data object Missing : LocalCopyResult
    data class Failed(val error: IOException) : LocalCopyResult
}

/**
 * Pekerjaan file untuk track yang sumbernya file di perangkat (subtitle dari extension). Hanya java.io,
 * jadi bisa dites di JVM.
 *
 * Alasan "staging": extension membuang file subtitle episode lain setiap kali meminta link baru, jadi
 * file harus disalin dulu ke folder milik Yomi saat tugas dibuat, baru diambil downloader nanti.
 */
object LocalTrackFiles {

    /** Nama file staging yang stabil per episode: sama untuk id yang sama, beda untuk id berbeda. */
    fun stagedName(episodeId: String, extension: String): String =
        "sub_" + Integer.toHexString(episodeId.hashCode()) + "_" + episodeId.length + "." + extension

    /**
     * Link http(s) dikembalikan apa adanya. Link file:// disalin ke [stagingDir] dan link salinannya
     * dikembalikan. Null bila file sumber tidak ada atau gagal disalin.
     */
    fun stage(sourceUrl: String, episodeId: String, extension: String, stagingDir: File): String? {
        val path = LocalFileLink.pathOf(sourceUrl) ?: return sourceUrl
        val source = File(path)
        if (!source.isFile) return null
        return try {
            stagingDir.mkdirs()
            val staged = File(stagingDir, stagedName(episodeId, extension))
            source.copyTo(staged, overwrite = true)
            LocalFileLink.urlOf(staged.absolutePath)
        } catch (e: IOException) {
            null
        }
    }

    /**
     * Membuang file staging yang terakhir diubah lebih dari [maxAgeMs] lalu. Mengembalikan jumlah yang
     * dibuang. Hanya menyentuh file langsung di [stagingDir] (bukan subfolder).
     */
    fun sweep(stagingDir: File, nowMs: Long, maxAgeMs: Long): Int {
        val files = stagingDir.listFiles() ?: return 0
        var removed = 0
        for (f in files) {
            if (f.isFile && nowMs - f.lastModified() > maxAgeMs && f.delete()) removed++
        }
        return removed
    }

    /** Menyalin file lokal dari [url] ke [target]. Target lama ditimpa. */
    fun copy(url: String, target: File): LocalCopyResult {
        val path = LocalFileLink.pathOf(url) ?: return LocalCopyResult.Missing
        val source = File(path)
        if (!source.isFile) return LocalCopyResult.Missing
        return try {
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
            LocalCopyResult.Copied(target.length())
        } catch (e: IOException) {
            LocalCopyResult.Failed(e)
        }
    }
}
