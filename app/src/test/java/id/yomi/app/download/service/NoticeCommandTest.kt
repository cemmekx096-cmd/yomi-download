// app/src/test/java/id/yomi/app/download/service/NoticeCommandTest.kt
package id.yomi.app.download.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticeCommandTest {

    private val all = listOf(
        NoticeCommand.PauseAll,
        NoticeCommand.ResumeAll,
        NoticeCommand.Resume(7),
        NoticeCommand.Retry(7),
        NoticeCommand.SkipTrack(7),
    )

    @Test fun `setiap perintah bisa dikodekan lalu dibaca kembali`() {
        for (c in all) {
            assertEquals("$c", c, NoticeCommands.decode(NoticeCommands.actionOf(c), NoticeCommands.taskIdOf(c)))
        }
    }

    @Test fun `aksi tiap perintah berbeda`() {
        assertEquals(all.size, all.map { NoticeCommands.actionOf(it) }.toSet().size)
    }

    @Test fun `perintah global tidak membawa id tugas`() {
        assertEquals(NoticeCommands.NO_TASK, NoticeCommands.taskIdOf(NoticeCommand.PauseAll))
        assertEquals(NoticeCommands.NO_TASK, NoticeCommands.taskIdOf(NoticeCommand.ResumeAll))
    }

    @Test fun `perintah global mengabaikan id yang ikut terkirim`() {
        assertEquals(NoticeCommand.PauseAll, NoticeCommands.decode(NoticeCommands.ACTION_PAUSE_ALL, 99))
        assertEquals(NoticeCommand.ResumeAll, NoticeCommands.decode(NoticeCommands.ACTION_RESUME_ALL, -1))
    }

    @Test fun `aksi tidak dikenal atau kosong menjadi null`() {
        assertNull(NoticeCommands.decode("lain", 1))
        assertNull(NoticeCommands.decode(null, 1))
        assertNull(NoticeCommands.decode("", 1))
    }

    @Test fun `perintah per tugas tanpa id sah ditolak`() {
        assertNull(NoticeCommands.decode(NoticeCommands.ACTION_RESUME, NoticeCommands.NO_TASK))
        assertNull(NoticeCommands.decode(NoticeCommands.ACTION_RETRY, -5))
        assertNull(NoticeCommands.decode(NoticeCommands.ACTION_SKIP_TRACK, -1))
    }

    @Test fun `id nol adalah id sah`() {
        assertEquals(NoticeCommand.Resume(0), NoticeCommands.decode(NoticeCommands.ACTION_RESUME, 0))
    }

    @Test fun `tombol notifikasi menjadi perintah yang tepat`() {
        assertEquals(NoticeCommand.SkipTrack(3), NoticeCommands.from(NoticeActionType.SKIP_TRACK, 3))
        assertEquals(NoticeCommand.Resume(3), NoticeCommands.from(NoticeActionType.RESUME, 3))
        assertEquals(NoticeCommand.Retry(3), NoticeCommands.from(NoticeActionType.RETRY, 3))
    }

    @Test fun `kode permintaan berbeda untuk id berbeda dan aksi berbeda`() {
        val codes = listOf(
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(1)),
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(2)),
            NoticeCommands.requestCode(NoticeCommand.Resume(1)),
            NoticeCommands.requestCode(NoticeCommand.Retry(1)),
            NoticeCommands.requestCode(NoticeCommand.PauseAll),
            NoticeCommands.requestCode(NoticeCommand.ResumeAll),
        )
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test fun `kode permintaan stabil untuk perintah yang sama`() {
        assertEquals(
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(5)),
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(5)),
        )
        assertNotEquals(
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(5)),
            NoticeCommands.requestCode(NoticeCommand.SkipTrack(6)),
        )
    }
}
