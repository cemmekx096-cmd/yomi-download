// app/src/main/java/id/yomi/app/download/link/LinkExpiry.kt
package id.yomi.app.download.link

import java.net.URLDecoder
import java.util.Calendar
import java.util.TimeZone

/** Hasil pemeriksaan kedaluwarsa sebuah URL. */
sealed interface LinkExpiry {
    /** Waktu kedaluwarsa terbaca dari URL (epoch milidetik). */
    data class Known(val expiresAtMillis: Long) : LinkExpiry

    /** Waktu kedaluwarsa terbaca dan sudah lewat. */
    data object AlreadyExpired : LinkExpiry

    /** Tidak ada petunjuk kedaluwarsa di URL (belum tentu link abadi). */
    data object Unknown : LinkExpiry
}

/**
 * Menebak kapan URL ber-token kedaluwarsa, hanya dari bentuk URL-nya. Murni, tanpa jaringan.
 *
 * Semua parameter di bawah adalah DUGAAN pola umum, bukan standar yang dipakai setiap penyedia:
 *  - `expires`, `exp`, `e`, `expiry`, `expire`, `deadline` (detik atau milidetik epoch)
 *  - `X-Amz-Expires` + `X-Amz-Date` dan `X-Goog-Expires` + `X-Goog-Date` (durasi detik dari tanggal tanda tangan)
 *  - klaim `exp` pada token JWT yang menempel di query atau segmen path
 * Bila beberapa petunjuk ada, yang paling awal dipakai. Angka yang tidak masuk akal sebagai waktu
 * (di luar tahun 2001 sampai 2100) diabaikan, supaya `e=5` atau ID acak tidak tertafsir.
 */
object LinkExpiryInspector {

    private const val MIN_SECONDS = 1_000_000_000L      // sekitar 2001
    private const val MAX_SECONDS = 4_102_444_800L      // 2100-01-01
    private val EPOCH_KEYS = setOf("expires", "exp", "e", "expiry", "expire", "expires_at", "deadline")
    private val EXP_CLAIM = Regex("\"exp\"\\s*:\\s*(\\d{9,13})")

    fun inspect(url: String, nowMillis: Long): LinkExpiry {
        val candidates = ArrayList<Long>()
        val params = queryParams(url)

        for ((key, value) in params) {
            if (key in EPOCH_KEYS) epochToMillis(value)?.let { candidates += it }
        }
        presigned(params, "x-amz-date", "x-amz-expires")?.let { candidates += it }
        presigned(params, "x-goog-date", "x-goog-expires")?.let { candidates += it }

        val tokenSources = params.map { it.second } + pathSegments(url)
        for (text in tokenSources) jwtExpiry(text)?.let { candidates += it }

        val earliest = candidates.minOrNull() ?: return LinkExpiry.Unknown
        return if (earliest <= nowMillis) LinkExpiry.AlreadyExpired else LinkExpiry.Known(earliest)
    }

    // ---------------------------------------------------------------- internal

    /** Pasangan (kunci huruf kecil, nilai ter-decode) dari query. Fragmen (#...) dibuang. */
    internal fun queryParams(url: String): List<Pair<String, String>> {
        val noFragment = url.substringBefore('#')
        if (!noFragment.contains('?')) return emptyList()
        return noFragment.substringAfter('?').split('&').filter { it.isNotEmpty() }.map { part ->
            val key = part.substringBefore('=')
            val value = if (part.contains('=')) part.substringAfter('=') else ""
            decode(key).lowercase() to decode(value)
        }
    }

    private fun pathSegments(url: String): List<String> {
        val noQuery = url.substringBefore('#').substringBefore('?')
        val afterScheme = noQuery.substringAfter("://", noQuery)
        val path = afterScheme.substringAfter('/', "")
        return path.split('/').filter { it.isNotEmpty() }.map { decode(it) }
    }

    private fun decode(text: String): String = try {
        URLDecoder.decode(text, "UTF-8")
    } catch (_: IllegalArgumentException) {
        text
    }

    /** Angka epoch (detik atau milidetik) ke milidetik, atau null bila tidak masuk akal. */
    internal fun epochToMillis(text: String): Long? {
        val n = text.trim().toLongOrNull() ?: return null
        return when {
            n in MIN_SECONDS..MAX_SECONDS -> n * 1000L
            n in MIN_SECONDS * 1000L..MAX_SECONDS * 1000L -> n
            else -> null
        }
    }

    /** Tanggal tanda tangan (yyyyMMddTHHmmssZ) ditambah durasi detik. */
    private fun presigned(params: List<Pair<String, String>>, dateKey: String, durationKey: String): Long? {
        val date = params.firstOrNull { it.first == dateKey }?.second ?: return null
        val seconds = params.firstOrNull { it.first == durationKey }?.second?.toLongOrNull() ?: return null
        if (seconds < 0) return null
        val start = parseCompactUtc(date) ?: return null
        return start + seconds * 1000L
    }

    internal fun parseCompactUtc(text: String): Long? {
        if (text.length != 16 || text[8] != 'T' || text[15] != 'Z') return null
        val digits = text.substring(0, 8) + text.substring(9, 15)
        if (!digits.all { it in '0'..'9' }) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(
            digits.substring(0, 4).toInt(), digits.substring(4, 6).toInt() - 1, digits.substring(6, 8).toInt(),
            digits.substring(8, 10).toInt(), digits.substring(10, 12).toInt(), digits.substring(12, 14).toInt(),
        )
        return cal.timeInMillis
    }

    /** Klaim exp dari teks berbentuk JWT (tiga bagian base64url dipisah titik). */
    internal fun jwtExpiry(text: String): Long? {
        val parts = text.split('.')
        if (parts.size != 3 || parts.any { it.isEmpty() }) return null
        val payload = Base64Url.decode(parts[1]) ?: return null
        val raw = EXP_CLAIM.find(String(payload, Charsets.UTF_8))?.groupValues?.get(1) ?: return null
        return epochToMillis(raw)
    }
}

/** Decoder base64url tanpa java.util.Base64 (minSdk 24 tidak punya). Null bila ada karakter tak sah. */
internal object Base64Url {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    fun decode(text: String): ByteArray? {
        val clean = text.trimEnd('=')
        if (clean.length % 4 == 1) return null
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (c in clean) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}
