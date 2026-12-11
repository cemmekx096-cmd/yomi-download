// app/src/test/java/id/yomi/app/cookies/CookieParserTest.kt
package id.yomi.app.cookies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieParserTest {
    @Test fun emptyInput() {
        val r = CookieParser.parse("  \n ")
        assertEquals(CookieFormat.EMPTY, r.format)
        assertTrue(r.cookies.isEmpty())
        assertTrue(r.problems.isEmpty())
    }

    @Test fun headerString() {
        val r = CookieParser.parse("cf_clearance=abc123; __cf_bm=x=y; theme=dark")
        assertEquals(CookieFormat.HEADER, r.format)
        assertEquals(
            listOf(StoredCookie("cf_clearance", "abc123"), StoredCookie("__cf_bm", "x=y"), StoredCookie("theme", "dark")),
            r.cookies,
        )
        assertTrue(r.problems.isEmpty())
    }

    @Test fun headerWithCookiePrefixAndJunk() {
        val r = CookieParser.parse("Cookie: a=1;; oops ; b=2")
        assertEquals(listOf("a", "b"), r.cookies.map { it.name })
        assertEquals(1, r.problems.size)
    }

    @Test fun headerWithoutAnyCookieReportsProblem() {
        val r = CookieParser.parse("hanya teks")
        assertTrue(r.cookies.isEmpty())
        assertEquals(1, r.problems.size)
    }

    @Test fun duplicateNameKeepsLast() {
        val r = CookieParser.parse("a=1; a=2")
        assertEquals(listOf(StoredCookie("a", "2")), r.cookies)
    }

    @Test fun netscapeFormat() {
        val text = "# Netscape HTTP Cookie File\n" +
            ".kisskh.example\tTRUE\t/\tTRUE\t1893456000\tcf_clearance\tTOKEN\n" +
            "#HttpOnly_.kisskh.example\tTRUE\t/\tTRUE\t0\t__cf_bm\tBM\n" +
            "\n"
        val r = CookieParser.parse(text)
        assertEquals(CookieFormat.NETSCAPE, r.format)
        assertEquals(
            listOf(
                StoredCookie("cf_clearance", "TOKEN", ".kisskh.example", 1893456000L),
                StoredCookie("__cf_bm", "BM", ".kisskh.example", null),
            ),
            r.cookies,
        )
        assertTrue(r.problems.isEmpty())
    }

    @Test fun netscapeShortLineIsReported() {
        val r = CookieParser.parse("a.com\tTRUE\t/\tFALSE\t0\tn\tv\nrusak\tbaris\ta\tb\tc\td\n")
        assertEquals(1, r.cookies.size)
        assertEquals(1, r.problems.size)
    }

    @Test fun jsonFromBrowserExtension() {
        val json = """[
          {"name":"cf_clearance","value":"T1","domain":".kisskh.example","expirationDate":1893456000.5,"httpOnly":true},
          {"name":"sesi","value":"S","domain":"kisskh.example"},
          {"value":"tanpa-nama"}
        ]"""
        val r = CookieParser.parse(json)
        assertEquals(CookieFormat.JSON, r.format)
        assertEquals(
            listOf(
                StoredCookie("cf_clearance", "T1", ".kisskh.example", 1893456000L),
                StoredCookie("sesi", "S", "kisskh.example", null),
            ),
            r.cookies,
        )
        assertEquals(1, r.problems.size)
    }

    @Test fun invalidJsonReportsProblemWithoutCrash() {
        val r = CookieParser.parse("[{\"name\":")
        assertEquals(CookieFormat.JSON, r.format)
        assertTrue(r.cookies.isEmpty())
        assertTrue(r.problems.single().startsWith("JSON tidak valid"))
    }

    @Test fun jsonNotArray() {
        // diawali '[' agar terdeteksi JSON, tetapi isinya bukan larik objek
        val r = CookieParser.parse("[1, 2]")
        assertTrue(r.cookies.isEmpty())
        assertEquals(2, r.problems.size)
    }

    @Test fun byteOrderMarkIsIgnored() {
        assertEquals("a", CookieParser.parse("﻿a=1").cookies.single().name)
    }

    @Test fun zeroOrNegativeExpiryMeansSession() {
        val r = CookieParser.parse("""[{"name":"a","value":"1","expirationDate":0}]""")
        assertNull(r.cookies.single().expiresAtSeconds)
    }
}
