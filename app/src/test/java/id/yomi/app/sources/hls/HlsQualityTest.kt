// app/src/test/java/id/yomi/app/sources/hls/HlsQualityTest.kt
package id.yomi.app.sources.hls

import org.junit.Assert.assertEquals
import org.junit.Test

class HlsQualityTest {
    private fun v(h: Int = 0, bw: Long = 0, name: String? = null, url: String = "u") =
        HlsVariant(url = url, bandwidth = bw, height = h, name = name)

    @Test fun labelPrefersHeight() {
        assertEquals("1080p", HlsQuality.label(v(h = 1080, name = "X", bw = 5)))
    }

    @Test fun labelFallsBackToNameThenBandwidthThenGeneric() {
        assertEquals("Rendah", HlsQuality.label(v(name = "Rendah", bw = 800000)))
        assertEquals("800 kbps", HlsQuality.label(v(bw = 800000)))
        assertEquals("Video", HlsQuality.label(v()))
    }

    @Test fun blankNameIsSkipped() {
        assertEquals("500 kbps", HlsQuality.label(v(name = "  ", bw = 500000)))
    }

    @Test fun sortsByHeightThenBandwidth() {
        val list = listOf(v(h = 360, url = "a"), v(h = 1080, bw = 1, url = "b"), v(h = 1080, bw = 9, url = "c"), v(h = 720, url = "d"))
        assertEquals(listOf("c", "b", "d", "a"), HlsQuality.sortedBestFirst(list).map { it.url })
    }

    @Test fun sortKeepsOriginalOrderForTies() {
        val list = listOf(v(url = "x"), v(url = "y"), v(url = "z"))
        assertEquals(listOf("x", "y", "z"), HlsQuality.sortedBestFirst(list).map { it.url })
    }

    @Test fun unknownHeightGoesLast() {
        val list = listOf(v(bw = 9_000_000, url = "nohd"), v(h = 240, url = "sd"))
        assertEquals(listOf("sd", "nohd"), HlsQuality.sortedBestFirst(list).map { it.url })
    }
}
