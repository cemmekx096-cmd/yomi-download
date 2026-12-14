// app/src/main/java/id/yomi/app/sources/hls/HlsMasterParser.kt
package id.yomi.app.sources.hls

/** Membaca teks master playlist HLS. Murni; tidak menyentuh jaringan. */
object HlsMasterParser {

    private const val STREAM_INF = "#EXT-X-STREAM-INF:"
    private const val MEDIA = "#EXT-X-MEDIA:"

    fun parse(text: String, baseUrl: String): HlsMaster {
        val variants = ArrayList<HlsVariant>()
        val media = ArrayList<HlsMedia>()
        var pending: Map<String, String>? = null

        for (raw in text.removePrefix("﻿").lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith(STREAM_INF) -> pending = parseAttributes(line.removePrefix(STREAM_INF))
                line.startsWith(MEDIA) -> parseMedia(parseAttributes(line.removePrefix(MEDIA)), baseUrl)?.let(media::add)
                line.startsWith("#") -> Unit
                else -> {
                    pending?.let { variants += toVariant(it, HlsUrl.resolve(baseUrl, line)) }
                    pending = null
                }
            }
        }
        return HlsMaster(variants, media)
    }

    /** Atribut "KEY=value,KEY2="nilai, ada koma"". Nilai bertanda kutip boleh memuat koma. */
    fun parseAttributes(s: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var i = 0
        while (i < s.length) {
            val eq = s.indexOf('=', i)
            if (eq < 0) break
            val key = s.substring(i, eq).trim().trimStart(',').trim()
            i = eq + 1
            val value: String
            if (i < s.length && s[i] == '"') {
                val close = s.indexOf('"', i + 1)
                val end = if (close < 0) s.length else close
                value = s.substring(i + 1, end)
                i = if (close < 0) s.length else close + 1
            } else {
                val comma = s.indexOf(',', i)
                val end = if (comma < 0) s.length else comma
                value = s.substring(i, end).trim()
                i = end
            }
            if (key.isNotEmpty()) result[key.uppercase()] = value
            if (i < s.length && s[i] == ',') i++
        }
        return result
    }

    private fun toVariant(a: Map<String, String>, url: String): HlsVariant {
        val (w, h) = parseResolution(a["RESOLUTION"])
        return HlsVariant(
            url = url,
            bandwidth = a["BANDWIDTH"]?.toLongOrNull() ?: a["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0,
            width = w,
            height = h,
            name = a["NAME"]?.takeIf { it.isNotBlank() },
            codecs = a["CODECS"]?.takeIf { it.isNotBlank() },
            audioGroup = a["AUDIO"]?.takeIf { it.isNotBlank() },
            subtitleGroup = a["SUBTITLES"]?.takeIf { it.isNotBlank() },
        )
    }

    private fun parseMedia(a: Map<String, String>, baseUrl: String): HlsMedia? {
        val type = a["TYPE"] ?: return null
        return HlsMedia(
            type = type.uppercase(),
            groupId = a["GROUP-ID"].orEmpty(),
            name = a["NAME"] ?: a["LANGUAGE"] ?: type,
            language = a["LANGUAGE"]?.takeIf { it.isNotBlank() },
            url = a["URI"]?.takeIf { it.isNotBlank() }?.let { HlsUrl.resolve(baseUrl, it) },
            isDefault = a["DEFAULT"].equals("YES", ignoreCase = true),
        )
    }

    private fun parseResolution(value: String?): Pair<Int, Int> {
        val parts = value?.lowercase()?.split('x') ?: return 0 to 0
        if (parts.size != 2) return 0 to 0
        return (parts[0].trim().toIntOrNull() ?: 0) to (parts[1].trim().toIntOrNull() ?: 0)
    }
}
