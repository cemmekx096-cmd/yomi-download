// app/src/main/java/id/yomi/app/cookies/CookieStatus.kt
package id.yomi.app.cookies

/** Ringkasan isian cookie untuk ditampilkan di pengaturan sumber. */
data class CookieStatus(
    val lines: List<String>,
    /** True bila ada cookie yang akan dikirim dan semua syarat terpenuhi. */
    val usable: Boolean,
)

/**
 * Menyusun teks status dari isian pengguna. Murni. Hanya nama cookie yang ditampilkan, tidak pernah nilainya.
 */
object CookieStatusBuilder {
    private const val MAX_NAMES = 8

    fun build(spec: CookieSourceSpec, settings: CookieSettings, nowSeconds: Long): CookieStatus {
        if (settings.isBlank) return CookieStatus(listOf("Belum diisi."), usable = false)

        val lines = ArrayList<String>()
        var usable = true
        val parsed = CookieParser.parse(settings.rawCookies)

        if (parsed.format == CookieFormat.EMPTY) {
            lines += "Kolom cookie masih kosong."
            usable = false
        } else if (parsed.cookies.isEmpty()) {
            lines += "Tidak ada cookie yang terbaca."
            usable = false
        } else {
            val expired = parsed.cookies.count { CookieRules.isExpired(it, nowSeconds) }
            val names = parsed.cookies.map { it.name }
            val shown = names.take(MAX_NAMES).joinToString(", ") + if (names.size > MAX_NAMES) ", ..." else ""
            lines += "Terbaca ${parsed.cookies.size} cookie (${formatName(parsed.format)}): $shown."
            if (expired > 0) lines += "$expired cookie sudah kedaluwarsa."
            val check = CookieRules.check(parsed.cookies, spec.requiredNames, nowSeconds)
            if (!check.ok) {
                lines += CookieRules.describe(check)
                usable = false
            } else if (spec.requiredNames.isNotEmpty()) {
                lines += "Cookie yang dibutuhkan lengkap."
            }
            if (expired == parsed.cookies.size) usable = false
        }

        parsed.problems.take(3).forEach { lines += it }
        if (settings.userAgent.isBlank()) {
            lines += "User-Agent kosong. Cookie Cloudflare biasanya hanya sah dengan User-Agent browser yang sama."
        }
        return CookieStatus(lines, usable)
    }

    private fun formatName(format: CookieFormat): String = when (format) {
        CookieFormat.HEADER -> "teks header"
        CookieFormat.NETSCAPE -> "cookies.txt"
        CookieFormat.JSON -> "JSON"
        CookieFormat.EMPTY -> "kosong"
    }
}
