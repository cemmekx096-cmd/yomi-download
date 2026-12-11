// app/src/main/java/id/yomi/app/cookies/CookieParser.kt
package id.yomi.app.cookies

/**
 * Membaca cookie yang ditempel pengguna dari extension browser (mis. Cookie-Editor). Tiga bentuk:
 *  - HEADER: "a=1; b=2" (boleh diawali "Cookie:"). Tanpa domain dan tanpa masa berlaku.
 *  - NETSCAPE: cookies.txt, tujuh kolom dipisah tab (domain, flag, path, secure, kedaluwarsa, nama, nilai).
 *  - JSON: larik objek dengan name, value, domain, expirationDate (detik).
 * Bentuk dikenali dari isinya. Cookie bernama sama (dan domain sama) dipakai yang terakhir.
 * Murni; tidak pernah mencatat nilai cookie.
 */
object CookieParser {

    fun parse(raw: String): CookieParseResult {
        val text = raw.trim().removePrefix("﻿").trim()
        if (text.isEmpty()) return CookieParseResult(CookieFormat.EMPTY, emptyList(), emptyList())
        return when {
            text.startsWith("[") -> parseJson(text)
            looksNetscape(text) -> parseNetscape(text)
            else -> parseHeader(text)
        }
    }

    private fun finish(format: CookieFormat, list: List<StoredCookie>, problems: List<String>): CookieParseResult {
        val unique = LinkedHashMap<Pair<String, String?>, StoredCookie>()
        for (c in list) {
            unique.remove(c.name to c.domain)
            unique[c.name to c.domain] = c
        }
        return CookieParseResult(format, unique.values.toList(), problems)
    }

    private fun parseHeader(text: String): CookieParseResult {
        val body = text.removePrefix("Cookie:").removePrefix("cookie:").trim()
        val cookies = ArrayList<StoredCookie>()
        val problems = ArrayList<String>()
        for (part in body.split(';')) {
            val seg = part.trim()
            if (seg.isEmpty()) continue
            val eq = seg.indexOf('=')
            if (eq <= 0) {
                problems += "Bagian tanpa nama=nilai diabaikan (${seg.length} karakter)."
                continue
            }
            cookies += StoredCookie(seg.substring(0, eq).trim(), seg.substring(eq + 1).trim())
        }
        if (cookies.isEmpty() && problems.isEmpty()) problems += "Tidak ada cookie yang terbaca."
        return finish(CookieFormat.HEADER, cookies, problems)
    }

    private fun looksNetscape(text: String): Boolean =
        text.lineSequence().any { line -> line.count { it == '\t' } >= 6 }

    private fun parseNetscape(text: String): CookieParseResult {
        val cookies = ArrayList<StoredCookie>()
        val problems = ArrayList<String>()
        for ((i, rawLine) in text.lineSequence().withIndex()) {
            var line = rawLine.trimEnd('\r')
            if (line.isBlank()) continue
            if (line.startsWith("#HttpOnly_")) line = line.removePrefix("#HttpOnly_")
            else if (line.startsWith("#")) continue
            val f = line.split('\t')
            if (f.size < 7) {
                problems += "Baris ${i + 1} dilewati: kolomnya kurang dari 7."
                continue
            }
            val expiry = f[4].trim().toLongOrNull()
            cookies += StoredCookie(
                name = f[5].trim(),
                value = f.drop(6).joinToString("\t").trim(),
                domain = f[0].trim().ifEmpty { null },
                expiresAtSeconds = if (expiry == null || expiry <= 0L) null else expiry,
            )
        }
        if (cookies.isEmpty() && problems.isEmpty()) problems += "Tidak ada cookie yang terbaca."
        return finish(CookieFormat.NETSCAPE, cookies, problems)
    }

    private fun parseJson(text: String): CookieParseResult {
        val parsed = try {
            MiniJson.parse(text)
        } catch (e: IllegalArgumentException) {
            return CookieParseResult(CookieFormat.JSON, emptyList(), listOf("JSON tidak valid: ${e.message}"))
        }
        val list = parsed as? List<*>
            ?: return CookieParseResult(CookieFormat.JSON, emptyList(), listOf("JSON harus berupa larik cookie."))
        val cookies = ArrayList<StoredCookie>()
        val problems = ArrayList<String>()
        for ((i, item) in list.withIndex()) {
            val m = item as? Map<*, *>
            val name = (m?.get("name") as? String)?.trim().orEmpty()
            val value = m?.get("value") as? String
            if (name.isEmpty() || value == null) {
                problems += "Item ke-${i + 1} dilewati: nama atau nilai tidak ada."
                continue
            }
            val expiry = ((m["expirationDate"] ?: m["expires"]) as? Double)?.toLong()
            cookies += StoredCookie(
                name = name,
                value = value,
                domain = (m["domain"] as? String)?.trim()?.ifEmpty { null },
                expiresAtSeconds = if (expiry == null || expiry <= 0L) null else expiry,
            )
        }
        if (cookies.isEmpty() && problems.isEmpty()) problems += "Larik cookie kosong."
        return finish(CookieFormat.JSON, cookies, problems)
    }
}
