// app/src/main/java/id/yomi/app/download/tracks/TaggedLinks.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.hls.UrlResolver
import id.yomi.app.download.model.TrackKind

/** Penanda jenis link dari penyedia: v video, a audio, s subtitle. */
enum class TrackTag(val letter: Char, val kind: TrackKind) {
    VIDEO('v', TrackKind.VIDEO),
    AUDIO('a', TrackKind.AUDIO),
    SUBTITLE('s', TrackKind.SUBTITLE),
    ;

    companion object {
        fun fromLetter(c: Char): TrackTag? = entries.firstOrNull { it.letter == c.lowercaseChar() }
    }
}

/** Satu link bertanda. [id] kosong bila baris hanya berisi tag. [line] mulai dari 1, untuk pesan galat. */
data class TaggedLink(val id: String, val tag: TrackTag, val url: String, val line: Int)

data class TaggedParse(val links: List<TaggedLink>, val problems: List<String>) {
    val ok: Boolean get() = problems.isEmpty()
}

/**
 * Membaca daftar link bertanda dari penyedia, satu per baris: `<id>_<tag>:<link>`.
 * Contoh: `08539_v:https://cdn.site/v.m3u8`, `08539_a:https://cdn.site/a.m4a`, `08539_s:https://cdn.site/s.srt`.
 *
 * - Id boleh mengandung garis bawah dan spasi; tag adalah satu huruf setelah garis bawah TERAKHIR
 *   sebelum titik dua PERTAMA (link sendiri boleh mengandung titik dua dan garis bawah).
 * - Baris kosong dan baris berawalan `#` dilewati. Tag tidak peka huruf besar-kecil.
 * - Link tanpa skema dilengkapi `https://`.
 * - Baris yang salah tidak menghentikan pembacaan; semuanya dilaporkan di [TaggedParse.problems].
 *
 * Murni, tanpa Android.
 */
object TaggedLinkParser {

    fun parse(text: String): TaggedParse {
        val links = ArrayList<TaggedLink>()
        val problems = ArrayList<String>()
        text.lines().forEachIndexed { index, raw ->
            val number = index + 1
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed

            val colon = line.indexOf(':')
            if (colon <= 0) {
                problems += "Baris $number: tulis dengan bentuk id_tag:link, contoh 08539_v:https://situs.com/video.m3u8"
                return@forEachIndexed
            }
            val key = line.substring(0, colon).trim()
            val urlPart = line.substring(colon + 1).trim()

            val underscore = key.lastIndexOf('_')
            val tagText = if (underscore >= 0) key.substring(underscore + 1).trim() else key
            val id = if (underscore >= 0) key.substring(0, underscore).trim() else ""
            val tag = if (tagText.length == 1) TrackTag.fromLetter(tagText[0]) else null
            if (tag == null) {
                problems += "Baris $number: tag '$tagText' tidak dikenal. Pakai v (video), a (audio), atau s (subtitle)."
                return@forEachIndexed
            }
            val url = if (urlPart.isEmpty()) null else UrlResolver.normalizeInput(urlPart)
            if (url == null) {
                problems += "Baris $number: link tidak valid atau kosong."
                return@forEachIndexed
            }
            links += TaggedLink(id, tag, url, number)
        }
        return TaggedParse(links, problems)
    }

    /** True bila teks tampak memakai format bertanda (ada baris `id_tag:`), bukan sekadar satu link biasa. */
    fun looksTagged(text: String): Boolean = text.lines().any { raw ->
        val line = raw.trim()
        val colon = line.indexOf(':')
        if (line.isEmpty() || line.startsWith("#") || colon <= 0) return@any false
        val key = line.substring(0, colon).trim()
        val tagText = key.substringAfterLast('_').trim()
        tagText.length == 1 && TrackTag.fromLetter(tagText[0]) != null
    }
}
