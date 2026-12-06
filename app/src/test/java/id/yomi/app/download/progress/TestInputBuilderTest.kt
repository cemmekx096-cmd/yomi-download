// app/src/test/java/id/yomi/app/download/manager/TestInputBuilderTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestInputBuilderTest {
    private fun ok(text: String, headers: String = "", mode: TestMode = TestMode.AUTO) =
        (TestInputBuilder.build(text, headers, mode, 1000L) as TestInputResult.Ok).tasks

    private fun invalid(text: String, headers: String = "") =
        (TestInputBuilder.build(text, headers, TestMode.AUTO, 1000L) as TestInputResult.Invalid).message

    @Test fun `link biasa tetap menjadi satu tugas tanpa track tambahan`() {
        val tasks = ok("https://a.com/film.mp4")
        assertEquals(1, tasks.size)
        assertEquals("https://a.com/film.mp4", tasks[0].mediaUrl)
        assertTrue(tasks[0].extraTracks.isEmpty())
        assertEquals(DownloadType.HTTP_RANGE, tasks[0].type)
    }

    @Test fun `link biasa tidak valid tetap ditolak seperti sebelumnya`() {
        assertTrue(invalid("   ").isNotEmpty())
    }

    @Test fun `video audio dan subtitle satu id menjadi satu tugas`() {
        val tasks = ok(
            """
            08539_v:https://cdn.site/v.mp4
            08539_a:https://cdn.site/a.m4a
            08539_s:https://cdn.site/s.srt
            """.trimIndent(),
        )
        assertEquals(1, tasks.size)
        val t = tasks[0]
        assertEquals("https://cdn.site/v.mp4", t.mediaUrl)
        assertEquals(listOf(TrackKind.AUDIO, TrackKind.SUBTITLE), t.extraTracks.map { it.kind })
        assertEquals("https://cdn.site/a.m4a", t.extraTracks[0].url)
        assertEquals("https://cdn.site/s.srt", t.extraTracks[1].url)
        assertEquals("08539", t.episodeTitle)
    }

    @Test fun `urutan baris tidak memengaruhi hasil`() {
        val t = ok("x_s:https://c.io/s.srt\nx_a:https://c.io/a.m4a\nx_v:https://c.io/v.mp4")[0]
        assertEquals("https://c.io/v.mp4", t.mediaUrl)
        assertEquals(listOf(TrackKind.AUDIO, TrackKind.SUBTITLE), t.extraTracks.map { it.kind })
    }

    @Test fun `video m3u8 menjadi tugas HLS dan mode diabaikan untuk link bertanda`() {
        val t = ok("a_v:https://c.io/p/index.m3u8", mode = TestMode.FILE)[0]
        assertEquals(DownloadType.HLS_MEDIA, t.type)
        assertEquals("ts", t.outputExtension)
    }

    @Test fun `video saja bertanda tanpa audio dan sub`() {
        val t = ok("z_v:https://c.io/v.mp4")[0]
        assertTrue(t.extraTracks.isEmpty())
    }

    @Test fun `dua id menjadi dua tugas dengan id episode berbeda`() {
        val tasks = ok("a_v:https://c.io/1.mp4\nb_v:https://c.io/2.mp4\nb_a:https://c.io/2.m4a")
        assertEquals(2, tasks.size)
        assertEquals(2, tasks.map { it.episodeId }.toSet().size)
        assertEquals(0, tasks.first { it.episodeTitle == "a" }.extraTracks.size)
        assertEquals(1, tasks.first { it.episodeTitle == "b" }.extraTracks.size)
    }

    @Test fun `header berlaku untuk tugas bertanda`() {
        val t = ok("a_v:https://c.io/1.mp4\na_a:https://c.io/1.m4a", headers = "Referer: https://situs.com/")[0]
        assertEquals("https://situs.com/", t.headers["Referer"])
    }

    @Test fun `header tidak valid ditolak untuk link bertanda`() {
        assertTrue(invalid("a_v:https://c.io/1.mp4", headers = "rusak").contains("Header"))
    }

    @Test fun `tanpa video ditolak`() {
        assertTrue(invalid("a_a:https://c.io/1.m4a\na_s:https://c.io/1.srt").isNotEmpty())
    }

    @Test fun `audio ganda untuk satu id ditolak`() {
        assertTrue(invalid("a_v:https://c.io/1.mp4\na_a:https://c.io/1.m4a\na_a:https://c.io/2.m4a").isNotEmpty())
    }

    @Test fun `baris salah dilaporkan bersama nomor barisnya`() {
        val message = invalid("a_v:https://c.io/1.mp4\na_x:https://c.io/1.m4a")
        assertTrue(message, message.contains("2"))
    }

    @Test fun `semua masalah dilaporkan sekaligus`() {
        val message = invalid("a_v:https://c.io/1.mp4\nb_x:https://c.io/2\nc_y:https://c.io/3")
        assertTrue(message, message.lines().size >= 2)
    }

    @Test fun `id kosong memakai nama dari link`() {
        val t = ok("_v:https://c.io/film-bagus.mp4")[0]
        assertEquals("film-bagus", t.episodeTitle)
    }
}
