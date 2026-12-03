// app/src/main/java/id/yomi/app/download/hls/AttributeList.kt
package id.yomi.app.download.hls

/**
 * Pembaca daftar atribut tag HLS, mis. `BANDWIDTH=800000,CODECS="avc1.4d401f,mp4a.40.2",NAME="Jepang"`.
 * Nilai berkutip boleh berisi koma. Kunci dijadikan huruf besar. Bila satu kunci muncul dua kali,
 * yang pertama dipakai. Bagian yang rusak (tanpa tanda sama dengan) dilewati, tidak menggagalkan.
 */
object AttributeList {

    fun parse(text: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var i = 0
        val n = text.length
        while (i < n) {
            while (i < n && (text[i] == ',' || text[i].isWhitespace())) i++
            if (i >= n) break
            val keyStart = i
            while (i < n && text[i] != '=' && text[i] != ',') i++
            if (i >= n || text[i] == ',') continue // kunci tanpa nilai: lewati
            val key = text.substring(keyStart, i).trim().uppercase()
            i++ // lewati '='
            val value: String
            if (i < n && text[i] == '"') {
                i++
                val valueStart = i
                while (i < n && text[i] != '"') i++
                value = text.substring(valueStart, i)
                if (i < n) i++ // lewati kutip penutup
            } else {
                val valueStart = i
                while (i < n && text[i] != ',') i++
                value = text.substring(valueStart, i).trim()
            }
            if (key.isNotEmpty() && key !in result) result[key] = value
        }
        return result
    }

    /** "1280x720" menjadi (1280, 720). Null bila bentuknya lain. */
    fun parseResolution(value: String?): Pair<Int, Int>? {
        if (value == null) return null
        val parts = value.lowercase().split('x')
        if (parts.size != 2) return null
        val w = parts[0].trim().toIntOrNull() ?: return null
        val h = parts[1].trim().toIntOrNull() ?: return null
        return if (w > 0 && h > 0) w to h else null
    }
}
