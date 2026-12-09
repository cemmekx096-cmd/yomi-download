// app/src/test/java/id/yomi/app/download/manager/EpisodeKeyTest.kt
package id.yomi.app.download.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeKeyTest {
    @Test fun `kunci sumber dari nama`() {
        assertEquals("kisskh", EpisodeKey.sourceKey("KissKH"))
        assertEquals("anime-sail", EpisodeKey.sourceKey(" Anime Sail "))
    }

    @Test fun `bolak-balik dengan url bergaris miring`() {
        val id = EpisodeKey.compose("kisskh", "100/555")
        assertEquals("kisskh/100/555", id)
        assertEquals("kisskh" to "100/555", EpisodeKey.parse(id))
    }

    @Test fun `bentuk yang tidak cocok ditolak`() {
        assertNull(EpisodeKey.parse("uji-12345"))
        assertNull(EpisodeKey.parse("/abc"))
        assertNull(EpisodeKey.parse("kisskh/"))
        assertNull(EpisodeKey.parse(""))
    }
}
