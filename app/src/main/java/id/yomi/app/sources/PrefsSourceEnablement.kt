// app/src/main/java/id/yomi/app/sources/PrefsSourceEnablement.kt
package id.yomi.app.sources

import android.content.Context

/** Menyimpan daftar sumber yang dinonaktifkan di SharedPreferences "yomi_sources". */
class PrefsSourceEnablement(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("yomi_sources", Context.MODE_PRIVATE)

    fun load(): Set<String> = prefs.getStringSet(KEY_DISABLED, emptySet())?.toSet() ?: emptySet()

    fun save(disabled: Set<String>) {
        prefs.edit().putStringSet(KEY_DISABLED, disabled).apply()
    }

    private companion object {
        const val KEY_DISABLED = "disabled"
    }
}
