// app/src/test/java/id/yomi/app/player/QualityMenuTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityMenuTest {

    private fun c(label: String, url: String = "https://a.b/$label") = PlayCandidate(label, url, emptyMap())

    private fun labels(list: List<PlayCandidate>) = QualityMenu.build(list).map { it.label }

    private val sample = listOf(
        c("Custom 1080p"), c("Drive 720p"), c("P2p 480p"), c("Drive 1080p"),
        c("Custom 480p"), c("Drive 480p"), c("Custom 720p"),
    )

    @Test fun `daftar datar menurut contoh pengguna`() {
        // Penyedia menurut kemunculan pertama (Custom, Drive, P2p); resolusi naik di dalamnya.
        assertEquals(
            listOf("Custom 480p", "Custom 720p", "Custom 1080p", "Drive 480p", "Drive 720p", "Drive 1080p", "P2p 480p"),
            labels(sample),
        )
    }

    @Test fun `urutan penyedia mengikuti sumber`() {
        val src = listOf(c("P2p 480p"), c("Drive 1080p"), c("Drive 480p"), c("Custom 720p"))
        assertEquals(listOf("P2p 480p", "Drive 480p", "Drive 1080p", "Custom 720p"), labels(src))
    }

    @Test fun `tanpa penyedia hanya resolusi`() {
        val o = QualityMenu.build(listOf(c("1080p"), c("480p"), c("720p")))
        assertEquals(listOf("480p", "720p", "1080p"), o.map { it.label })
        assertNull(o[0].provider)
    }

    @Test fun `label tanpa tinggi dipakai apa adanya dan di belakang`() {
        val o = QualityMenu.build(listOf(c("KissKH"), c("Server 720p")))
        assertEquals(listOf("KissKH", "Server 720p"), o.map { it.label })
        assertEquals("KissKH", o[0].provider)
        assertNull(o[0].height)
        val mixed = QualityMenu.build(listOf(c("Drive"), c("Drive 720p"), c("Drive 480p")))
        assertEquals(listOf("Drive 480p", "Drive 720p", "Drive"), mixed.map { it.label })
    }

    @Test fun `penyedia dan tinggi dibaca dari label`() {
        val o = QualityMenu.build(listOf(c("drive 720P")))[0]
        assertEquals("drive", o.provider)
        assertEquals(720, o.height)
        assertEquals("Drive 720p", o.label)
    }

    @Test fun `baris kembar dan link kosong dibuang`() {
        val o = QualityMenu.build(listOf(c("Drive 720p", "https://x/1"), c("drive 720p", "https://x/2"), c("Drive 480p", " ")))
        assertEquals(1, o.size)
        assertEquals("https://x/1", o[0].candidate.url)
    }

    @Test fun `tanpa simpanan yang tertinggi disarankan seri penyedia pertama`() {
        val o = QualityMenu.build(sample)
        assertEquals("Custom 1080p", QualityMenu.recommend(o, null)!!.label)
    }

    @Test fun `pilihan tersimpan yang persis sama dipakai`() {
        val o = QualityMenu.build(sample)
        assertEquals("Drive 720p", QualityMenu.recommend(o, QualityChoice("drive", 720))!!.label)
    }

    @Test fun `penyedia sama dengan tinggi terdekat`() {
        val o = QualityMenu.build(listOf(c("P2p 480p"), c("Drive 480p"), c("Drive 1080p")))
        // Simpanan Drive 720p: di Drive yang ada 480 (di bawah) dan 1080 (di atas): bawah didahulukan.
        assertEquals("Drive 480p", QualityMenu.recommend(o, QualityChoice("Drive", 720))!!.label)
        // Simpanan P2p 1080p: P2p hanya punya 480p.
        assertEquals("P2p 480p", QualityMenu.recommend(o, QualityChoice("P2p", 1080))!!.label)
    }

    @Test fun `penyedia hilang memakai tinggi yang sama di penyedia lain`() {
        val o = QualityMenu.build(listOf(c("Drive 480p"), c("Custom 720p")))
        assertEquals("Custom 720p", QualityMenu.recommend(o, QualityChoice("P2p", 720))!!.label)
    }

    @Test fun `tinggi sama di penyedia lain didahulukan daripada yang terbaik`() {
        val o = QualityMenu.build(listOf(c("Drive 480p"), c("Custom 720p")))
        assertEquals("Drive 480p", QualityMenu.recommend(o, QualityChoice("P2p", 480))!!.label)
    }

    @Test fun `tidak ada yang cocok memakai yang terbaik`() {
        val o = QualityMenu.build(listOf(c("Drive 480p"), c("Custom 720p")))
        assertEquals("Custom 720p", QualityMenu.recommend(o, QualityChoice("P2p", 1080))!!.label)
        assertNull(QualityMenu.recommend(emptyList(), QualityChoice("P2p", 1080)))
    }

    @Test fun `kodek pilihan bolak-balik`() {
        for (ch in listOf(QualityChoice("Drive", 720), QualityChoice(null, 480), QualityChoice("KissKH", null), QualityChoice(null, null))) {
            assertEquals(ch, QualityChoiceCodec.decode(QualityChoiceCodec.encode(ch)))
        }
        assertNull(QualityChoiceCodec.decode(null))
        assertNull(QualityChoiceCodec.decode("rusak"))
        assertNull(QualityChoiceCodec.decode("abc|Drive"))
    }
}
