// app/src/test/java/id/yomi/app/download/mux/FfmpegArgsTest.kt
package id.yomi.app.download.mux

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegArgsTest {
    private val video = File("/c/v 1.ts")
    private val audio = File("/c/a.m4a")
    private val sub = File("/c/s.srt")
    private val out = File("/c/out.mkv")

    private fun req(a: File? = audio, s: File? = sub, ext: String = "srt", max: Double? = null) =
        MuxRequest(video, a, s, ext, out, max)

    @Test fun videoAudioSubtitle() {
        val args = FfmpegArgs.build(req())
        assertEquals(
            listOf(
                "-y", "-hide_banner", "-nostdin",
                "-i", "/c/v 1.ts", "-i", "/c/a.m4a", "-i", "/c/s.srt",
                "-map", "0:v:0", "-map", "1:a:0", "-map", "2:s:0",
                "-c:v", "copy", "-c:a", "copy", "-c:s", "srt",
                "-f", "matroska", "/c/out.mkv",
            ),
            args,
        )
    }

    @Test fun subtitleOnlyUsesIndexOne() {
        val args = FfmpegArgs.build(req(a = null))
        assertTrue(args.containsInOrder("-map", "1:s:0"))
        assertTrue(args.containsInOrder("-map", "0:a?"))
        assertFalse(args.contains("1:a:0"))
    }

    @Test fun audioOnlyHasNoSubtitleCodec() {
        val args = FfmpegArgs.build(req(s = null))
        assertTrue(args.containsInOrder("-map", "1:a:0"))
        assertFalse(args.contains("-c:s"))
        assertFalse(args.any { it.endsWith(":s:0") })
    }

    @Test fun noExtraKeepsVideoAudio() {
        val args = FfmpegArgs.build(req(a = null, s = null))
        assertEquals(1, args.count { it == "-i" })
        assertTrue(args.containsInOrder("-map", "0:a?"))
    }

    @Test fun durationLimitAddedBeforeOutput() {
        val args = FfmpegArgs.build(req(max = 1450.5))
        val i = args.indexOf("-t")
        assertEquals("1450.500", args[i + 1])
        assertTrue(i < args.indexOf("-f"))
    }

    @Test fun zeroOrNegativeDurationIgnored() {
        assertFalse(FfmpegArgs.build(req(max = 0.0)).contains("-t"))
        assertFalse(FfmpegArgs.build(req(max = -3.0)).contains("-t"))
        assertFalse(FfmpegArgs.build(req(max = null)).contains("-t"))
    }

    @Test fun subtitleCodecByExtension() {
        assertEquals("ass", FfmpegArgs.subtitleCodec("ass"))
        assertEquals("ass", FfmpegArgs.subtitleCodec("SSA"))
        assertEquals("srt", FfmpegArgs.subtitleCodec("vtt"))
        assertEquals("srt", FfmpegArgs.subtitleCodec("srt"))
        assertEquals("srt", FfmpegArgs.subtitleCodec(""))
    }

    @Test fun assSubtitleCopiedAsAss() {
        assertTrue(FfmpegArgs.build(req(ext = "ass")).containsInOrder("-c:s", "ass"))
    }

    @Test fun secondsFormatUsesDotRegardlessOfLocale() {
        assertEquals("0.500", FfmpegArgs.formatSeconds(0.5))
        assertEquals("3600.000", FfmpegArgs.formatSeconds(3600.0))
    }

    private fun List<String>.containsInOrder(a: String, b: String): Boolean =
        indices.any { it + 1 < size && this[it] == a && this[it + 1] == b }
}
