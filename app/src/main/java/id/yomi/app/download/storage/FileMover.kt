// app/src/main/java/id/yomi/app/download/storage/FileMover.kt
package id.yomi.app.download.storage

import java.io.File
import java.io.IOException

/**
 * Memindahkan file jadi dari folder sementara (data app) ke folder tujuan. Murni java.io, jadi
 * teruji di JVM.
 *
 * Folder sementara dan folder tujuan bisa berada di volume berbeda, sehingga rename sering gagal.
 * Bila rename gagal, file disalin ke nama sementara di folder tujuan lalu di-rename, jadi file
 * setengah jadi tidak pernah memakai nama akhir.
 */
object FileMover {

    private const val BUFFER_BYTES = 256 * 1024
    private const val PARTIAL_SUFFIX = ".moving"

    /** Memindahkan [source] ke [target]. Melempar IOException bila sumber tidak ada atau tujuan sudah ada. */
    fun move(source: File, target: File) {
        if (!source.isFile) throw IOException("File sumber tidak ada: ${source.path}")
        if (target.exists()) throw IOException("Tujuan sudah ada: ${target.path}")
        val parent = target.absoluteFile.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
            throw IOException("Tidak bisa membuat folder: ${parent.path}")
        }
        if (source.renameTo(target)) return
        copyThenDelete(source, target)
    }

    /** Jalur cadangan saat rename gagal. Terpisah supaya bisa dites langsung. */
    internal fun copyThenDelete(source: File, target: File) {
        val partial = File(target.absoluteFile.parentFile, target.name + PARTIAL_SUFFIX)
        try {
            source.inputStream().use { input ->
                partial.outputStream().use { output -> input.copyTo(output, BUFFER_BYTES) }
            }
            if (!partial.renameTo(target)) throw IOException("Gagal memberi nama akhir: ${target.path}")
        } catch (e: IOException) {
            partial.delete()
            throw e
        }
        // Sumber yang gagal dihapus tidak fatal: folder sementara task dibersihkan terpisah.
        source.delete()
    }

    /**
     * Nama tujuan yang belum dipakai di [directory]. Bila [plannedName] bebas, dipakai apa adanya;
     * bila tidak (mis. pengguna menaruh file bernama sama), ditambah " (1)", " (2)", dan seterusnya.
     * Perbandingan tidak peka huruf besar kecil.
     */
    fun uniqueTarget(directory: File, plannedName: String): File {
        val existing = directory.list()?.toList() ?: emptyList()
        val dot = plannedName.lastIndexOf('.')
        val base = if (dot > 0) plannedName.substring(0, dot) else plannedName
        val extension = if (dot > 0) plannedName.substring(dot + 1) else ""
        return File(directory, FileNameSanitizer.uniqueFileName(base, extension, existing))
    }
}
