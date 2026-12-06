// app/src/test/java/id/yomi/app/download/service/NoticeTrackerTest.kt
package id.yomi.app.download.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeTrackerTest {

    private fun notice(id: Long, key: String = "$id:Q:AUDIO") = AttentionNotice(
        taskId = id, kind = AttentionKind.TRACK_QUESTION, key = key, title = "t", text = "x", actions = emptyList(),
    )

    @Test fun `notifikasi baru dikirim sekali saja`() {
        val t = NoticeTracker()
        assertEquals(listOf(1L), t.diff(listOf(notice(1))).toPost.map { it.taskId })
        assertTrue(t.diff(listOf(notice(1))).isEmpty)
        assertTrue(t.diff(listOf(notice(1))).isEmpty)
    }

    @Test fun `kunci berubah mengirim ulang tugas yang sama`() {
        val t = NoticeTracker()
        t.diff(listOf(notice(1)))
        val d = t.diff(listOf(notice(1, "1:Q:SUBTITLE")))
        assertEquals(listOf(1L), d.toPost.map { it.taskId })
        assertTrue(d.toCancel.isEmpty())
    }

    @Test fun `tugas yang tidak lagi butuh perhatian dihapus`() {
        val t = NoticeTracker()
        t.diff(listOf(notice(1), notice(2)))
        val d = t.diff(listOf(notice(2)))
        assertEquals(listOf(1L), d.toCancel)
        assertTrue(d.toPost.isEmpty())
        // sudah dihapus, tidak dihapus dua kali
        assertTrue(t.diff(listOf(notice(2))).isEmpty)
    }

    @Test fun `muncul lagi setelah dihapus dianggap baru`() {
        val t = NoticeTracker()
        t.diff(listOf(notice(1)))
        t.diff(emptyList())
        assertEquals(listOf(1L), t.diff(listOf(notice(1))).toPost.map { it.taskId })
    }

    @Test fun `campuran baru, tetap, dan hilang dalam satu panggilan`() {
        val t = NoticeTracker()
        t.diff(listOf(notice(1), notice(2)))
        val d = t.diff(listOf(notice(2), notice(3)))
        assertEquals(listOf(3L), d.toPost.map { it.taskId })
        assertEquals(listOf(1L), d.toCancel)
    }

    @Test fun `clear melupakan semuanya`() {
        val t = NoticeTracker()
        t.diff(listOf(notice(1)))
        t.clear()
        assertEquals(listOf(1L), t.diff(listOf(notice(1))).toPost.map { it.taskId })
        assertTrue(t.diff(emptyList()).toCancel.isNotEmpty())
    }

    @Test fun `daftar kosong pada awal tidak berbuat apa-apa`() {
        assertTrue(NoticeTracker().diff(emptyList()).isEmpty)
    }
}
