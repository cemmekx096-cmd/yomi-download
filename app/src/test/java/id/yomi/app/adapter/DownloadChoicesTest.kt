// app/src/test/java/id/yomi/app/adapter/DownloadChoicesTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.QualityPreference
import id.yomi.app.contract.StreamKind
import id.yomi.app.player.PlayCandidate
import id.yomi.app.player.QualityOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadChoicesTest {

    private fun opt(provider: String?, height: Int?, url: String = "https://a.b/v.mp4") =
        QualityOption(provider, height, "${provider ?: ""} ${height ?: ""}".trim(), PlayCandidate("$provider ${height}p", url, emptyMap()))

    @Test fun `id varian memuat penyedia huruf kecil dan tinggi`() {
        assertEquals("drive|720", DownloadChoices.variantId(opt("Drive", 720)))
        assertEquals("|1080", DownloadChoices.variantId(opt(null, 1080)))
        assertEquals("drive|-", DownloadChoices.variantId(opt("Drive", null)))
    }

    @Test fun `id varian bisa dibaca kembali`() {
        val c = DownloadChoices.choiceOf("drive|720")!!
        assertEquals("drive", c.provider); assertEquals(720, c.height)
        assertNull(DownloadChoices.choiceOf("|-")!!.provider)
        assertNull(DownloadChoices.choiceOf("|-")!!.height)
        assertNull(DownloadChoices.choiceOf("rusak"))
        assertNull(DownloadChoices.choiceOf("a|bukan-angka"))
    }

    @Test fun `varian kontrak membawa jenis aliran dan penyedia`() {
        val v = DownloadChoices.variant(opt("Drive", 720, "https://a.b/master.m3u8"))
        assertEquals(StreamKind.HLS, v.kind)
        assertEquals("drive", v.providerId)
        assertEquals("Drive", v.providerName)
        assertEquals(720, v.height)
        assertEquals(StreamKind.PROGRESSIVE, DownloadChoices.variant(opt("Drive", 480)).kind)
    }

    @Test fun `tanpa pilihan diambil yang tertinggi`() {
        val options = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Drive", 720))
        assertEquals(1080, DownloadChoices.pick(options, null)!!.height)
    }

    @Test fun `pilihan yang cocok persis dipakai`() {
        val options = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Rumble", 720))
        assertEquals("Rumble", DownloadChoices.pick(options, "rumble|720")!!.provider)
    }

    @Test fun `bila episode lain tak punya persis itu, dipilih yang terdekat di penyedia sama`() {
        val options = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Rumble", 720))
        assertEquals(480, DownloadChoices.pick(options, "drive|720")!!.height)
    }

    @Test fun `penyedia tak ada jatuh ke tinggi sama lalu terbaik`() {
        val options = listOf(opt("Drive", 480), opt("Rumble", 720))
        assertEquals("Rumble", DownloadChoices.pick(options, "lain|720")!!.provider)
        assertEquals(720, DownloadChoices.pick(options, "lain|1080")!!.height)
    }

    @Test fun `daftar kosong tidak punya pilihan`() {
        assertNull(DownloadChoices.pick(emptyList(), "drive|720"))
        assertNull(DownloadChoices.pick(emptyList(), null))
    }

    @Test fun `ringkasan hasil`() {
        assertEquals("1 episode ditambahkan ke antrean.", DownloadChoices.summary(1, emptyList()))
        assertEquals("3 episode ditambahkan ke antrean.", DownloadChoices.summary(3, emptyList()))
        assertEquals("Semua gagal ditambahkan: x", DownloadChoices.summary(0, listOf("x", "y")))
        assertEquals("2 ditambahkan, 1 gagal: x", DownloadChoices.summary(2, listOf("x")))
    }

    private val H = QualityPreference.HIGHEST
    private val L = QualityPreference.LOWEST

    @Test fun `otomatis tanpa preferensi memilih tertinggi`() {
        val o = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Drive", 720))
        assertEquals(1080, DownloadChoices.pickAuto(o, null, emptyList(), H)!!.height)
        assertEquals(1080, DownloadChoices.pickAuto(o, null, emptyList(), QualityPreference.AUTO)!!.height)
        assertEquals(1080, DownloadChoices.pickAuto(o, null, emptyList(), QualityPreference.LAST_USED)!!.height)
    }

    @Test fun `otomatis terendah memilih resolusi paling kecil`() {
        val o = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Drive", 720))
        assertEquals(480, DownloadChoices.pickAuto(o, null, emptyList(), L)!!.height)
    }

    @Test fun `resolusi tujuan menimpa kualitas bawaan`() {
        val o = listOf(opt("Drive", 480), opt("Drive", 1080), opt("Drive", 720))
        assertEquals(720, DownloadChoices.pickAuto(o, 720, emptyList(), L)!!.height)
        assertEquals(720, DownloadChoices.pickAuto(o, 720, emptyList(), H)!!.height)
    }

    @Test fun `resolusi tujuan tak ada memakai yang terdekat di bawahnya`() {
        val o = listOf(opt("Drive", 480), opt("Drive", 1080))
        assertEquals(480, DownloadChoices.pickAuto(o, 720, emptyList(), H)!!.height)
    }

    @Test fun `penyedia pilihan didahulukan`() {
        val o = listOf(opt("Drive", 1080), opt("Rumble", 720))
        assertEquals("Rumble", DownloadChoices.pickAuto(o, null, listOf("rumble", "drive"), H)!!.provider)
    }

    @Test fun `otomatis tanpa pilihan memberi null`() {
        assertNull(DownloadChoices.pickAuto(emptyList(), 720, emptyList(), H))
    }

    @Test fun `resolusi tujuan nol dianggap tidak diisi`() {
        val o = listOf(opt("Drive", 480), opt("Drive", 1080))
        assertEquals(1080, DownloadChoices.pickAuto(o, 0, emptyList(), H)!!.height)
        assertEquals(480, DownloadChoices.pickAuto(o, 0, emptyList(), L)!!.height)
    }
}
