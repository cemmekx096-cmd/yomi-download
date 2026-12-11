// app/src/main/java/id/yomi/app/cookies/MiniJson.kt
package id.yomi.app.cookies

/**
 * Pengurai JSON kecil tanpa org.json (tidak tersedia di tes JVM). Hanya untuk teks ekspor cookie yang
 * pendek. Hasil: Map<String, Any?>, List<Any?>, String, Double, Boolean, atau null.
 * Melempar [IllegalArgumentException] bila bentuknya salah.
 */
object MiniJson {
    fun parse(text: String): Any? {
        val p = Parser(text)
        p.skipWs()
        val value = p.value()
        p.skipWs()
        require(p.atEnd()) { "Sisa teks setelah JSON selesai (posisi ${p.pos})" }
        return value
    }

    private class Parser(val s: String) {
        var pos = 0
        fun atEnd() = pos >= s.length

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun value(): Any? {
            require(!atEnd()) { "JSON berakhir terlalu cepat" }
            return when (val c = s[pos]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw IllegalArgumentException("Karakter tak terduga '$c' di posisi $pos")
            }
        }

        private fun literal(word: String, result: Any?): Any? {
            require(s.startsWith(word, pos)) { "Nilai tak dikenal di posisi $pos" }
            pos += word.length
            return result
        }

        private fun obj(): Map<String, Any?> {
            pos++ // {
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek() == '}') { pos++; return map }
            while (true) {
                skipWs()
                require(peek() == '"') { "Kunci objek harus berupa teks (posisi $pos)" }
                val key = str()
                skipWs()
                require(peek() == ':') { "Tanda ':' hilang (posisi $pos)" }
                pos++
                skipWs()
                map[key] = value()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> { pos++; return map }
                    else -> throw IllegalArgumentException("Tanda ',' atau '}' hilang (posisi $pos)")
                }
            }
        }

        private fun arr(): List<Any?> {
            pos++ // [
            val list = ArrayList<Any?>()
            skipWs()
            if (peek() == ']') { pos++; return list }
            while (true) {
                skipWs()
                list += value()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> { pos++; return list }
                    else -> throw IllegalArgumentException("Tanda ',' atau ']' hilang (posisi $pos)")
                }
            }
        }

        private fun str(): String {
            pos++ // "
            val sb = StringBuilder()
            while (true) {
                require(!atEnd()) { "Teks tidak ditutup" }
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(!atEnd()) { "Escape terpotong" }
                        when (val e = s[pos++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= s.length) { "Escape \\u terpotong" }
                                sb.append(s.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Escape tak dikenal \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun num(): Double {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "+-.eE")) pos++
            return s.substring(start, pos).toDoubleOrNull() ?: throw IllegalArgumentException("Angka salah di posisi $start")
        }

        private fun peek(): Char = if (atEnd()) '\u0000' else s[pos]
    }
}
