// app/src/main/java/id/yomi/app/download/hls/UrlResolver.kt
package id.yomi.app.download.hls

/**
 * Menyusun URL absolut dari URL dasar dan rujukan relatif, dan merapikan URL yang diketik pengguna.
 * Ditulis sendiri (bukan java.net.URI) karena URI menolak karakter yang sering muncul di playlist
 * nyata seperti spasi, `|`, atau `{`. Murni, tanpa Android.
 *
 * Bentuk rujukan yang dikenali:
 * - absolut `https://host/x`
 * - tanpa skema `//host/x` (memakai skema URL dasar)
 * - tanpa skema dan tanpa garis miring awal `host.domain.tld/x` (dugaan; lihat [looksLikeBareHost])
 * - dimulai `/`, `?`, `#`, atau relatif biasa dengan `.` dan `..`
 */
object UrlResolver {

    private val ABSOLUTE = Regex("^[A-Za-z][A-Za-z0-9+.-]*://")
    private val BASE = Regex("^([A-Za-z][A-Za-z0-9+.-]*):(?://([^/?#]*))?([^?#]*)(\\?[^#]*)?(#.*)?$")
    private val LABEL = Regex("^[A-Za-z0-9-]+$")
    private val TLD = Regex("^[A-Za-z]{2,24}$")

    fun resolve(base: String, reference: String, bareHosts: Boolean = true): String {
        val ref = reference.trim()
        val match = BASE.matchEntire(base.trim())
        if (ref.isEmpty()) return base.trim().substringBefore('#')
        if (ABSOLUTE.containsMatchIn(ref)) return ref
        if (match == null) return ref
        val scheme = match.groupValues[1]
        val authority = match.groupValues[2]
        val basePath = match.groupValues[3].ifEmpty { "/" }
        val origin = "$scheme://$authority"

        if (ref.startsWith("//")) return "$scheme:$ref"
        if (bareHosts && looksLikeBareHost(ref)) return "$scheme://$ref"
        if (ref.startsWith("#")) return base.trim().substringBefore('#') + ref
        if (ref.startsWith("?")) return origin + basePath + ref

        val pathEnd = ref.indexOfFirst { it == '?' || it == '#' }.let { if (it < 0) ref.length else it }
        val refPath = ref.substring(0, pathEnd)
        val refTail = ref.substring(pathEnd)
        val merged = if (refPath.startsWith("/")) refPath else basePath.substringBeforeLast('/', "") + "/" + refPath
        return origin + removeDotSegments(merged) + refTail
    }

    /**
     * Dugaan: rujukan seperti `hls08.streamingcdn5.site/13793/x.ts` adalah host tanpa skema. Syaratnya
     * ketat supaya path relatif biasa tidak salah terbaca: ada garis miring, host punya minimal dua titik,
     * dan label terakhir hanya huruf (2 sampai 24). Maka `Ep7.abc0.ts` atau `season.2/x.ts` aman.
     */
    fun looksLikeBareHost(ref: String): Boolean {
        val slash = ref.indexOf('/')
        if (slash <= 0) return false
        val host = ref.substring(0, slash).substringBeforeLast(':', ref.substring(0, slash))
        val port = ref.substring(0, slash).substringAfterLast(':', "")
        if (ref.substring(0, slash).contains(':') && port.toIntOrNull() == null) return false
        val labels = host.split('.')
        if (labels.size < 3) return false
        if (!labels.all { it.isNotEmpty() && LABEL.matches(it) }) return false
        return TLD.matches(labels.last())
    }

    /**
     * Merapikan teks yang diketik atau ditempel pengguna menjadi URL http atau https. Mengembalikan null
     * bila bukan URL yang bisa dipakai: kosong, berspasi di tengah, skema selain http dan https, atau
     * bukan bentuk host. Tanpa skema ditambah `https://`.
     */
    fun normalizeInput(text: String): String? {
        var s = text.trim().trim('"', '\'', '<', '>').trim()
        if (s.isEmpty() || s.any { it.isWhitespace() }) return null
        val scheme = ABSOLUTE.find(s)?.value
        if (scheme != null) {
            val lower = scheme.lowercase()
            if (lower != "http://" && lower != "https://") return null
            s = lower + s.substring(scheme.length)
            return if (s.length > lower.length) s else null
        }
        if (s.startsWith("//")) s = "https:$s" else s = "https://$s"
        val host = s.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        val hostOnly = host.substringBeforeLast(':', host)
        val labels = hostOnly.split('.')
        val ok = labels.size >= 2 && labels.all { it.isNotEmpty() && LABEL.matches(it) } && TLD.matches(labels.last())
        return if (ok) s else null
    }

    private fun removeDotSegments(path: String): String {
        val out = ArrayList<String>()
        val parts = path.split('/')
        for ((i, part) in parts.withIndex()) {
            when (part) {
                "." -> if (i == parts.lastIndex) out += ""
                ".." -> {
                    if (out.size > 1) out.removeAt(out.lastIndex)
                    if (i == parts.lastIndex) out += ""
                }
                else -> out += part
            }
        }
        val joined = out.joinToString("/")
        return if (joined.startsWith("/")) joined else "/$joined"
    }
}
