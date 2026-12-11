// app/src/test/java/id/yomi/app/cookies/CookieStatusTest.kt
package id.yomi.app.cookies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieStatusTest {
    private val now = 1_800_000_000L
    private val plain = CookieSourceSpec("s", "Sumber", setOf("s.com"))
    private val strict = plain.copy(requiredNames = setOf("cf_clearance"))
    private val ua = "Mozilla/5.0 (Linux; Android 14)"

    private fun build(spec: CookieSourceSpec, raw: String, agent: String = ua) =
        CookieStatusBuilder.build(spec, CookieSettings(raw, agent), now)

    @Test fun blankSettingsMeansNotFilled() {
        val s = CookieStatusBuilder.build(plain, CookieSettings(), now)
        assertEquals(listOf("Belum diisi."), s.lines)
        assertFalse(s.usable)
    }

    @Test fun onlyUserAgentFilledReportsEmptyCookieBox() {
        val s = CookieStatusBuilder.build(plain, CookieSettings("", ua), now)
        assertEquals(listOf("Kolom cookie masih kosong."), s.lines)
        assertFalse(s.usable)
    }

    @Test fun validHeaderIsUsable() {
        val s = build(plain, "a=1; b=2")
        assertEquals(listOf("Terbaca 2 cookie (teks header): a, b."), s.lines)
        assertTrue(s.usable)
    }

    @Test fun valuesNeverAppearInStatus() {
        val s = build(plain, "cf_clearance=RAHASIA123; x=y")
        assertFalse(s.lines.joinToString().contains("RAHASIA123"))
    }

    @Test fun missingRequiredCookieIsNotUsable() {
        val s = build(strict, "a=1")
        assertFalse(s.usable)
        assertTrue(s.lines.any { it.contains("belum ada: cf_clearance") })
    }

    @Test fun requiredPresentShowsComplete() {
        val s = build(strict, "cf_clearance=x")
        assertTrue(s.usable)
        assertTrue(s.lines.contains("Cookie yang dibutuhkan lengkap."))
    }

    @Test fun allExpiredIsNotUsable() {
        val json = """[{"name":"a","value":"1","expirationDate":${now - 10}}]"""
        val s = build(plain, json)
        assertFalse(s.usable)
        assertTrue(s.lines.contains("1 cookie sudah kedaluwarsa."))
        assertTrue(s.lines.first().contains("(JSON)"))
    }

    @Test fun partlyExpiredStillUsableWithWarning() {
        val json = """[{"name":"a","value":"1","expirationDate":${now - 10}},{"name":"b","value":"2"}]"""
        val s = build(plain, json)
        assertTrue(s.usable)
        assertTrue(s.lines.contains("1 cookie sudah kedaluwarsa."))
    }

    @Test fun unreadableTextIsNotUsable() {
        val s = build(plain, "hanya teks")
        assertFalse(s.usable)
        assertEquals("Tidak ada cookie yang terbaca.", s.lines.first())
    }

    @Test fun missingUserAgentGetsHint() {
        val s = build(plain, "a=1", agent = "")
        assertTrue(s.usable)
        assertTrue(s.lines.last().startsWith("User-Agent kosong"))
    }

    @Test fun longNameListIsTruncated() {
        val raw = (1..10).joinToString("; ") { "c$it=v" }
        val line = build(plain, raw).lines.first()
        assertTrue(line.startsWith("Terbaca 10 cookie"))
        assertTrue(line.contains("c8, ..."))
        assertFalse(line.contains("c9"))
    }

    @Test fun exactlyMaxNamesAreNotTruncated() {
        val raw = (1..8).joinToString("; ") { "c$it=v" }
        val line = build(plain, raw).lines.first()
        assertTrue(line.endsWith("c8."))
        assertFalse(line.contains("..."))
    }

    @Test fun problemsAreListedAtMostThree() {
        val raw = "a=1; x1; x2; x3; x4"
        val s = build(plain, raw)
        assertEquals(1 + 3, s.lines.size)
    }

    @Test fun netscapeFormatLabel() {
        val s = build(plain, "s.com\tTRUE\t/\tFALSE\t0\tn\tv")
        assertTrue(s.lines.first().contains("(cookies.txt)"))
    }

    @Test fun kisskhSpecTargetsOnlyItsOwnHost() {
        assertEquals(setOf("kisskh.do"), CookieSources.kisskh.hosts)
        assertEquals("kisskh", CookieSources.kisskh.key)
    }
}
