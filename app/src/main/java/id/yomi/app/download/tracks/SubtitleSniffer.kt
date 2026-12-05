// app/src/main/java/id/yomi/app/download/tracks/SubtitleSniffer.kt
package id.yomi.app.download.tracks

/**
 * Menebak jenis subtitle dari isi file, karena ekstensi di link sering tidak ada atau salah. Hanya
 * membaca awal file (cukup 2 KB). Murni, tanpa Android.
 *
 * Aturan (urutan penting karena WEBVTT dan SRT sama-sama memuat "-->"):
 *  - Diawali "WEBVTT"                          -> vtt
 *  - Memuat "[Script Info]" + "[V4+ Styles]"   -> ass; "[V4 Styles]" tanpa plus -> ssa
 *  - Diawali "<?xml" atau "<tt"                -> ttml
 *  - Memuat baris waktu "00:00:01,000 --> ..." -> srt
 * Yang lain: null (tidak dikenali). Halaman HTML (galat server yang dikirim sebagai 200) dikenali
 * terpisah lewat [looksLikeHtml] supaya bisa dilaporkan sebagai link yang tidak berisi subtitle.
 *
 * Teruji dengan contoh buatan; belum dicoba pada subtitle dari penyedia nyata.
 */
object SubtitleSniffer {
    const val HEAD_BYTES = 2048

    fun detect(head: ByteArray): String? {
        val text = decode(head)
        val trimmed = text.trimStart()
        if (trimmed.startsWith("WEBVTT")) return "vtt"
        val lower = trimmed.lowercase()
        if (lower.contains("[script info]")) {
            return if (lower.contains("[v4+ styles]")) "ass" else if (lower.contains("[v4 styles]")) "ssa" else "ass"
        }
        if (lower.startsWith("<?xml") || lower.startsWith("<tt")) {
            return if (lower.contains("<tt") ) "ttml" else null
        }
        if (SRT_TIME.containsMatchIn(trimmed)) return "srt"
        return null
    }

    fun looksLikeHtml(head: ByteArray): Boolean {
        val lower = decode(head).trimStart().lowercase()
        return lower.startsWith("<!doctype html") || lower.startsWith("<html") || lower.startsWith("<head") || lower.startsWith("<body")
    }

    /** Ekstensi untuk file ini: hasil tebakan isi, bila tidak dikenali pakai [fallback]. */
    fun extensionFor(head: ByteArray, fallback: String): String = detect(head) ?: fallback

    private val SRT_TIME = Regex("""\d{1,2}:\d{2}:\d{2}[,.]\d{1,3}\s*-->\s*\d{1,2}:\d{2}:\d{2}[,.]\d{1,3}""")

    private fun decode(head: ByteArray): String {
        var start = 0
        // BOM UTF-8
        if (head.size >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()) start = 3
        val len = minOf(head.size - start, HEAD_BYTES)
        return if (len <= 0) "" else String(head, start, len, Charsets.UTF_8)
    }
}
