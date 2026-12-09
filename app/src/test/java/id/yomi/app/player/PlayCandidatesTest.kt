// app/src/test/java/id/yomi/app/player/PlayCandidatesTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayCandidatesTest {

    private fun c(q: String, url: String = "https://a.b/$q") = PlayCandidate(q, url, emptyMap())

    @Test fun `tinggi dari label`() {
        assertEquals(1080, QualityLabel.heightOf("1080p"))
        assertEquals(720, QualityLabel.heightOf("HD 720P"))
        assertEquals(480, QualityLabel.heightOf("480 p"))
        assertNull(QualityLabel.heightOf("KissKH"))
        assertNull(QualityLabel.heightOf("Auto"))
        assertNull(QualityLabel.heightOf("x264"))
    }

    @Test fun `tanpa preferensi yang tertinggi dulu`() {
        val r = PlayPicker.order(listOf(c("480p"), c("1080p"), c("720p")))
        assertEquals(listOf("1080p", "720p", "480p"), r.map { it.quality })
    }

    @Test fun `dengan preferensi terdekat di bawah dulu lalu yang lebih tinggi`() {
        val r = PlayPicker.order(listOf(c("360p"), c("1080p"), c("720p"), c("480p")), preferredHeight = 600)
        assertEquals(listOf("480p", "360p", "720p", "1080p"), r.map { it.quality })
    }

    @Test fun `tinggi yang persis sama didahulukan`() {
        val r = PlayPicker.order(listOf(c("480p"), c("720p"), c("1080p")), preferredHeight = 720)
        assertEquals(listOf("720p", "480p", "1080p"), r.map { it.quality })
    }

    @Test fun `tinggi tidak diketahui paling belakang dan urutan asli dijaga`() {
        val r = PlayPicker.order(listOf(c("KissKH"), c("720p"), c("Server2")))
        assertEquals(listOf("720p", "KissKH", "Server2"), r.map { it.quality })
    }

    @Test fun `link kosong dibuang`() {
        assertEquals(listOf("720p"), PlayPicker.order(listOf(c("1080p", "  "), c("720p"))).map { it.quality })
        assertNull(PlayPicker.pick(emptyList()))
    }

    @Test fun `pick memberi pilihan pertama`() {
        assertEquals("720p", PlayPicker.pick(listOf(c("480p"), c("720p")))!!.quality)
    }

    @Test fun `header digabung tanpa membedakan huruf besar kecil`() {
        val r = HeaderMerge.merge(
            mapOf("Referer" to "a", "User-Agent" to "ua"),
            mapOf("referer" to "b", "X-Token" to "t"),
        )
        assertEquals(mapOf("User-Agent" to "ua", "referer" to "b", "X-Token" to "t"), r)
    }

    @Test fun `header kosong`() {
        assertEquals(mapOf("A" to "1"), HeaderMerge.merge(mapOf("A" to "1"), emptyMap()))
        assertEquals(mapOf("A" to "1"), HeaderMerge.merge(emptyMap(), mapOf("A" to "1")))
    }

    @Test fun `pembaruan link memilih label yang sama persis`() {
        val list = listOf(c("1080p"), c("720p"), c("480p"))
        assertEquals("480p", PlayPicker.pickQuality(list, "480P")!!.quality)
    }

    @Test fun `pembaruan link mendahulukan label persis walau tinggi sama`() {
        val list = listOf(c("Server2 720p"), c("720p"))
        assertEquals("720p", PlayPicker.pickQuality(list, "720p")!!.quality)
    }

    @Test fun `pembaruan link tanpa label sama memilih tinggi terdekat`() {
        val list = listOf(c("1080p"), c("480p"))
        assertEquals("480p", PlayPicker.pickQuality(list, "720p")!!.quality)
        assertEquals("1080p", PlayPicker.pickQuality(listOf(c("1080p"), c("1440p")), "720p")!!.quality)
    }

    @Test fun `pembaruan link tanpa preferensi atau label tanpa tinggi`() {
        val list = listOf(c("480p"), c("720p"))
        assertEquals("720p", PlayPicker.pickQuality(list, null)!!.quality)
        assertEquals("720p", PlayPicker.pickQuality(list, "")!!.quality)
        assertEquals("720p", PlayPicker.pickQuality(list, "KissKH")!!.quality)
        assertEquals(null, PlayPicker.pickQuality(emptyList(), "720p"))
    }
}
