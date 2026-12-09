// app/src/main/java/id/yomi/app/player/PlayerInput.kt
package id.yomi.app.player

/** Hasil membaca isian layar uji pemutar. */
sealed interface PlayerInputResult {
    data class Ok(val source: PlayerSource) : PlayerInputResult
    data class Bad(val message: String) : PlayerInputResult
}

/** Membaca isian link dan header dari layar uji menjadi [PlayerSource]. Murni dan teruji. */
object PlayerInput {

    private val HEADER_NAME = Regex("^[A-Za-z0-9!#$%&'*+.^_`|~-]+$")

    /** Satu header per baris, bentuk "Nama: nilai". Baris kosong dilewati. */
    fun build(urlText: String, headersText: String): PlayerInputResult {
        val url = urlText.trim()
        if (url.isEmpty()) return PlayerInputResult.Bad("Tempel link video dulu.")
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return PlayerInputResult.Bad("Link harus diawali http:// atau https://")
        }
        val headers = LinkedHashMap<String, String>()
        headersText.lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val colon = line.indexOf(':')
            val name = if (colon > 0) line.substring(0, colon).trim() else ""
            val value = if (colon > 0) line.substring(colon + 1).trim() else ""
            if (name.isEmpty() || !HEADER_NAME.matches(name) || value.isEmpty()) {
                return PlayerInputResult.Bad("Header baris ${index + 1} tidak valid. Tulis dengan bentuk Nama: nilai")
            }
            headers[name] = value
        }
        return PlayerInputResult.Ok(PlayerSources.streaming(url, headers))
    }

    /** Nama pendek untuk ditampilkan: bagian terakhir path, atau host bila kosong. */
    fun titleOf(uri: String): String {
        val noQuery = uri.substringBefore('#').substringBefore('?')
        val last = noQuery.substringAfter("://", noQuery).substringAfter('/', "").substringAfterLast('/')
        return last.ifBlank { noQuery.substringAfter("://", noQuery).substringBefore('/') }
    }
}
