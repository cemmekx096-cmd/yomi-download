// app/src/test/java/id/yomi/app/download/repository/PlanCodecTest.kt
package id.yomi.app.download.repository

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.model.PartStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCodecTest {

    private fun part(id: Long, index: Int, start: Long, end: Long, done: Long = 0, status: PartStatus = PartStatus.PENDING) =
        StoredPart(id, index, start, end, done, status)

    /** 300 byte dibagi tiga potongan sama besar. */
    private fun threeParts(vararg done: Long) = listOf(
        part(10, 0, 0, 99, done.getOrElse(0) { 0 }),
        part(11, 1, 100, 199, done.getOrElse(1) { 0 }),
        part(12, 2, 200, 299, done.getOrElse(2) { 0 }),
    )

    // ------------------------------------------------------------ newParts

    @Test fun `newParts mengurutkan menurut indeks`() {
        val plan = DownloadPlan(300, "v", true, listOf(ChunkRange(1, 100, 199), ChunkRange(0, 0, 99), ChunkRange(2, 200, 299)))
        assertEquals(listOf(0, 1, 2), PlanCodec.newParts(plan).map { it.index })
    }

    @Test fun `newParts kosong untuk rencana tanpa potongan`() {
        assertTrue(PlanCodec.newParts(DownloadPlan(null, null, false, emptyList())).isEmpty())
    }

    // ------------------------------------------------------------ resumeOf

    @Test fun `resume dibentuk dari potongan tersimpan`() {
        val resume = PlanCodec.resumeOf(true, 300, "etag-1", threeParts(100, 40, 0))
        assertNotNull(resume)
        assertEquals(300L, resume!!.totalBytes)
        assertEquals("etag-1", resume.validator)
        assertEquals(listOf(0L, 100L, 200L), resume.chunks.map { it.start })
        assertEquals(mapOf(0 to 100L, 1 to 40L, 2 to 0L), resume.doneByChunk)
    }

    @Test fun `urutan masukan tidak berpengaruh`() {
        val resume = PlanCodec.resumeOf(true, 300, null, threeParts().reversed())
        assertEquals(listOf(0, 1, 2), resume!!.chunks.map { it.index })
    }

    @Test fun `tanpa dukungan resume hasilnya null`() {
        assertNull(PlanCodec.resumeOf(false, 300, "v", threeParts(10, 10, 10)))
    }

    @Test fun `ukuran tidak diketahui atau nol hasilnya null`() {
        assertNull(PlanCodec.resumeOf(true, null, "v", threeParts()))
        assertNull(PlanCodec.resumeOf(true, 0, "v", threeParts()))
    }

    @Test fun `tanpa potongan hasilnya null`() {
        assertNull(PlanCodec.resumeOf(true, 300, "v", emptyList()))
    }

    @Test fun `celah di antara potongan hasilnya null`() {
        val gap = listOf(part(1, 0, 0, 99), part(2, 1, 150, 299))
        assertNull(PlanCodec.resumeOf(true, 300, "v", gap))
    }

    @Test fun `potongan tidak mulai dari nol atau tidak sampai akhir hasilnya null`() {
        assertNull(PlanCodec.resumeOf(true, 300, "v", listOf(part(1, 0, 10, 299))))
        assertNull(PlanCodec.resumeOf(true, 300, "v", listOf(part(1, 0, 0, 250))))
    }

    @Test fun `byte melebihi panjang potongan dipangkas`() {
        val resume = PlanCodec.resumeOf(true, 300, "v", threeParts(500, -5, 0))
        assertEquals(mapOf(0 to 100L, 1 to 0L, 2 to 0L), resume!!.doneByChunk)
    }

    // ------------------------------------------------------------ progressChanges

    @Test fun `hanya baris yang berubah ditulis`() {
        val parts = threeParts(100, 0, 0).let { list ->
            listOf(list[0].copy(status = PartStatus.DONE), list[1], list[2])
        }
        val changes = PlanCodec.progressChanges(parts, mapOf(0 to 100L, 1 to 30L, 2 to 0L))
        assertEquals(listOf(PartUpdate(11, 30, PartStatus.PENDING)), changes)
    }

    @Test fun `potongan penuh menjadi DONE`() {
        val changes = PlanCodec.progressChanges(threeParts(), mapOf(0 to 100L))
        assertEquals(listOf(PartUpdate(10, 100, PartStatus.DONE)), changes)
    }

    @Test fun `byte dipangkas ke panjang potongan`() {
        val changes = PlanCodec.progressChanges(threeParts(), mapOf(1 to 9_999L, 2 to -1L))
        assertEquals(listOf(PartUpdate(11, 100, PartStatus.DONE)), changes)
    }

    @Test fun `indeks tidak dikenal diabaikan`() {
        assertTrue(PlanCodec.progressChanges(threeParts(), mapOf(7 to 50L)).isEmpty())
    }

    @Test fun `potongan yang tidak dilaporkan dibiarkan`() {
        val changes = PlanCodec.progressChanges(threeParts(20, 20, 20), mapOf(1 to 60L))
        assertEquals(listOf(PartUpdate(11, 60, PartStatus.PENDING)), changes)
    }

    @Test fun `status RUNNING lama dikoreksi walau byte sama`() {
        val parts = listOf(part(1, 0, 0, 99, 40, PartStatus.RUNNING))
        val changes = PlanCodec.progressChanges(parts, mapOf(0 to 40L))
        assertEquals(listOf(PartUpdate(1, 40, PartStatus.PENDING)), changes)
    }

    @Test fun `hasil simpan lalu muat konsisten`() {
        val saved = threeParts().map { p ->
            val update = PlanCodec.progressChanges(listOf(p), mapOf(p.index to 100L - p.index * 40L)).single()
            p.copy(bytesDone = update.bytesDone, status = update.status)
        }
        val resume = PlanCodec.resumeOf(true, 300, "v", saved)
        assertEquals(mapOf(0 to 100L, 1 to 60L, 2 to 20L), resume!!.doneByChunk)
    }
}
