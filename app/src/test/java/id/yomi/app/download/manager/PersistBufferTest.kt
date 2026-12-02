// app/src/test/java/id/yomi/app/download/manager/PersistBufferTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.http.DownloadPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersistBufferTest {

    private fun plan(total: Long = 100) = DownloadPlan(total, "v", true, listOf(ChunkRange(0, 0, total - 1)))

    @Test fun `kosong di awal`() {
        assertTrue(PersistBuffer().take().isEmpty)
    }

    @Test fun `hanya yang terbaru disimpan`() {
        val b = PersistBuffer()
        b.progress(10, mapOf(0 to 10))
        b.progress(30, mapOf(0 to 30))
        val s = b.take()
        assertEquals(30L, s.progress!!.total)
        assertNull(s.plan)
    }

    @Test fun `take mengosongkan buffer`() {
        val b = PersistBuffer()
        b.plan(plan())
        b.progress(5, mapOf(0 to 5))
        b.take()
        assertTrue(b.take().isEmpty)
    }

    @Test fun `rencana baru membuang progres lama`() {
        val b = PersistBuffer()
        b.progress(50, mapOf(0 to 50))
        b.plan(plan(200))
        val s = b.take()
        assertEquals(200L, s.plan!!.totalBytes)
        assertNull(s.progress)
    }

    @Test fun `progres setelah rencana ikut terambil`() {
        val b = PersistBuffer()
        b.plan(plan())
        b.progress(7, mapOf(0 to 7))
        val s = b.take()
        assertEquals(100L, s.plan!!.totalBytes)
        assertEquals(7L, s.progress!!.total)
    }
}
