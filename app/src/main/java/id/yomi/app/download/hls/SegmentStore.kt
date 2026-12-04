// app/src/main/java/id/yomi/app/download/hls/SegmentStore.kt
package id.yomi.app.download.hls

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/**
 * Tempat segmen HLS yang sudah diunduh, satu file per segmen (`seg_00001`), di folder sementara
 * milik task. Segmen dianggap selesai bila file bernama final ada dan tidak kosong; file ditulis
 * dulu ke `.part` lalu di-rename, jadi segmen setengah jadi tidak pernah dikira selesai. Inilah
 * dasar resume unduhan per segmen: yang sudah selesai tidak diunduh ulang.
 *
 * `open` supaya tes bisa menyuntikkan kegagalan tulis.
 */
open class SegmentStore(private val dir: File) {

    fun doneFile(index: Int) = File(dir, String.format(Locale.ROOT, "seg_%05d", index))

    private fun partFile(index: Int) = File(dir, String.format(Locale.ROOT, "seg_%05d.part", index))

    /** Indeks segmen yang sudah selesai beserta ukurannya. Sisa `.part` dihapus. */
    fun scanDone(count: Int): Map<Int, Long> {
        if (!dir.isDirectory) return emptyMap()
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        val done = LinkedHashMap<Int, Long>()
        for (i in 0 until count) {
            val f = doneFile(i)
            if (f.isFile && f.length() > 0L) done[i] = f.length()
        }
        return done
    }

    @Throws(IOException::class)
    open fun writeDone(index: Int, data: ByteArray) {
        if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) throw IOException("Tidak bisa membuat folder segmen: $dir")
        val part = partFile(index)
        FileOutputStream(part).use { it.write(data) }
        val target = doneFile(index)
        if (target.exists() && !target.delete()) throw IOException("Tidak bisa mengganti ${target.name}")
        if (!part.renameTo(target)) throw IOException("Tidak bisa menamai ulang ${part.name}")
    }

    /**
     * Menggabungkan segmen 0 sampai count-1 berurutan ke [output] (ditimpa). Mengembalikan jumlah byte.
     * Melempar IOException bila ada segmen yang hilang.
     */
    @Throws(IOException::class)
    fun merge(count: Int, output: File): Long {
        var total = 0L
        val buffer = ByteArray(256 * 1024)
        FileOutputStream(output, false).use { out ->
            for (i in 0 until count) {
                val f = doneFile(i)
                if (!f.isFile || f.length() == 0L) throw IOException("Segmen ${i + 1} dari $count hilang saat penggabungan.")
                FileInputStream(f).use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        total += n
                    }
                }
            }
        }
        return total
    }

    /** Menghapus semua segmen dan foldernya. */
    fun clear() {
        dir.deleteRecursively()
    }
}
