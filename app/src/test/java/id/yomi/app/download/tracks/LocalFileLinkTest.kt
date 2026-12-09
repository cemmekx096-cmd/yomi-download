// app/src/test/java/id/yomi/app/download/tracks/LocalFileLinkTest.kt
package id.yomi.app.download.tracks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFileLinkTest {
    @Test fun `mengenali link lokal`() {
        assertTrue(LocalFileLink.isLocal("file:///data/x.srt"))
        assertTrue(LocalFileLink.isLocal("FILE:///data/x.srt"))
        assertFalse(LocalFileLink.isLocal("https://a.b/x.srt"))
        assertFalse(LocalFileLink.isLocal("/data/x.srt"))
    }

    @Test fun `path diambil dari link`() {
        assertEquals("/data/user/0/app/cache/k.srt", LocalFileLink.pathOf("file:///data/user/0/app/cache/k.srt"))
        assertNull(LocalFileLink.pathOf("https://a.b/x.srt"))
        assertNull(LocalFileLink.pathOf("file://"))
    }

    @Test fun `bolak-balik`() {
        assertEquals("/a/b.srt", LocalFileLink.pathOf(LocalFileLink.urlOf("/a/b.srt")))
    }
}
