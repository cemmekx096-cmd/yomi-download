// app/src/main/java/id/yomi/app/sources/SourceSelection.kt
package id.yomi.app.sources

/** Sumber yang terdaftar: kunci (dari nama) dan alamat dasarnya. */
data class SourceRef(val key: String, val baseUrl: String)

/** Aturan memilih sumber dan mencocokkan alamat ke sumber. Murni dan teruji. */
object SourceSelection {

    /**
     * Memilih kunci sumber yang dipakai: yang diminta bila tersedia dan tidak dinonaktifkan; kalau tidak,
     * yang terakhir dipakai; kalau tidak, yang pertama. Null bila tidak ada satu pun yang boleh dipakai.
     */
    fun pick(requested: String?, available: List<String>, disabled: Set<String> = emptySet(), lastUsed: String? = null): String? {
        val usable = available.filter { it !in disabled }
        return when {
            requested != null && requested in usable -> requested
            lastUsed != null && lastUsed in usable -> lastUsed
            else -> usable.firstOrNull()
        }
    }

    /** Nama host dari sebuah alamat (huruf kecil, tanpa port); null bila tidak terbaca. */
    fun hostOf(url: String): String? {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isEmpty()) return null
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val noUser = authority.substringAfterLast('@')
        val host = noUser.substringBefore(':').trim().lowercase()
        return host.ifEmpty { null }
    }

    /**
     * Sumber yang host-nya sama dengan [host] atau induk dari [host] (cdn.situs.com cocok dengan situs.com).
     * Bila beberapa cocok, yang host-nya paling panjang menang. Null bila tidak ada.
     */
    fun matchByHost(host: String, sources: List<SourceRef>): String? {
        val h = host.trim().lowercase()
        if (h.isEmpty()) return null
        return sources
            .mapNotNull { s -> hostOf(s.baseUrl)?.let { s to it } }
            .filter { (_, sh) -> h == sh || h.endsWith(".$sh") }
            .maxByOrNull { (_, sh) -> sh.length }
            ?.first?.key
    }
}
