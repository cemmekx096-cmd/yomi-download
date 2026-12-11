// app/src/main/java/id/yomi/app/cookies/SourceCookieConfig.kt
package id.yomi.app.cookies

/**
 * Sumber yang bisa diberi cookie browser oleh pengguna.
 *  - [hosts]: domain sumber. Cookie hanya pernah dikirim ke host ini (dan subdomainnya), tidak ke CDN
 *    atau situs pihak ketiga.
 *  - [requiredNames]: cookie yang wajib ada agar sumber lolos pemeriksaan (kosong = tidak diperiksa).
 *  - [allowedNames]: bila ada, hanya cookie bernama ini yang dikirim; null = semua yang ditempel.
 */
data class CookieSourceSpec(
    val key: String,
    val displayName: String,
    val hosts: Set<String>,
    val requiredNames: Set<String> = emptySet(),
    val allowedNames: Set<String>? = null,
)

/** Isian pengguna untuk satu sumber. [userAgent] kosong = pakai milik sumber. */
data class CookieSettings(
    val rawCookies: String = "",
    val userAgent: String = "",
) {
    val isBlank: Boolean get() = rawCookies.isBlank() && userAgent.isBlank()
}

/** Daftar sumber yang mendukung cookie. Tambah sumber baru di sini beserta nama cookie yang dibutuhkannya. */
object CookieSources {
    // requiredNames sengaja kosong sampai nama cookie KissKH dipastikan dari ekspor browser pengguna.
    val kisskh = CookieSourceSpec(key = "kisskh", displayName = "KissKH", hosts = setOf("kisskh.do"))

    val all: List<CookieSourceSpec> = listOf(kisskh)
}
