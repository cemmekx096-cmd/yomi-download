// app/src/main/java/id/yomi/app/download/manager/TestTaskBuilder.kt
package id.yomi.app.download.manager

import id.yomi.app.download.hls.UrlResolver
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.repository.NewTask

/** Cara layar uji menentukan jenis unduhan dari link yang ditempel. */
enum class TestMode { AUTO, HLS, FILE }

sealed interface TestTaskResult {
    class Ok(val task: NewTask) : TestTaskResult
    class Invalid(val message: String) : TestTaskResult
}

/**
 * Mengubah isian layar uji (link, header, mode) menjadi [NewTask]. Tanpa resolusi penyedia: link
 * dianggap final, persis seperti yang diterima downloader. Murni dan teruji.
 *
 * Mode AUTO menebak dari ekstensi (.m3u8 atau .m3u berarti HLS, selain itu file biasa). Untuk
 * HLS tanpa ekstensi di link, pilih mode HLS. Playlist master atau media dibedakan otomatis oleh
 * pelaksana dari isi playlist, bukan dari pilihan di sini.
 */
object TestTaskBuilder {
    private const val SERIES_ID = "uji-unduh"
    private const val SERIES_TITLE = "Uji Unduh"
    private val BAD_EXTENSIONS = setOf("m3u8", "m3u", "php", "html", "htm", "asp", "aspx", "jsp", "cgi", "json", "txt")
    private val HEADER_NAME = Regex("^[A-Za-z0-9!#$%&'*+.^_`|~-]+$")

    /** [nowMillis] membuat id episode unik sehingga link yang sama bisa ditambah dua kali. */
    fun build(rawUrl: String, headersText: String, mode: TestMode, nowMillis: Long): TestTaskResult {
        val url = UrlResolver.normalizeInput(rawUrl)
            ?: return TestTaskResult.Invalid("Link tidak valid. Tempel link lengkap, contoh https://situs.com/video.mp4")

        val headers = when (val parsed = parseHeaders(headersText)) {
            is HeaderParse.Ok -> parsed.headers
            is HeaderParse.Bad -> return TestTaskResult.Invalid(parsed.message)
        }

        val path = url.substringBefore('#').substringBefore('?')
        val looksHls = path.lowercase().let { it.endsWith(".m3u8") || it.endsWith(".m3u") }
        val hls = when (mode) {
            TestMode.HLS -> true
            TestMode.FILE -> false
            TestMode.AUTO -> looksHls
        }
        val type = if (hls) DownloadType.HLS_MEDIA else DownloadType.HTTP_RANGE
        val extension = if (hls) "ts" else extensionOf(path)

        return TestTaskResult.Ok(
            NewTask(
                episodeId = "uji-$nowMillis",
                seriesId = SERIES_ID,
                seriesTitle = SERIES_TITLE,
                episodeNumber = null,
                episodeTitle = nameOf(path),
                sourceName = "Uji manual",
                type = type,
                mediaUrl = url,
                headers = headers,
                outputExtension = extension,
            ),
        )
    }

    /** Nama untuk daftar dan nama file: bagian terakhir path tanpa ekstensi, atau host bila kosong. */
    internal fun nameOf(path: String): String {
        val host = path.substringAfter("://").substringBefore('/')
        val last = path.substringAfter("://").substringAfter('/', "").substringAfterLast('/')
        val stem = last.substringBeforeLast('.', last).trim()
        val generic = stem.isEmpty() || stem.lowercase() in setOf("index", "master", "playlist", "video", "stream")
        return if (generic) host.ifEmpty { "unduhan" } + (if (stem.isNotEmpty()) " - $stem" else "") else stem
    }

    internal fun extensionOf(path: String): String {
        val last = path.substringAfter("://").substringAfter('/', "").substringAfterLast('/')
        if (!last.contains('.')) return "mp4"
        val ext = last.substringAfterLast('.').lowercase()
        if (ext.isEmpty() || ext.length > 5 || !ext.all { it in 'a'..'z' || it in '0'..'9' }) return "mp4"
        return if (ext in BAD_EXTENSIONS) "mp4" else ext
    }

    private sealed interface HeaderParse {
        class Ok(val headers: Map<String, String>) : HeaderParse
        class Bad(val message: String) : HeaderParse
    }

    /** Satu header per baris, bentuk "Nama: nilai". Baris kosong dilewati; nama yang sama terakhir menang. */
    private fun parseHeaders(text: String): HeaderParse {
        val result = LinkedHashMap<String, String>()
        text.lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val colon = line.indexOf(':')
            val name = if (colon > 0) line.substring(0, colon).trim() else ""
            val value = if (colon > 0) line.substring(colon + 1).trim() else ""
            if (name.isEmpty() || !HEADER_NAME.matches(name) || value.isEmpty()) {
                return HeaderParse.Bad("Header baris ${index + 1} tidak valid. Tulis dengan bentuk Nama: nilai, contoh Referer: https://situs.com/")
            }
            result[name] = value
        }
        return HeaderParse.Ok(result)
    }
}
