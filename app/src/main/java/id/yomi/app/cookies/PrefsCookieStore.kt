// app/src/main/java/id/yomi/app/cookies/PrefsCookieStore.kt
package id.yomi.app.cookies

import android.content.Context
import android.content.SharedPreferences

/**
 * Menyimpan isian cookie per sumber di SharedPreferences privat app (`yomi_cookies`).
 * Catatan: tersimpan sebagai teks biasa di penyimpanan privat app (tidak terenkripsi). Cookie bersifat
 * rahasia seperti kata sandi sesi; jangan dibagikan atau dimasukkan ke cadangan tanpa disadari.
 */
class PrefsCookieStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(sourceKey: String): CookieSettings = CookieSettings(
        rawCookies = prefs.getString("$sourceKey.raw", "").orEmpty(),
        userAgent = prefs.getString("$sourceKey.ua", "").orEmpty(),
    )

    fun save(sourceKey: String, settings: CookieSettings) {
        prefs.edit()
            .putString("$sourceKey.raw", settings.rawCookies.trim())
            .putString("$sourceKey.ua", settings.userAgent.trim())
            .apply()
    }

    fun clear(sourceKey: String) {
        prefs.edit().remove("$sourceKey.raw").remove("$sourceKey.ua").apply()
    }

    private companion object {
        const val FILE = "yomi_cookies"
    }
}
