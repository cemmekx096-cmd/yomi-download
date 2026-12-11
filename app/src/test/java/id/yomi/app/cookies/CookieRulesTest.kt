// app/src/test/java/id/yomi/app/cookies/CookieRulesTest.kt
package id.yomi.app.cookies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieRulesTest {
    private val now = 1_800_000_000L
    private val cf = StoredCookie("cf_clearance", "TOK", ".site.com", now + 1000)
    private val bm = StoredCookie("__cf_bm", "BM", "site.com", null)
    private val other = StoredCookie("tracker", "T", ".site.com", null)

    @Test fun domainMatching() {
        assertTrue(CookieRules.domainMatches("site.com", ".site.com"))
        assertTrue(CookieRules.domainMatches("api.site.com", ".site.com"))
        assertTrue(CookieRules.domainMatches("API.Site.com", "site.com"))
        assertFalse(CookieRules.domainMatches("notsite.com", "site.com"))
        assertFalse(CookieRules.domainMatches("site.com.evil.net", "site.com"))
        assertFalse(CookieRules.domainMatches("evil.net", ".site.com"))
        assertTrue(CookieRules.domainMatches("apa.saja", null))
        assertTrue(CookieRules.domainMatches("apa.saja", " "))
    }

    @Test fun expiryBoundary() {
        assertTrue(CookieRules.isExpired(StoredCookie("a", "1", null, now), now))
        assertFalse(CookieRules.isExpired(StoredCookie("a", "1", null, now + 1), now))
        assertFalse(CookieRules.isExpired(StoredCookie("a", "1", null, null), now))
    }

    @Test fun headerJoinsMatchingCookies() {
        assertEquals("cf_clearance=TOK; __cf_bm=BM; tracker=T", CookieRules.headerFor("api.site.com", listOf(cf, bm, other), now))
    }

    @Test fun headerSkipsOtherDomainsAndExpired() {
        val expired = StoredCookie("old", "x", null, now - 5)
        val foreign = StoredCookie("f", "y", "lain.com", null)
        assertEquals("cf_clearance=TOK", CookieRules.headerFor("site.com", listOf(cf, expired, foreign), now))
    }

    @Test fun headerFiltersByAllowedNames() {
        assertEquals("cf_clearance=TOK", CookieRules.headerFor("site.com", listOf(cf, bm, other), now, setOf("cf_clearance")))
    }

    @Test fun headerNullWhenNothingApplies() {
        assertNull(CookieRules.headerFor("lain.com", listOf(cf), now))
        assertNull(CookieRules.headerFor("site.com", emptyList(), now))
    }

    @Test fun checkReportsMissingAndExpired() {
        val expired = StoredCookie("cf_clearance", "x", null, now - 1)
        val r = CookieRules.check(listOf(expired), setOf("cf_clearance", "__cf_bm"), now)
        assertEquals(listOf("__cf_bm"), r.missing)
        assertEquals(listOf("cf_clearance"), r.expired)
        assertFalse(r.ok)
    }

    @Test fun checkOkWhenAllPresentAndFresh() {
        assertTrue(CookieRules.check(listOf(cf, bm), setOf("cf_clearance", "__cf_bm"), now).ok)
        assertTrue(CookieRules.check(emptyList(), emptySet(), now).ok)
    }

    @Test fun oneFreshDuplicateIsEnough() {
        val old = StoredCookie("cf_clearance", "x", ".a.com", now - 1)
        val fresh = StoredCookie("cf_clearance", "y", ".b.com", now + 10)
        assertTrue(CookieRules.check(listOf(old, fresh), setOf("cf_clearance"), now).ok)
    }

    @Test fun describeMessages() {
        assertEquals("", CookieRules.describe(CookieCheck(emptyList(), emptyList())))
        assertEquals(
            "Cookie belum ada: a, b; kedaluwarsa: c. Ambil ulang dari browser.",
            CookieRules.describe(CookieCheck(listOf("a", "b"), listOf("c"))),
        )
        assertEquals("Cookie belum ada: a. Ambil ulang dari browser.", CookieRules.describe(CookieCheck(listOf("a"), emptyList())))
    }

    @Test fun maskNeverShowsFullValue() {
        assertEquals("***", CookieRules.mask("abcd"))
        assertEquals("abc***(10)", CookieRules.mask("abcdefghij"))
        assertFalse(CookieRules.mask("rahasia-panjang-sekali").contains("sia-panjang"))
    }
}
