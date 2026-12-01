// app/src/main/java/id/yomi/app/download/http/RangeSink.kt
package id.yomi.app.download.http

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/**
 * Tempat menulis hasil unduhan per posisi. Beberapa koneksi menulis ke file yang sama pada posisi
 * berbeda lewat FileChannel (penulisan berposisi aman dipakai bersamaan), jadi tidak perlu tahap
 * penggabungan.
 *
 * [totalLength] diisi bila ukuran file diketahui: file disiapkan sepanjang itu di awal (sekaligus
 * memastikan ruang cukup di banyak sistem file). Bila file sudah lebih panjang, dipotong.
 */
class RangeSink(val file: File, totalLength: Long?) : Closeable {

    private val raf = RandomAccessFile(file, "rw")
    private val channel = raf.channel

    init {
        if (totalLength != null && raf.length() != totalLength) raf.setLength(totalLength)
    }

    /** Menulis [length] byte dari [buffer] mulai [offset] ke posisi [position] dalam file. */
    fun write(position: Long, buffer: ByteArray, offset: Int, length: Int) {
        val bb = ByteBuffer.wrap(buffer, offset, length)
        var pos = position
        while (bb.hasRemaining()) pos += channel.write(bb, pos)
    }

    /** Memaksa data tertulis ke penyimpanan, dipanggil sebelum mencatat progres sebagai aman. */
    fun flush() = channel.force(false)

    fun length(): Long = raf.length()

    override fun close() {
        try {
            raf.close()
        } catch (_: Exception) {
            // sudah tertutup
        }
    }
}
