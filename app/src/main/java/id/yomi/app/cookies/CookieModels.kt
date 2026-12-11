// app/src/main/java/id/yomi/app/cookies/CookieModels.kt
package id.yomi.app.cookies

/**
 * Satu cookie milik pengguna yang ditempel di pengaturan sumber (diambil dari browser pengguna sendiri
 * lewat extension). [domain] null berarti tidak diketahui (format teks Header): berlaku untuk sumbernya.
 * [expiresAtSeconds] null berarti cookie sesi (tanpa batas waktu yang diketahui).
 */
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String? = null,
    val expiresAtSeconds: Long? = null,
)

enum class CookieFormat { EMPTY, HEADER, NETSCAPE, JSON }

data class CookieParseResult(
    val format: CookieFormat,
    val cookies: List<StoredCookie>,
    val problems: List<String>,
)

/** Hasil pemeriksaan cookie terhadap daftar nama yang dibutuhkan sumber. */
data class CookieCheck(val missing: List<String>, val expired: List<String>) {
    val ok: Boolean get() = missing.isEmpty() && expired.isEmpty()
}
