// app/src/main/java/id/yomi/app/download/tracks/LocalFileLink.kt
package id.yomi.app.download.tracks

/**
 * Link berskema file:// (contoh subtitle yang sudah disiapkan extension di folder cache).
 * Murni, tanpa Android. Path di dalam link dianggap apa adanya (tanpa pengodean persen),
 * sesuai cara extension menulisnya: "file://" + path absolut.
 */
object LocalFileLink {
    private const val PREFIX = "file://"

    fun isLocal(url: String): Boolean = url.startsWith(PREFIX, ignoreCase = true)

    /** Path dari link lokal; null bila bukan link lokal atau path kosong. */
    fun pathOf(url: String): String? =
        if (isLocal(url)) url.substring(PREFIX.length).takeIf { it.isNotBlank() } else null

    fun urlOf(path: String): String = PREFIX + path
}
