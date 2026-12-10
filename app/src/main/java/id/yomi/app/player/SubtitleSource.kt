// app/src/main/java/id/yomi/app/player/SubtitleSource.kt
package id.yomi.app.player

/** Satu subtitle yang ikut diputar bersama video. */
data class SubtitleSource(
    val uri: String,
    val mimeType: String,
    /** Kode bahasa (contoh "id", "en") bila diketahui. */
    val language: String? = null,
    val label: String? = null,
)

/** Aturan subtitle pendamping: tipe berkas, pencarian di samping video unduhan. Murni dan teruji. */
object SubtitleSidecars {

    const val MIME_SRT = "application/x-subrip"
    const val MIME_VTT = "text/vtt"
    const val MIME_SSA = "text/x-ssa"
    const val MIME_TTML = "application/ttml+xml"

    private val MIME_BY_EXT = linkedMapOf(
        "srt" to MIME_SRT,
        "vtt" to MIME_VTT,
        "ass" to MIME_SSA,
        "ssa" to MIME_SSA,
        "ttml" to MIME_TTML,
    )

    /** Tipe dari ekstensi (huruf besar kecil tidak dibedakan); null bila bukan subtitle yang didukung. */
    fun mimeOfExtension(extension: String): String? = MIME_BY_EXT[extension.trim().trimStart('.').lowercase()]

    /** Tipe dari nama file atau link (query dan fragmen diabaikan); tidak dikenal dianggap SubRip. */
    fun mimeOfName(nameOrUrl: String): String {
        val path = nameOrUrl.substringBefore('#').substringBefore('?')
        val ext = path.substringAfterLast('/').substringAfterLast('.', "")
        return mimeOfExtension(ext) ?: MIME_SRT
    }

    /**
     * Nama file subtitle di folder yang sama dengan video: "<nama video>.<ekstensi>" atau
     * "<nama video>.<kode>.<ekstensi>" (pola unduhan Yomi). Yang tanpa kode didahulukan, sisanya urut nama.
     */
    fun matches(videoFileName: String, siblingNames: List<String>): List<String> {
        val stem = videoFileName.substringBeforeLast('.', videoFileName)
        if (stem.isEmpty()) return emptyList()
        val found = siblingNames.filter { name ->
            name.startsWith("$stem.") && mimeOfExtension(name.substringAfterLast('.', "")) != null
        }
        return found.sortedWith(compareBy({ languageOf(videoFileName, it) != null }, { it }))
    }

    /** Kode bahasa di antara nama video dan ekstensi, atau null bila tidak ada. */
    fun languageOf(videoFileName: String, subtitleFileName: String): String? {
        val stem = videoFileName.substringBeforeLast('.', videoFileName)
        val rest = subtitleFileName.removePrefix("$stem.").substringBeforeLast('.', "")
        return rest.takeIf { it.isNotEmpty() && !it.contains('.') }
    }
}
