// app/src/main/java/id/yomi/app/sources/UrlPaths.kt
package id.yomi.app.sources

import java.net.URI

/** Bantuan alamat untuk sumber. Murni. */
object UrlPaths {

    /**
     * Membuang skema dan domain, menyisakan path + query + fragment. Alamat yang sudah berupa path dibiarkan.
     * Bila tidak terbaca sebagai alamat, dikembalikan apa adanya.
     */
    fun withoutDomain(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.contains("://") && !trimmed.startsWith("//")) return trimmed
        return try {
            val uri = URI(trimmed.replace(" ", "%20"))
            val path = uri.rawPath.orEmpty().ifEmpty { "/" }
            buildString {
                append(path)
                uri.rawQuery?.let { append('?').append(it) }
                uri.rawFragment?.let { append('#').append(it) }
            }
        } catch (e: Exception) {
            trimmed
        }
    }
}
