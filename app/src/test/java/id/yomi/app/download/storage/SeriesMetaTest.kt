// app/src/test/java/id/yomi/app/download/storage/SeriesMetaTest.kt
package id.yomi.app.download.storage

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesMetaTest {

    private fun cp(vararg codePoints: Int): String =
        buildString { codePoints.forEach { appendCodePoint(it) } }

    private fun task(
        id: Long,
        number: Float?,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        completedAt: Long? = id * 1000,
        finalUri: String? = null,
        title: String = "Judul",
        bytes: Long = 1000,
    ) = DownloadTaskEntity(
        id = id,
        episodeId = "ep$id",
        seriesId = "src:1",
        seriesTitle = title,
        episodeLabel = "E" + id.toString().padStart(2, '0'),
        episodeNumber = number,
        type = DownloadType.HTTP_RANGE,
        mediaUrl = "https://example.com/v.mp4",
        status = status,
        queueOrder = id,
        seriesFolder = "Judul",
        fileName = "Judul - E" + id.toString().padStart(2, '0') + ".mp4",
        outputExtension = "mp4",
        bytesDone = bytes,
        bytesTotal = bytes,
        finalUri = finalUri,
        sourceName = "KissKH",
        coverUrl = "https://example.com/c.jpg",
        createdAtMillis = 1L,
        updatedAtMillis = 2L,
        completedAtMillis = completedAt,
    )

    // ------------------------------------------------------------ encode

    @Test
    fun `bentuk JSON persis untuk satu episode`() {
        val meta = SeriesMeta(
            seriesId = "src:1",
            seriesTitle = "Judul",
            sourceName = "KissKH",
            coverUrl = null,
            episodes = listOf(MetaEpisode("ep1", "E01", "Judul - E01.mp4", 1000, 5000)),
        )
        val expected = listOf(
            "{",
            "  \"version\": 1,",
            "  \"seriesId\": \"src:1\",",
            "  \"seriesTitle\": \"Judul\",",
            "  \"sourceName\": \"KissKH\",",
            "  \"coverUrl\": null,",
            "  \"episodes\": [",
            "    {",
            "      \"episodeId\": \"ep1\",",
            "      \"label\": \"E01\",",
            "      \"fileName\": \"Judul - E01.mp4\",",
            "      \"sizeBytes\": 1000,",
            "      \"completedAtMillis\": 5000",
            "    }",
            "  ]",
            "}",
            "",
        ).joinToString("\n")
        assertEquals(expected, SeriesMetaJson.encode(meta))
    }

    @Test
    fun `dua episode dipisah koma dan daftar kosong ditulis sebagai array kosong`() {
        val two = SeriesMetaJson.encode(
            SeriesMeta("s", "T", null, null, listOf(MetaEpisode("a", "E01", "a.mp4", 1, 1), MetaEpisode("b", "E02", "b.mp4", 2, 2))),
        )
        assertEquals(1, Regex("""\},\n""").findAll(two).count())
        assertTrue(two.contains("    }\n  ]"))

        val empty = SeriesMetaJson.encode(SeriesMeta("s", "T", null, null, emptyList()))
        assertTrue(empty.contains("\"episodes\": []"))
    }

    @Test
    fun `karakter khusus di-escape`() {
        val json = SeriesMetaJson.encode(
            SeriesMeta("s", "Say \"hi\" \\ path\nbaris\ttab", null, null, emptyList()),
        )
        assertTrue(json.contains("\"seriesTitle\": \"Say \\\"hi\\\" \\\\ path\\nbaris\\ttab\""))
    }

    @Test
    fun `karakter kontrol lain menjadi urutan u dengan empat digit`() {
        val json = SeriesMetaJson.encode(SeriesMeta("s", "a" + 0x01.toChar() + "b" + 0x1F.toChar(), null, null, emptyList()))
        assertTrue(json.contains("\"a\\u0001b\\u001f\""))
    }

    @Test
    fun `Unicode ditulis apa adanya`() {
        val title = cp(0x3053, 0x3093, 0x306B, 0x3061, 0x306F)
        val json = SeriesMetaJson.encode(SeriesMeta("s", title, null, null, emptyList()))
        assertTrue(json.contains("\"seriesTitle\": \"$title\""))
    }

    @Test
    fun `nama file penanda dan versi`() {
        assertEquals(".yomi.json", SeriesMetaJson.FILE_NAME)
        assertEquals(1, SeriesMetaJson.VERSION)
    }

    // ------------------------------------------------------------ fromTasks

    @Test
    fun `tanpa task selesai hasilnya null`() {
        assertNull(SeriesMetaJson.fromTasks(emptyList()))
        assertNull(SeriesMetaJson.fromTasks(listOf(task(1, 1f, DownloadStatus.RUNNING), task(2, 2f, DownloadStatus.FAILED))))
    }

    @Test
    fun `hanya task selesai yang masuk dan diurutkan menurut nomor episode`() {
        val meta = SeriesMetaJson.fromTasks(
            listOf(
                task(3, 3f),
                task(1, 1f),
                task(2, 2f, DownloadStatus.PAUSED),
                task(4, null),
            ),
        )!!
        assertEquals(listOf("ep1", "ep3", "ep4"), meta.episodes.map { it.episodeId })
    }

    @Test
    fun `nama file diambil dari file akhir di disk bila ada`() {
        val meta = SeriesMetaJson.fromTasks(
            listOf(
                task(1, 1f, finalUri = "/storage/Yomi/download/Judul/Judul - E01 (1).mp4"),
                task(2, 2f, finalUri = null),
            ),
        )!!
        assertEquals("Judul - E01 (1).mp4", meta.episodes[0].fileName)
        assertEquals("Judul - E02.mp4", meta.episodes[1].fileName)
    }

    @Test
    fun `info anime diambil dari task selesai terbaru`() {
        val meta = SeriesMetaJson.fromTasks(
            listOf(
                task(1, 1f, completedAt = 1000, title = "Judul Lama"),
                task(2, 2f, completedAt = 9000, title = "Judul Baru"),
            ),
        )!!
        assertEquals("Judul Baru", meta.seriesTitle)
        assertEquals("src:1", meta.seriesId)
        assertEquals("KissKH", meta.sourceName)
        assertNotNull(meta.coverUrl)
    }

    @Test
    fun `ukuran dan waktu selesai dibawa`() {
        val meta = SeriesMetaJson.fromTasks(listOf(task(1, 1f, completedAt = 5000, bytes = 4242)))!!
        assertEquals(4242L, meta.episodes[0].sizeBytes)
        assertEquals(5000L, meta.episodes[0].completedAtMillis)
    }
}
