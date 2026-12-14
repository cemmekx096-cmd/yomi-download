// app/src/test/java/id/yomi/app/sources/UrlPathsTest.kt
package id.yomi.app.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlPathsTest {
    @Test fun stripsSchemeAndHost() {
        assertEquals("/anime/x/", UrlPaths.withoutDomain("https://otakudesu.blog/anime/x/"))
    }

    @Test fun keepsQueryAndFragment() {
        assertEquals("/a/b?x=1&y=2#top", UrlPaths.withoutDomain("https://h.com:8080/a/b?x=1&y=2#top"))
    }

    @Test fun hostOnlyBecomesSlash() {
        assertEquals("/", UrlPaths.withoutDomain("https://h.com"))
        assertEquals("/?s=a", UrlPaths.withoutDomain("https://h.com?s=a"))
    }

    @Test fun protocolRelativeIsStripped() {
        assertEquals("/p", UrlPaths.withoutDomain("//h.com/p"))
    }

    @Test fun pathStaysAsIs() {
        assertEquals("/anime/x/", UrlPaths.withoutDomain("/anime/x/"))
        assertEquals("relatif/x", UrlPaths.withoutDomain("  relatif/x "))
    }

    @Test fun spacesAreEncodedNotCrashing() {
        assertEquals("/dua%20kata/", UrlPaths.withoutDomain("https://h.com/dua kata/"))
    }

    @Test fun existingPercentEncodingIsPreserved() {
        assertEquals("/a%2Fb", UrlPaths.withoutDomain("https://h.com/a%2Fb"))
    }

    @Test fun unreadableUrlIsReturnedUnchanged() {
        assertEquals("https://h.com/[bad", UrlPaths.withoutDomain("https://h.com/[bad"))
    }

    @Test fun encodedQueryAndFragmentStayEncoded() {
        assertEquals("/p?q=a%26b#x%20y", UrlPaths.withoutDomain("https://h.com/p?q=a%26b#x%20y"))
    }
}
