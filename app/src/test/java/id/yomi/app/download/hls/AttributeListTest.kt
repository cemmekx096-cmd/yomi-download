// app/src/test/java/id/yomi/app/download/hls/AttributeListTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttributeListTest {

    @Test fun `nilai biasa dan berkutip`() {
        val a = AttributeList.parse("BANDWIDTH=800000,RESOLUTION=1280x720,NAME=\"Jepang\"")
        assertEquals("800000", a["BANDWIDTH"])
        assertEquals("1280x720", a["RESOLUTION"])
        assertEquals("Jepang", a["NAME"])
    }

    @Test fun `koma di dalam kutip tidak memecah nilai`() {
        val a = AttributeList.parse("CODECS=\"avc1.4d401f,mp4a.40.2\",BANDWIDTH=1000")
        assertEquals("avc1.4d401f,mp4a.40.2", a["CODECS"])
        assertEquals("1000", a["BANDWIDTH"])
    }

    @Test fun `kunci dijadikan huruf besar`() {
        assertEquals("AES-128", AttributeList.parse("method=AES-128")["METHOD"])
    }

    @Test fun `kunci ganda memakai yang pertama`() {
        assertEquals("1", AttributeList.parse("A=1,A=2")["A"])
    }

    @Test fun `bagian tanpa tanda sama dengan dilewati`() {
        val a = AttributeList.parse("RUSAK,A=1,JUGARUSAK,B=2")
        assertEquals(mapOf("A" to "1", "B" to "2"), a)
    }

    @Test fun `spasi di sekitar koma dan nilai kosong`() {
        val a = AttributeList.parse("A=1 , B= 2 ,C=")
        assertEquals("1", a["A"])
        assertEquals("2", a["B"])
        assertEquals("", a["C"])
    }

    @Test fun `kutip tidak ditutup memakai sisa teks`() {
        assertEquals("abc,def", AttributeList.parse("URI=\"abc,def")["URI"])
    }

    @Test fun `teks kosong`() {
        assertTrue(AttributeList.parse("").isEmpty())
    }

    @Test fun `URI dengan tanda sama dengan di dalam kutip`() {
        assertEquals("https://x/k?id=5&t=9", AttributeList.parse("URI=\"https://x/k?id=5&t=9\",METHOD=AES-128")["URI"])
    }

    @Test fun `resolusi`() {
        assertEquals(1280 to 720, AttributeList.parseResolution("1280x720"))
        assertEquals(1920 to 1080, AttributeList.parseResolution("1920X1080"))
        assertNull(AttributeList.parseResolution("1280"))
        assertNull(AttributeList.parseResolution("axb"))
        assertNull(AttributeList.parseResolution("0x720"))
        assertNull(AttributeList.parseResolution(null))
    }
}
