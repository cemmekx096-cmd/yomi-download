// app/src/test/java/id/yomi/app/download/manager/LiveProgressPhaseTest.kt
package id.yomi.app.download.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveProgressPhaseTest {
    private val live = LiveProgress({ 0L })

    @Test
    fun `tugas biasa tanpa fase`() {
        live.update(1, 10, 100)
        assertNull(live.snapshot(1)!!.phase)
    }

    @Test
    fun `fase muncul di potret dan bisa berganti`() {
        live.setPhase(1, "Audio")
        live.update(1, 10, 100)
        assertEquals("Audio", live.snapshot(1)!!.phase)
        live.setPhase(1, "Video")
        assertEquals("Video", live.snapshot(1)!!.phase)
    }

    @Test
    fun `update tidak menghapus fase`() {
        live.setPhase(1, "Subtitle")
        live.update(1, 5, null)
        live.update(1, 6, null)
        assertEquals("Subtitle", live.snapshot(1)!!.phase)
    }

    @Test
    fun `fase per tugas terpisah dan hilang saat dihapus`() {
        live.setPhase(1, "Audio")
        live.update(2, 1, 2)
        assertNull(live.snapshot(2)!!.phase)
        live.remove(1)
        assertNull(live.snapshot(1))
    }

    @Test
    fun `mengubah fase menaikkan versi`() {
        val before = live.version.value
        live.setPhase(1, "Audio")
        assertEquals(before + 1, live.version.value)
    }
}
