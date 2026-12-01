// app/src/test/java/id/yomi/app/download/select/VariantSelectorTest.kt
package id.yomi.app.download.select

import id.yomi.app.contract.StreamKind
import id.yomi.app.contract.VideoVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VariantSelectorTest {

    private fun v(id: String, height: Int?, provider: String?) = VideoVariant(
        id = id, label = "${height}p", height = height, bitrateBps = null,
        url = "https://x/$id", kind = StreamKind.PROGRESSIVE, providerId = provider,
    )

    private val a720 = v("a720", 720, "doodstream")
    private val a1080 = v("a1080", 1080, "doodstream")
    private val b360 = v("b360", 360, "drive")
    private val b1080 = v("b1080", 1080, "drive")
    private val c480 = v("c480", 480, "rumble")
    private val none = v("n720", 720, null)

    private fun ids(list: List<VideoVariant>) = list.map { it.id }

    @Test fun `penyedia didahulukan lalu resolusi`() {
        val out = VariantSelector.order(
            listOf(b1080, a720, a1080, c480), 1080, listOf("doodstream", "drive", "rumble"),
        )
        assertEquals(listOf("a1080", "a720", "b1080", "c480"), ids(out))
    }

    @Test fun `resolusi di bawah target didahulukan dari yang di atas`() {
        val out = VariantSelector.order(listOf(a1080, a720), 900, listOf("doodstream"))
        assertEquals(listOf("a720", "a1080"), ids(out))
    }

    @Test fun `target 720 memilih persis lalu naik lalu`() {
        val x = listOf(v("p1080", 1080, "p"), v("p480", 480, "p"), v("p720", 720, "p"), v("p1440", 1440, "p"))
        assertEquals(listOf("p720", "p480", "p1080", "p1440"), ids(VariantSelector.order(x, 720, listOf("p"))))
    }

    @Test fun `tanpa target tertinggi dulu`() {
        val out = VariantSelector.order(listOf(a720, a1080), null, listOf("doodstream"))
        assertEquals(listOf("a1080", "a720"), ids(out))
    }

    @Test fun `penyedia tidak terdaftar atau tanpa id di belakang`() {
        val out = VariantSelector.order(listOf(none, c480, b360), 720, listOf("drive"))
        assertEquals(listOf("b360", "n720", "c480"), ids(out))
    }

    @Test fun `resolusi dulu bila diminta`() {
        val out = VariantSelector.order(
            listOf(a720, b1080, c480), 1080, listOf("doodstream", "drive", "rumble"), SelectionPriority.RESOLUTION_FIRST,
        )
        assertEquals("b1080", out.first().id)
    }

    @Test fun `tinggi tidak diketahui paling belakang dalam penyedia`() {
        val unknown = v("a?", null, "doodstream")
        val out = VariantSelector.order(listOf(unknown, a720), 720, listOf("doodstream"))
        assertEquals(listOf("a720", "a?"), ids(out))
    }

    @Test fun `urutan asli dipertahankan bila sama`() {
        val one = v("one", 720, "x")
        val two = v("two", 720, "x")
        assertEquals(listOf("one", "two"), ids(VariantSelector.order(listOf(one, two), 720, emptyList())))
        assertEquals(listOf("two", "one"), ids(VariantSelector.order(listOf(two, one), 720, emptyList())))
    }

    @Test fun `huruf besar kecil id penyedia diabaikan`() {
        val out = VariantSelector.order(listOf(b360, a720), 720, listOf("DoodStream"))
        assertEquals("a720", out.first().id)
    }

    @Test fun `daftar kosong`() {
        assertEquals(emptyList<VideoVariant>(), VariantSelector.order(emptyList(), 720, listOf("a")))
        assertNull(VariantSelector.pick(emptyList(), 720, emptyList()))
    }

    @Test fun `pick memilih yang pertama`() {
        assertEquals("a720", VariantSelector.pick(listOf(a1080, a720), 720, listOf("doodstream"))?.id)
    }
}
