// app/src/test/java/id/yomi/app/download/model/DownloadEnumsTest.kt
package id.yomi.app.download.model

import id.yomi.app.download.model.DownloadStatus.CANCELED
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.FAILED
import id.yomi.app.download.model.DownloadStatus.MERGING
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.QUEUED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadEnumsTest {

    private fun assertAllowed(from: DownloadStatus, vararg to: DownloadStatus) {
        to.forEach { assertTrue("$from -> $it seharusnya sah", from.canTransitionTo(it)) }
    }

    private fun assertDenied(from: DownloadStatus, vararg to: DownloadStatus) {
        to.forEach { assertFalse("$from -> $it seharusnya tidak sah", from.canTransitionTo(it)) }
    }

    // ------------------------------------------------------------ DownloadStatus

    @Test
    fun `jalur utama sesuai diagram blueprint`() {
        assertAllowed(QUEUED, RUNNING)
        assertAllowed(RUNNING, COMPLETED, PAUSED, FAILED, MERGING)
        assertAllowed(MERGING, COMPLETED)
        assertAllowed(PAUSED, QUEUED)
        assertAllowed(FAILED, QUEUED)
        assertAllowed(QUEUED, CANCELED)
    }

    @Test
    fun `pemulihan saat app dibuka ulang mengembalikan ke antrean`() {
        assertAllowed(RUNNING, QUEUED)
        assertAllowed(MERGING, QUEUED)
    }

    @Test
    fun `resume harus lewat antrean bukan langsung berjalan`() {
        assertDenied(PAUSED, RUNNING)
        assertDenied(FAILED, RUNNING)
    }

    @Test
    fun `lompatan yang tidak masuk akal ditolak`() {
        assertDenied(QUEUED, COMPLETED, MERGING, FAILED)
        assertDenied(MERGING, PAUSED)
        assertDenied(PAUSED, COMPLETED, MERGING, FAILED)
    }

    @Test
    fun `status akhir tidak bisa pindah ke mana pun`() {
        DownloadStatus.values().forEach {
            assertDenied(COMPLETED, it)
            assertDenied(CANCELED, it)
        }
    }

    @Test
    fun `pindah ke status yang sama tidak sah`() {
        DownloadStatus.values().forEach { assertDenied(it, it) }
    }

    @Test
    fun `batal bisa dari semua status yang belum akhir`() {
        DownloadStatus.values().filter { !it.isTerminal }.forEach { assertAllowed(it, CANCELED) }
    }

    @Test
    fun `isTerminal hanya COMPLETED dan CANCELED`() {
        assertEquals(setOf(COMPLETED, CANCELED), DownloadStatus.values().filter { it.isTerminal }.toSet())
    }

    @Test
    fun `isTerminal konsisten dengan tidak adanya perpindahan keluar`() {
        DownloadStatus.values().forEach { from ->
            val hasExit = DownloadStatus.values().any { from.canTransitionTo(it) }
            assertEquals("konsistensi untuk $from", !from.isTerminal, hasExit)
        }
    }

    @Test
    fun `isActive hanya RUNNING dan MERGING`() {
        assertEquals(setOf(RUNNING, MERGING), DownloadStatus.values().filter { it.isActive }.toSet())
    }

    @Test
    fun `nama konstanta status tidak berubah karena disimpan di database`() {
        assertEquals(
            listOf("QUEUED", "RUNNING", "MERGING", "PAUSED", "COMPLETED", "FAILED", "CANCELED"),
            DownloadStatus.values().map { it.name },
        )
    }

    // ------------------------------------------------------------ PartStatus, TrackKind, DownloadType

    @Test
    fun `PartStatus isDone hanya untuk DONE`() {
        assertEquals(listOf(PartStatus.DONE), PartStatus.values().filter { it.isDone })
    }

    @Test
    fun `nama konstanta part dan track tidak berubah`() {
        assertEquals(listOf("PENDING", "RUNNING", "DONE", "FAILED"), PartStatus.values().map { it.name })
        assertEquals(listOf("VIDEO", "AUDIO", "SUBTITLE"), TrackKind.values().map { it.name })
    }

    @Test
    fun `DownloadType isHls dan nama konstanta`() {
        assertEquals(
            setOf(DownloadType.HLS_MASTER, DownloadType.HLS_MEDIA),
            DownloadType.values().filter { it.isHls }.toSet(),
        )
        assertEquals(
            listOf("HLS_MASTER", "HLS_MEDIA", "HTTP_RANGE", "HTTP_SINGLE"),
            DownloadType.values().map { it.name },
        )
    }
}
