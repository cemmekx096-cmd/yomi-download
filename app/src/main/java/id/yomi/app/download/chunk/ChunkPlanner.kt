// app/src/main/java/id/yomi/app/download/chunk/ChunkPlanner.kt
package id.yomi.app.download.chunk

/** Satu potongan rentang byte [start, endInclusive] dalam file, dengan indeks urut dari 0. */
data class ChunkRange(val index: Int, val start: Long, val endInclusive: Long) {
    val length: Long get() = endInclusive - start + 1

    /** Nilai header Range, mis. "bytes=0-999". */
    fun rangeHeader(): String = "bytes=$start-$endInclusive"
}

/**
 * Membagi file menjadi potongan untuk koneksi paralel, dan menghitung sisa kerja saat dilanjutkan.
 * Murni (tanpa jaringan dan Android).
 */
object ChunkPlanner {

    const val DEFAULT_MIN_CHUNK_BYTES = 1L * 1024 * 1024

    /**
     * Membagi [totalBytes] menjadi paling banyak [maxConnections] potongan sama besar (sisa dibagi ke
     * potongan awal), tiap potongan minimal [minChunkBytes] kecuali file memang lebih kecil.
     */
    fun plan(totalBytes: Long, maxConnections: Int, minChunkBytes: Long = DEFAULT_MIN_CHUNK_BYTES): List<ChunkRange> {
        require(totalBytes > 0) { "totalBytes harus > 0, dapat $totalBytes" }
        require(maxConnections >= 1) { "maxConnections harus >= 1, dapat $maxConnections" }
        require(minChunkBytes >= 1) { "minChunkBytes harus >= 1" }
        val byMinSize = ((totalBytes + minChunkBytes - 1) / minChunkBytes).coerceAtLeast(1L)
        val count = minOf(maxConnections.toLong(), byMinSize).toInt()
        val base = totalBytes / count
        val extra = totalBytes % count
        val result = ArrayList<ChunkRange>(count)
        var start = 0L
        for (i in 0 until count) {
            val size = base + if (i < extra) 1 else 0
            result += ChunkRange(i, start, start + size - 1)
            start += size
        }
        return result
    }

    /**
     * Sisa kerja setelah sebagian terunduh. [downloaded] memetakan indeks potongan ke byte yang sudah
     * tertulis dari awal potongan itu. Potongan selesai dibuang; sisanya mulai dari titik lanjut.
     * Jumlah byte di luar rentang dipangkas ke panjang potongan.
     */
    fun remaining(chunks: List<ChunkRange>, downloaded: Map<Int, Long>): List<ChunkRange> =
        chunks.mapNotNull { chunk ->
            val done = (downloaded[chunk.index] ?: 0L).coerceIn(0L, chunk.length)
            if (done >= chunk.length) null else chunk.copy(start = chunk.start + done)
        }

    /** Jumlah byte yang sudah terunduh di semua potongan. */
    fun totalDownloaded(chunks: List<ChunkRange>, downloaded: Map<Int, Long>): Long =
        chunks.sumOf { (downloaded[it.index] ?: 0L).coerceIn(0L, it.length) }
}
