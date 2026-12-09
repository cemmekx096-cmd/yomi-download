// app/src/test/java/id/yomi/app/download/manager/EpisodeTaskBuilderTest.kt
package id.yomi.app.download.manager

import id.yomi.app.contract.StreamKind
import id.yomi.app.download.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeTaskBuilderTest {

    private fun input(
        url: String = "https://a.b/v/master.m3u8?t=1",
        kind: StreamKind = StreamKind.HLS,
        series: String = "Drama Bagus",
        episodeName: String = "Episode 3",
    ) = EpisodeDownloadInput(
        sourceKey = "kisskh",
        sourceName = "KissKH",
        seriesRef = "100",
        seriesTitle = series,
        coverUrl = "https://a.b/c.jpg",
        episodeRef = "100/555",
        episodeName = episodeName,
        episodeNumber = 3f,
        mediaUrl = url,
        headers = mapOf("Referer" to "https://a.b/"),
        kind = kind,
        quality = "720p",
    )

    @Test fun `HLS menjadi tugas HLS berekstensi ts`() {
        val t = EpisodeTaskBuilder.build(input())
        assertEquals(DownloadType.HLS_MEDIA, t.type)
        assertEquals("ts", t.outputExtension)
        assertEquals("https://a.b/v/master.m3u8?t=1", t.mediaUrl)
    }

    @Test fun `progresif menjadi file biasa dengan ekstensi dari link`() {
        val t = EpisodeTaskBuilder.build(input(url = "https://a.b/v/ep3.mkv?x=1", kind = StreamKind.PROGRESSIVE))
        assertEquals(DownloadType.HTTP_RANGE, t.type)
        assertEquals("mkv", t.outputExtension)
    }

    @Test fun `progresif tanpa ekstensi memakai mp4`() {
        val t = EpisodeTaskBuilder.build(input(url = "https://a.b/stream/123", kind = StreamKind.PROGRESSIVE))
        assertEquals("mp4", t.outputExtension)
    }

    @Test fun `id stabil dari sumber dan referensi`() {
        val t = EpisodeTaskBuilder.build(input())
        assertEquals("kisskh/100/555", t.episodeId)
        assertEquals("kisskh/100", t.seriesId)
    }

    @Test fun `identitas dan header terbawa`() {
        val t = EpisodeTaskBuilder.build(input())
        assertEquals("Drama Bagus", t.seriesTitle)
        assertEquals("Episode 3", t.episodeTitle)
        assertEquals(3f, t.episodeNumber)
        assertEquals("KissKH", t.sourceName)
        assertEquals("720p", t.videoVariantId)
        assertEquals(mapOf("Referer" to "https://a.b/"), t.headers)
        assertEquals("https://a.b/c.jpg", t.coverUrl)
    }

    @Test fun `judul kosong dan nama episode kosong ditangani`() {
        val t = EpisodeTaskBuilder.build(input(series = "  ", episodeName = ""))
        assertEquals("Tanpa judul", t.seriesTitle)
        assertNull(t.episodeTitle)
    }
}
