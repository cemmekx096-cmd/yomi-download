// app/src/main/java/id/yomi/app/cookies/CookieRules.kt
package id.yomi.app.cookies

/**
 * Aturan memakai cookie pengguna pada permintaan ke sebuah host. Murni, tanpa Android.
 *
 * Cookie hanya dikirim ke host yang cocok dengan domainnya (cookie tanpa domain berlaku untuk host mana pun
 * yang diminta pemanggil, biasanya hanya domain sumber), tidak dikirim bila sudah kedaluwarsa, dan bila sumber
 * menentukan daftar nama yang diizinkan, hanya nama itu yang dikirim (cookie lain milik browser tidak ikut).
 */
object CookieRules {

    fun domainMatches(host: String, cookieDomain: String?): Boolean {
        if (cookieDomain == null) return true
        val d = cookieDomain.trim().removePrefix(".").lowercase()
        if (d.isEmpty()) return true
        val h = host.trim().lowercase()
        return h == d || h.endsWith(".$d")
    }

    fun isExpired(cookie: StoredCookie, nowSeconds: Long): Boolean =
        cookie.expiresAtSeconds != null && cookie.expiresAtSeconds <= nowSeconds

    /** Nilai header Cookie untuk [host], atau null bila tidak ada yang berlaku. */
    fun headerFor(host: String, cookies: List<StoredCookie>, nowSeconds: Long, allowedNames: Set<String>? = null): String? {
        val usable = cookies.filter {
            domainMatches(host, it.domain) && !isExpired(it, nowSeconds) && (allowedNames == null || it.name in allowedNames)
        }
        if (usable.isEmpty()) return null
        return usable.joinToString("; ") { "${it.name}=${it.value}" }
    }

    /** Memeriksa apakah semua cookie yang dibutuhkan sumber ada dan belum kedaluwarsa. */
    fun check(cookies: List<StoredCookie>, required: Set<String>, nowSeconds: Long): CookieCheck {
        val missing = ArrayList<String>()
        val expired = ArrayList<String>()
        for (name in required.sorted()) {
            val found = cookies.filter { it.name == name }
            when {
                found.isEmpty() -> missing += name
                found.all { isExpired(it, nowSeconds) } -> expired += name
            }
        }
        return CookieCheck(missing, expired)
    }

    /** Pesan untuk pengguna; kosong bila semuanya beres. */
    fun describe(check: CookieCheck): String {
        if (check.ok) return ""
        val parts = ArrayList<String>()
        if (check.missing.isNotEmpty()) parts += "belum ada: ${check.missing.joinToString(", ")}"
        if (check.expired.isNotEmpty()) parts += "kedaluwarsa: ${check.expired.joinToString(", ")}"
        return "Cookie ${parts.joinToString("; ")}. Ambil ulang dari browser."
    }

    /** Bentuk aman untuk log: nilai tidak pernah ditulis utuh. */
    fun mask(value: String): String = if (value.length <= 4) "***" else value.take(3) + "***(${value.length})"
}

