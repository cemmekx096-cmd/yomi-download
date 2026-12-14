// app/src/main/java/id/yomi/app/sources/extract/PackedJs.kt
package id.yomi.app.sources.extract

/**
 * Membuka skrip yang dibungkus pola umum `eval(function(p,a,c,k,e,d){...}('payload',radix,count,'kata|kata'.split('|'),0,{}))`.
 * Ditulis sendiri dari cara kerja polanya (kata diganti indeks berbasis radix); tidak menjalankan JavaScript.
 */
object PackedJs {

    private val CALL = Regex(
        """\}\s*\(\s*'((?:[^'\\]|\\.)*)'\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*'((?:[^'\\]|\\.)*)'\s*\.split\(\s*'\|'\s*\)""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val WORD = Regex("""\b\w+\b""")

    /** Apakah [script] memuat pembungkus ini. */
    fun detect(script: String): Boolean =
        script.replace(" ", "").contains("eval(function(p,a,c,k,e,") && CALL.containsMatchIn(script)

    /** Hasil pembukaan, atau null bila bukan pola ini atau tidak terbaca. */
    fun unpack(script: String): String? {
        if (!detect(script)) return null
        val m = CALL.find(script) ?: return null
        val payload = unescape(m.groupValues[1])
        val radix = m.groupValues[2].toIntOrNull() ?: return null
        val count = m.groupValues[3].toIntOrNull() ?: return null
        if (radix < 2 || radix > 62) return null
        val dict = unescape(m.groupValues[4]).split('|')
        if (count < 0) return null
        return WORD.replace(payload) { w ->
            val index = decode(w.value, radix)
            if (index == null || index >= dict.size || dict[index].isEmpty()) w.value else dict[index]
        }
    }

    /** Membuka pembungkus berlapis (hasil yang masih terbungkus dibuka lagi, maksimal 8 lapis); mengembalikan lapisan terdalam, atau null bila tidak ada. */
    fun unpackAll(script: String): String? {
        val parts = ArrayList<String>()
        var rest = script
        var guard = 0
        while (guard++ < 8) {
            val out = unpack(rest) ?: break
            parts += out
            rest = out
        }
        return parts.lastOrNull()
    }

    /** Angka berbasis [radix] ala pola ini: 0-9, a-z (hingga 36), lalu A-Z (hingga 62). Null bila ada karakter tak sah. */
    fun decode(word: String, radix: Int): Int? {
        var n = 0L
        for (ch in word) {
            val digit = when (ch) {
                in '0'..'9' -> ch - '0'
                in 'a'..'z' -> ch - 'a' + 10
                in 'A'..'Z' -> ch - 'A' + 36
                else -> return null
            }
            if (digit >= radix) return null
            n = n * radix + digit
            if (n > Int.MAX_VALUE) return null
        }
        return n.toInt()
    }

    private fun unescape(s: String): String {
        if (!s.contains('\\')) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                val n = s[i + 1]
                when (n) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}
