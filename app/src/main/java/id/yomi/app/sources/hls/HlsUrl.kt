// app/src/main/java/id/yomi/app/sources/hls/HlsUrl.kt
package id.yomi.app.sources.hls

import java.net.URI

/** Menyelesaikan alamat relatif di dalam playlist terhadap alamat playlist-nya. */
object HlsUrl {

    fun resolve(base: String, ref: String): String {
        val r = ref.trim()
        if (r.isEmpty()) return base
        if (r.contains("://")) return r
        if (r.startsWith("//")) {
            val scheme = base.substringBefore("://", missingDelimiterValue = "https")
            return "$scheme:$r"
        }
        return try {
            URI(base.replace(" ", "%20")).resolve(r.replace(" ", "%20")).toString()
        } catch (e: Exception) {
            manual(base, r)
        }
    }

    private fun manual(base: String, r: String): String {
        val noQuery = base.substringBefore('?').substringBefore('#')
        if (r.startsWith("/")) {
            val schemeEnd = noQuery.indexOf("://")
            if (schemeEnd < 0) return r
            val hostEnd = noQuery.indexOf('/', schemeEnd + 3).let { if (it < 0) noQuery.length else it }
            return noQuery.substring(0, hostEnd) + r
        }
        return noQuery.substringBeforeLast('/', missingDelimiterValue = noQuery) + "/" + r
    }
}
