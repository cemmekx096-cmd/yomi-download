// app/src/test/java/id/yomi/app/sources/SourceSelectionTest.kt
package id.yomi.app.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceSelectionTest {
    private val all = listOf("kisskh", "otakudesu", "anichin")

    @Test fun requestedWinsWhenUsable() {
        assertEquals("otakudesu", SourceSelection.pick("otakudesu", all, lastUsed = "anichin"))
    }

    @Test fun disabledRequestedFallsToLastUsed() {
        assertEquals("anichin", SourceSelection.pick("otakudesu", all, disabled = setOf("otakudesu"), lastUsed = "anichin"))
    }

    @Test fun unknownRequestedFallsToLastUsedThenFirst() {
        assertEquals("anichin", SourceSelection.pick("zzz", all, lastUsed = "anichin"))
        assertEquals("kisskh", SourceSelection.pick("zzz", all, lastUsed = "tidak-ada"))
        assertEquals("kisskh", SourceSelection.pick(null, all))
    }

    @Test fun firstUsableSkipsDisabled() {
        assertEquals("otakudesu", SourceSelection.pick(null, all, disabled = setOf("kisskh")))
    }

    @Test fun nothingUsableReturnsNull() {
        assertNull(SourceSelection.pick(null, all, disabled = all.toSet()))
        assertNull(SourceSelection.pick("kisskh", emptyList()))
    }

    @Test fun hostOfParsesCommonShapes() {
        assertEquals("kisskh.do", SourceSelection.hostOf("https://kisskh.do/api/x?a=1"))
        assertEquals("a.b.com", SourceSelection.hostOf("http://A.B.com:8080/p"))
        assertEquals("host.com", SourceSelection.hostOf("https://user:pw@host.com/p"))
        assertEquals("host.com", SourceSelection.hostOf("https://host.com?x=1"))
        assertEquals("host.com", SourceSelection.hostOf("https://host.com#frag"))
    }

    @Test fun hostOfRejectsBadInput() {
        assertNull(SourceSelection.hostOf("tanpa-skema"))
        assertNull(SourceSelection.hostOf("https:///path"))
        assertNull(SourceSelection.hostOf(""))
    }

    private val refs = listOf(
        SourceRef("kisskh", "https://kisskh.do"),
        SourceRef("otakudesu", "https://otakudesu.blog"),
        SourceRef("anak", "https://img.otakudesu.blog"),
    )

    @Test fun matchExactAndSubdomain() {
        assertEquals("kisskh", SourceSelection.matchByHost("kisskh.do", refs))
        assertEquals("kisskh", SourceSelection.matchByHost("CDN.KissKH.do", refs))
        assertEquals("otakudesu", SourceSelection.matchByHost("otakudesu.blog", refs))
    }

    @Test fun longestHostWins() {
        assertEquals("anak", SourceSelection.matchByHost("x.img.otakudesu.blog", refs))
        assertEquals("anak", SourceSelection.matchByHost("img.otakudesu.blog", refs))
    }

    @Test fun lookalikeAndUnknownHostsDoNotMatch() {
        assertNull(SourceSelection.matchByHost("notkisskh.do", refs))
        assertNull(SourceSelection.matchByHost("kisskh.do.evil.net", refs))
        assertNull(SourceSelection.matchByHost("", refs))
    }
}
