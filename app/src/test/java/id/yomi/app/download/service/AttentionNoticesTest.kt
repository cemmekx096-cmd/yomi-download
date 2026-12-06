// app/src/test/java/id/yomi/app/download/service/AttentionNoticesTest.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttentionNoticesTest {

    @Test fun `hanya tugas yang butuh perhatian yang dapat notifikasi`() {
        val out = AttentionNotices.build(
            listOf(
                info(1, DownloadStatus.RUNNING),
                info(2, DownloadStatus.QUEUED),
                info(3, DownloadStatus.PAUSED, error = "Ruang habis"),
                info(4, DownloadStatus.PAUSED, pending = TrackKind.AUDIO, error = "Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?"),
                info(5, DownloadStatus.FAILED, error = "Server menolak"),
            ),
        )
        assertEquals(listOf(4L, 5L), out.map { it.taskId })
    }

    @Test fun `pertanyaan hanya untuk tugas yang dijeda`() {
        assertTrue(AttentionNotices.build(listOf(info(4, DownloadStatus.RUNNING, pending = TrackKind.AUDIO))).isEmpty())
        assertTrue(AttentionNotices.build(listOf(info(4, DownloadStatus.QUEUED, pending = TrackKind.SUBTITLE))).isEmpty())
    }

    @Test fun `pertanyaan audio punya dua tombol`() {
        val n = AttentionNotices.build(
            listOf(info(4, DownloadStatus.PAUSED, pending = TrackKind.AUDIO, error = "Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?")),
        ).single()
        assertEquals(AttentionKind.TRACK_QUESTION, n.kind)
        assertEquals("Judul - E01", n.title)
        assertEquals("Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?", n.text)
        assertEquals(
            listOf(
                NoticeAction(NoticeActionType.SKIP_TRACK, "Lanjut tanpa audio"),
                NoticeAction(NoticeActionType.RESUME, "Coba lagi"),
            ),
            n.actions,
        )
    }

    @Test fun `subtitle memakai kata subtitle dan teks cadangan`() {
        val n = AttentionNotices.build(listOf(info(4, DownloadStatus.PAUSED, pending = TrackKind.SUBTITLE))).single()
        assertEquals("Subtitle bermasalah. Lanjutkan tanpa subtitle?", n.text)
        assertEquals("Lanjut tanpa subtitle", n.actions.first().label)
    }

    @Test fun `gagal punya satu tombol coba lagi`() {
        val n = AttentionNotices.build(listOf(info(5, DownloadStatus.FAILED, error = "Server menolak"))).single()
        assertEquals(AttentionKind.FAILED, n.kind)
        assertEquals("Server menolak", n.text)
        assertEquals(listOf(NoticeAction(NoticeActionType.RETRY, "Coba lagi")), n.actions)
    }

    @Test fun `gagal tanpa pesan punya teks cadangan`() {
        assertEquals("Gagal tanpa pesan", AttentionNotices.build(listOf(info(5, DownloadStatus.FAILED))).single().text)
    }

    @Test fun `kunci berbeda untuk audio dan subtitle di tugas yang sama`() {
        val a = AttentionNotices.build(listOf(info(4, DownloadStatus.PAUSED, pending = TrackKind.AUDIO))).single()
        val s = AttentionNotices.build(listOf(info(4, DownloadStatus.PAUSED, pending = TrackKind.SUBTITLE))).single()
        assertNotEquals(a.key, s.key)
    }

    @Test fun `id notifikasi stabil, di atas basis, dan tidak sama dengan id layanan`() {
        assertEquals(AttentionNotices.notificationId(5), AttentionNotices.notificationId(5))
        assertNotEquals(AttentionNotices.notificationId(5), AttentionNotices.notificationId(6))
        for (id in listOf(0L, 1L, 99L, 1_048_575L, 1_048_576L, 9_999_999_999L)) {
            val n = AttentionNotices.notificationId(id)
            assertTrue("id $id -> $n", n >= AttentionNotices.ATTENTION_ID_BASE)
            assertNotEquals(AttentionNotices.PROGRESS_NOTIFICATION_ID, n)
        }
    }
}
