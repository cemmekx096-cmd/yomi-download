// app/src/test/java/id/yomi/app/download/chunk/ChunkPlannerTest.kt
package id.yomi.app.download.chunk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkPlannerTest {

    private val mb = 1024L * 1024

    private fun assertContiguous(chunks: List<ChunkRange>, total: Long) {
        assertEquals(0L, chunks.first().start)
        assertEquals(total - 1, chunks.last().endInclusive)
        chunks.zipWithNext().forEach { (a, b) -> assertEquals(a.endInclusive + 1, b.start) }
        assertEquals(total, chunks.sumOf { it.length })
        chunks.forEachIndexed { i, c -> assertEquals(i, c.index) }
    }

    @Test fun `file besar dibagi rata`() {
        val chunks = ChunkPlanner.plan(100 * mb, 4)
        assertEquals(4, chunks.size)
        assertContiguous(chunks, 100 * mb)
        assertTrue(chunks.all { it.length == 25 * mb })
    }

    @Test fun `sisa dibagi ke potongan awal`() {
        val chunks = ChunkPlanner.plan(10, 3, minChunkBytes = 1)
        assertEquals(listOf(4L, 3L, 3L), chunks.map { it.length })
        assertContiguous(chunks, 10)
    }

    @Test fun `file kecil memakai sedikit potongan`() {
        assertEquals(1, ChunkPlanner.plan(500_000, 8).size)
        assertEquals(2, ChunkPlanner.plan(2 * mb, 8).size)
        assertEquals(3, ChunkPlanner.plan(2 * mb + 1, 8).size)
    }

    @Test fun `jumlah dibatasi koneksi`() {
        assertEquals(4, ChunkPlanner.plan(1000 * mb, 4).size)
        assertEquals(1, ChunkPlanner.plan(1000 * mb, 1).size)
    }

    @Test fun `satu byte`() {
        val chunks = ChunkPlanner.plan(1, 8)
        assertEquals(1, chunks.size)
        assertEquals(0L, chunks[0].start)
        assertEquals(0L, chunks[0].endInclusive)
    }

    @Test fun `header range`() {
        assertEquals("bytes=0-999", ChunkRange(0, 0, 999).rangeHeader())
        assertEquals(1000L, ChunkRange(0, 0, 999).length)
    }

    @Test fun `sisa kerja saat lanjut`() {
        val chunks = ChunkPlanner.plan(10, 2, minChunkBytes = 1) // 0-4, 5-9
        val left = ChunkPlanner.remaining(chunks, mapOf(0 to 2L, 1 to 5L))
        assertEquals(1, left.size)
        assertEquals(ChunkRange(0, 2, 4), left[0])
    }

    @Test fun `tanpa data semua tersisa`() {
        val chunks = ChunkPlanner.plan(10, 2, minChunkBytes = 1)
        assertEquals(chunks, ChunkPlanner.remaining(chunks, emptyMap()))
    }

    @Test fun `byte di luar rentang dipangkas`() {
        val chunks = ChunkPlanner.plan(10, 2, minChunkBytes = 1)
        assertEquals(emptyList<ChunkRange>(), ChunkPlanner.remaining(chunks, mapOf(0 to 999L, 1 to 999L)))
        assertEquals(chunks, ChunkPlanner.remaining(chunks, mapOf(0 to -5L)))
        assertEquals(10L, ChunkPlanner.totalDownloaded(chunks, mapOf(0 to 999L, 1 to 999L)))
    }

    @Test fun `total terunduh`() {
        val chunks = ChunkPlanner.plan(10, 2, minChunkBytes = 1)
        assertEquals(5L, ChunkPlanner.totalDownloaded(chunks, mapOf(0 to 2L, 1 to 3L)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `total nol ditolak`() { ChunkPlanner.plan(0, 4) }

    @Test(expected = IllegalArgumentException::class)
    fun `koneksi nol ditolak`() { ChunkPlanner.plan(100, 0) }
}
