// app/src/test/java/id/yomi/app/download/tracks/SubtitleSnifferTest.kt
package id.yomi.app.download.tracks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleSnifferTest {
    private fun b(s: String) = s.toByteArray(Charsets.UTF_8)

    @Test
    fun `webvtt dikenali`() {
        assertEquals("vtt", SubtitleSniffer.detect(b("WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHai")))
    }

    @Test
    fun `webvtt menang atas srt walau memuat panah waktu`() {
        assertEquals("vtt", SubtitleSniffer.detect(b("WEBVTT - judul\n\n1\n00:00:01,000 --> 00:00:02,000\nHai")))
    }

    @Test
    fun `srt dikenali dari baris waktu`() {
        assertEquals("srt", SubtitleSniffer.detect(b("1\n00:00:01,000 --> 00:00:02,500\nHai\n")))
        assertEquals("srt", SubtitleSniffer.detect(b("1\r\n01:02:03,004 --> 01:02:05,000\r\nHai")))
    }

    @Test
    fun `ass dan ssa dibedakan`() {
        assertEquals("ass", SubtitleSniffer.detect(b("[Script Info]\nTitle: x\n[V4+ Styles]\nFormat: Name")))
        assertEquals("ssa", SubtitleSniffer.detect(b("[Script Info]\nTitle: x\n[V4 Styles]\nFormat: Name")))
        assertEquals("ass", SubtitleSniffer.detect(b("[script info]\nTitle: x")))
    }

    @Test
    fun `ttml dikenali`() {
        assertEquals("ttml", SubtitleSniffer.detect(b("<?xml version=\"1.0\"?>\n<tt xmlns=\"http://www.w3.org/ns/ttml\">")))
        assertEquals("ttml", SubtitleSniffer.detect(b("<tt xmlns=\"x\">")))
    }

    @Test
    fun `xml selain ttml tidak dikenali`() {
        assertNull(SubtitleSniffer.detect(b("<?xml version=\"1.0\"?><rss></rss>")))
    }

    @Test
    fun `bom utf8 dan spasi di depan diabaikan`() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals("vtt", SubtitleSniffer.detect(bom + b("WEBVTT\n")))
        assertEquals("srt", SubtitleSniffer.detect(bom + b("\n\n1\n00:00:01,000 --> 00:00:02,000\nx")))
    }

    @Test
    fun `tidak dikenali menghasilkan null dan fallback dipakai`() {
        assertNull(SubtitleSniffer.detect(b("halo dunia")))
        assertNull(SubtitleSniffer.detect(ByteArray(0)))
        assertEquals("srt", SubtitleSniffer.extensionFor(b("halo"), "srt"))
        assertEquals("vtt", SubtitleSniffer.extensionFor(b("WEBVTT"), "srt"))
    }

    @Test
    fun `halaman html dikenali`() {
        assertTrue(SubtitleSniffer.looksLikeHtml(b("<!DOCTYPE html><html>")))
        assertTrue(SubtitleSniffer.looksLikeHtml(b("  <HTML><body>404")))
        assertFalse(SubtitleSniffer.looksLikeHtml(b("WEBVTT")))
        assertFalse(SubtitleSniffer.looksLikeHtml(b("1\n00:00:01,000 --> 00:00:02,000\n<i>hai</i>")))
    }

    @Test
    fun `hanya awal file yang dibaca`() {
        val filler = ByteArray(SubtitleSniffer.HEAD_BYTES) { 'x'.code.toByte() }
        assertNull(SubtitleSniffer.detect(filler + b("WEBVTT")))
        assertNull(SubtitleSniffer.detect(filler + b("\n1\n00:00:01,000 --> 00:00:02,000\nx")))
        assertEquals("srt", SubtitleSniffer.detect(b("1\n00:00:01,000 --> 00:00:02,000\n") + filler))
    }
}

