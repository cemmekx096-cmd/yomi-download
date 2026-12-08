// app/src/test/java/id/yomi/app/download/service/NoticeCommandRunnerTest.kt
package id.yomi.app.download.service

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeCommandRunnerTest {

    private class FakeTarget(private val skipResult: Boolean = true) : CommandTarget {
        val calls = mutableListOf<String>()
        override suspend fun pauseAll() { calls += "pauseAll" }
        override suspend fun resumeAll() { calls += "resumeAll" }
        override suspend fun resume(id: Long) { calls += "resume:$id" }
        override suspend fun retry(id: Long) { calls += "retry:$id" }
        override suspend fun continueWithoutTrack(id: Long): Boolean {
            calls += "skip:$id"
            return skipResult
        }
    }

    private fun run(command: NoticeCommand, target: FakeTarget = FakeTarget()): CommandOutcome =
        runBlocking { NoticeCommandRunner(target).run(command) }

    @Test fun `jeda semua tidak menyalakan layanan`() {
        val t = FakeTarget()
        val o = run(NoticeCommand.PauseAll, t)
        assertEquals(listOf("pauseAll"), t.calls)
        assertFalse(o.mayStartWork)
    }

    @Test fun `lanjut semua menyalakan layanan`() {
        val t = FakeTarget()
        val o = run(NoticeCommand.ResumeAll, t)
        assertEquals(listOf("resumeAll"), t.calls)
        assertTrue(o.mayStartWork)
    }

    @Test fun `coba lagi memanggil resume atau retry sesuai jenisnya`() {
        val a = FakeTarget()
        assertTrue(run(NoticeCommand.Resume(4), a).mayStartWork)
        assertEquals(listOf("resume:4"), a.calls)
        val b = FakeTarget()
        assertTrue(run(NoticeCommand.Retry(5), b).mayStartWork)
        assertEquals(listOf("retry:5"), b.calls)
    }

    @Test fun `lanjut tanpa track berhasil menyalakan layanan`() {
        val t = FakeTarget(skipResult = true)
        val o = run(NoticeCommand.SkipTrack(9), t)
        assertEquals(listOf("skip:9"), t.calls)
        assertTrue(o.mayStartWork)
        assertTrue(o.message.contains("#9"))
    }

    @Test fun `lanjut tanpa track yang sudah tidak menunggu tidak menyalakan layanan`() {
        val t = FakeTarget(skipResult = false)
        val o = run(NoticeCommand.SkipTrack(9), t)
        assertFalse(o.mayStartWork)
        assertTrue(o.message.contains("diabaikan"))
    }

    @Test fun `tiap perintah hanya memanggil satu hal`() {
        val t = FakeTarget()
        run(NoticeCommand.Resume(1), t)
        run(NoticeCommand.PauseAll, t)
        assertEquals(listOf("resume:1", "pauseAll"), t.calls)
    }
}
